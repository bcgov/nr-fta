package ca.bc.gov.nrs.fta.tenure.tab.notes;

import ca.bc.gov.nrs.fta.tenure.tab.notes.NotesDtos.NotesListDto;
import ca.bc.gov.nrs.fta.tenure.tab.notes.NotesDtos.NotesNoteDto;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * The tenure's forest notes — legacy FTA970 (Forest Notes), the same screen the private-mark
 * Notes tab ports.
 *
 * <p>Ports {@code FTA_970_FOREST_NOTE}: GET lists {@code THE.PROVFOREST_NOTE} for the file,
 * newest first; SAVE (its {@code ADD}) inserts one with the next {@code PROVFOREST_NOTE_SEQ}
 * value. Beyond legacy (client change): a note may be added at any status, and its author or an
 * Administrator may change its text ({@link NotesRules}).
 *
 * <p>Runs against the shared {@code THE} Oracle schema — there is no local database, so it is
 * exercised only in a deployed environment.
 */
@Service
public class NotesService {

  static final String MODIFIED =
      "The note has been modified by another user. Reload the tab and try again.";

  private static final String EXISTS_SQL =
      """
      SELECT COUNT(*)
        FROM the.prov_forest_use pfu
       WHERE pfu.forest_file_id = :forestFileId
      """;

  private static final String LIST_SQL =
      """
      SELECT pfn.provforest_note_skey, pfn.entry_userid, pfn.entry_timestamp, pfn.note,
             pfn.update_userid, pfn.update_timestamp, pfn.revision_count
        FROM the.provforest_note pfn
       WHERE pfn.forest_file_id = :forestFileId
       ORDER BY pfn.entry_timestamp DESC, pfn.provforest_note_skey DESC
      """;

  private static final String INSERT_SQL =
      """
      INSERT INTO the.provforest_note (
        provforest_note_skey, forest_file_id, entry_userid, entry_timestamp,
        note, revision_count, update_userid, update_timestamp
      ) VALUES (
        the.provforest_note_seq.NEXTVAL, :forestFileId, :userId, SYSDATE,
        :note, 1, :userId, SYSDATE
      )
      """;

  private static final String AUTHOR_SQL =
      """
      SELECT pfn.entry_userid
        FROM the.provforest_note pfn
       WHERE pfn.provforest_note_skey = :noteId
         AND pfn.forest_file_id = :forestFileId
      """;

  private static final String UPDATE_SQL =
      """
      UPDATE the.provforest_note
         SET note = :note,
             revision_count = revision_count + 1,
             update_userid = :userId,
             update_timestamp = SYSDATE
       WHERE provforest_note_skey = :noteId
         AND forest_file_id = :forestFileId
         AND revision_count = :revisionCount
      """;

  private final NamedParameterJdbcTemplate jdbc;

  public NotesService(NamedParameterJdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  /**
   * The file's notes, each with whether {@code userId} may change it.
   *
   * @param administrator whether the caller is an Administrator
   * @throws ResponseStatusException 404 if the file does not exist
   */
  public NotesListDto list(String forestFileId, String userId, boolean administrator) {
    requireFile(forestFileId);
    List<NotesNoteDto> notes = jdbc.query(
        LIST_SQL,
        new MapSqlParameterSource("forestFileId", forestFileId),
        (rs, rowNum) -> new NotesNoteDto(
            rs.getLong("provforest_note_skey"),
            rs.getString("entry_userid"),
            rs.getObject("entry_timestamp", LocalDateTime.class),
            rs.getString("note"),
            rs.getString("update_userid"),
            rs.getObject("update_timestamp", LocalDateTime.class),
            rs.getLong("revision_count"),
            NotesRules.canEdit(rs.getString("entry_userid"), userId, administrator)));
    return new NotesListDto(notes);
  }

  /**
   * Adds a note to the file, at any status.
   *
   * @throws ResponseStatusException 400 if the note is blank or too long, 404 if the file does
   *     not exist
   */
  @Transactional
  public void add(String forestFileId, String note, String userId) {
    validate(note);
    requireFile(forestFileId);
    jdbc.update(INSERT_SQL, new MapSqlParameterSource()
        .addValue("forestFileId", forestFileId)
        .addValue("userId", userId)
        .addValue("note", note));
  }

  /**
   * Changes a note's text — its author or an Administrator only.
   *
   * @throws ResponseStatusException 400 if the note is blank or too long or the revision count
   *     is missing, 403 if the caller is neither the author nor an Administrator, 404 if the note
   *     is not the file's, 409 if it changed since it was loaded
   */
  @Transactional
  public void update(String forestFileId, long noteId, String note, Long revisionCount,
      String userId, boolean administrator) {
    validate(note);
    if (revisionCount == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Revision count is required.");
    }
    MapSqlParameterSource params = new MapSqlParameterSource()
        .addValue("forestFileId", forestFileId)
        .addValue("noteId", noteId);
    String author;
    try {
      author = jdbc.queryForObject(AUTHOR_SQL, params, String.class);
    } catch (EmptyResultDataAccessException e) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Note not found.");
    }
    if (!NotesRules.canEdit(author, userId, administrator)) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN,
          "Only the note's author or an Administrator may change it.");
    }
    int updated = jdbc.update(UPDATE_SQL, params
        .addValue("note", note)
        .addValue("userId", userId)
        .addValue("revisionCount", revisionCount));
    if (updated == 0) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, MODIFIED);
    }
  }

  private static void validate(String note) {
    List<String> errors = NotesRules.validate(note);
    if (!errors.isEmpty()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, String.join(" ", errors));
    }
  }

  private void requireFile(String forestFileId) {
    Integer count = jdbc.queryForObject(
        EXISTS_SQL, new MapSqlParameterSource("forestFileId", forestFileId), Integer.class);
    if (count == null || count == 0) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Tenure not found.");
    }
  }
}
