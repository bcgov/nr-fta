package ca.bc.gov.nrs.fta.mark.service;

import ca.bc.gov.nrs.fta.mark.dto.MarkDetailDto;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Adds and changes notes on a private mark — the Notes tab of the legacy private-mark tab
 * set, which is the shared FTA970 forest-notes screen.
 *
 * <p>Ports {@code FTA_970_FOREST_NOTE.ADD}: an INSERT into {@code
 * THE.PROVFOREST_NOTE} against the mark's forest file. Notes belong to the
 * forest file, not the mark, so an application that has not been given a
 * forest file cannot take one — legacy disables Save in that case, and this
 * rejects it with 409. The legacy form's validation is kept: the note is
 * required, trimmed, and at most 4000 characters.
 *
 * <p>Changing a note is not in legacy (its notes were append-only): ministry staff asked
 * (2026-12-18) that a note's author, and only its author, may correct it. An Administrator may
 * not change someone else's note here, unlike the tenure Notes tab.
 *
 * <p>Runs against the shared {@code THE} Oracle schema — there is no local
 * database, so it is exercised only in a deployed environment.
 */
@Service
public class MarkNoteWriteService {

  /** The legacy form's limit ({@code Fta970ForestNotesForm}, StringLengthValidator 4000). */
  static final int MAX_NOTE_LENGTH = 4000;

  private final NamedParameterJdbcTemplate jdbc;

  public MarkNoteWriteService(NamedParameterJdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  private static final String FOREST_FILE_SQL =
      """
      SELECT pmc.forest_file_id
        FROM the.private_mark_certificate pmc
       WHERE (:byCertificate = 'N' AND pmc.timber_mark = :id)
          OR (:byCertificate = 'Y' AND pmc.certificate = :id)
       FETCH FIRST 1 ROW ONLY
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

  /**
   * Changes a note's text — its author only.
   *
   * @throws ResponseStatusException 400 if the note is blank or too long or the revision count
   *     is missing, 403 if the caller did not write it, 404 if the mark or the note (on the
   *     mark's forest file) does not exist, 409 if it changed since it was loaded
   */
  @Transactional
  public void update(String id, boolean byCertificate, long noteId, String note,
      Long revisionCount, String userId) {
    String text = checked(note);
    if (revisionCount == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Revision count is required.");
    }
    MapSqlParameterSource params = new MapSqlParameterSource()
        .addValue("forestFileId", forestFileId(id, byCertificate))
        .addValue("noteId", noteId);
    String author;
    try {
      author = jdbc.queryForObject(AUTHOR_SQL, params, String.class);
    } catch (EmptyResultDataAccessException e) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Note not found.");
    }
    if (!MarkDetailDto.isAuthor(author, userId)) {
      throw new ResponseStatusException(
          HttpStatus.FORBIDDEN, "Only the person who wrote a note can change it.");
    }
    int updated = jdbc.update(UPDATE_SQL, params
        .addValue("note", text)
        .addValue("userId", userId)
        .addValue("revisionCount", revisionCount));
    if (updated == 0) {
      throw new ResponseStatusException(HttpStatus.CONFLICT,
          "The note was changed by someone else since you opened it. Reload and try again.");
    }
  }

  /**
   * Adds a note to the mark's forest file.
   *
   * @param id            the timber mark, or the certificate when {@code byCertificate}
   * @param byCertificate whether {@code id} is a certificate
   * @param note          the note text
   * @param userId        the authenticated user id (audit columns)
   * @return the forest file the note was added to
   * @throws ResponseStatusException 400 if the note is blank or too long, 404 if the mark
   *     does not exist, 409 if it has no forest file yet
   */
  @Transactional
  public String add(String id, boolean byCertificate, String note, String userId) {
    String text = checked(note);
    String forestFileId = forestFileId(id, byCertificate);
    jdbc.update(INSERT_SQL, new MapSqlParameterSource()
        .addValue("forestFileId", forestFileId)
        .addValue("userId", userId)
        .addValue("note", text));
    return forestFileId;
  }

  /** The note trimmed, or 400 when it is blank or too long. */
  private static String checked(String note) {
    String text = note == null ? "" : note.trim();
    if (text.isEmpty()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A note is required.");
    }
    if (text.length() > MAX_NOTE_LENGTH) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "A note can be at most " + MAX_NOTE_LENGTH + " characters.");
    }
    return text;
  }

  /** The mark's forest file: 404 if the mark does not exist, 409 if it has none yet. */
  private String forestFileId(String id, boolean byCertificate) {
    String forestFileId;
    try {
      forestFileId = jdbc.queryForObject(
          FOREST_FILE_SQL,
          new MapSqlParameterSource()
              .addValue("id", id)
              .addValue("byCertificate", byCertificate ? "Y" : "N"),
          String.class);
    } catch (EmptyResultDataAccessException e) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Private mark not found.");
    }
    if (forestFileId == null) {
      throw new ResponseStatusException(
          HttpStatus.CONFLICT,
          "This application has no forest file yet, so it cannot take notes.");
    }
    return forestFileId;
  }
}
