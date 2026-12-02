package ca.bc.gov.nrs.fta.tenure.tab.notes;

import java.time.LocalDateTime;
import java.util.List;

/** Request and response shapes of the tenure Notes tab (legacy FTA970). */
public final class NotesDtos {

  private NotesDtos() {}

  /**
   * One forest note ({@code THE.PROVFOREST_NOTE}).
   *
   * @param noteId          {@code PROVFOREST_NOTE_SKEY}
   * @param entryUserid     who entered it
   * @param entryTimestamp  when (legacy shows {@code YYYY-MM-DD HH12:MI AM})
   * @param note            the text
   * @param updateUserid    who last changed it
   * @param updateTimestamp when
   * @param revisionCount   {@code REVISION_COUNT}, sent back with a change
   * @param canEdit         whether the caller may change it: its author or an Administrator
   */
  public record NotesNoteDto(
      long noteId,
      String entryUserid,
      LocalDateTime entryTimestamp,
      String note,
      String updateUserid,
      LocalDateTime updateTimestamp,
      long revisionCount,
      boolean canEdit) {}

  /** {@code GET /api/fta/tenures/{forestFileId}/notes} — the file's notes, newest first. */
  public record NotesListDto(List<NotesNoteDto> notes) {}

  /** {@code POST /api/fta/tenures/{forestFileId}/notes} body. */
  public record NotesAddRequest(String note) {}

  /**
   * {@code PUT /api/fta/tenures/{forestFileId}/notes/{noteId}} body.
   *
   * @param revisionCount the note's revision count as loaded (the lock)
   */
  public record NotesUpdateRequest(String note, Long revisionCount) {}
}
