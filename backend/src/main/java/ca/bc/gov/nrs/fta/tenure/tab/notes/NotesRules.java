package ca.bc.gov.nrs.fta.tenure.tab.notes;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * The Forest Notes (legacy FTA970) rules for the tab's GET (which notes show Edit) and its
 * writes (which enforce them).
 *
 * <ul>
 *   <li>A note may be added at any file status. Legacy refused one while the file was PE
 *       ({@code noSaveWhenStatusPE}); the client dropped that rule.</li>
 *   <li>A note may be changed by its author or by an Administrator. Legacy notes were
 *       append-only; editing is the client's addition.</li>
 *   <li>The text: legacy's {@code noteRequired} (RequiredFieldValidator, "Note") and
 *       {@code note4000} (StringLengthValidator 4000, {@code fta.web.error.string.length}).</li>
 * </ul>
 */
public final class NotesRules {

  /** {@code Fta970ForestNotesForm.note4000}. */
  public static final int MAX_NOTE_LENGTH = 4000;

  private NotesRules() {}

  /**
   * Whether {@code userId} may change a note {@code authorId} entered: its author (user ids
   * compared ignoring case, as audit ids are upper-cased) or an Administrator.
   */
  public static boolean canEdit(String authorId, String userId, boolean administrator) {
    if (administrator) {
      return true;
    }
    return authorId != null && userId != null && !userId.isBlank()
        && authorId.trim().equalsIgnoreCase(userId.trim());
  }

  /**
   * The note's validation errors (empty when valid), with legacy's message texts:
   * {@code sil.error.usr.required} ("{0} is mandatory.") and
   * {@code fta.web.error.string.length} ("{0} must not exceed {1} characters."), plus the
   * column's 4000-byte limit. The note is checked (and stored) as typed, untrimmed.
   */
  public static List<String> validate(String note) {
    List<String> errors = new ArrayList<>();
    String text = note == null ? "" : note;
    if (text.isBlank()) {
      errors.add("Note is mandatory.");
    } else if (text.length() > MAX_NOTE_LENGTH) {
      errors.add("Note must not exceed " + MAX_NOTE_LENGTH + " characters.");
    } else if (text.getBytes(StandardCharsets.UTF_8).length > MAX_NOTE_LENGTH) {
      // FOREST_NOTE's column holds 4000 bytes; accented and other non-ASCII characters take
      // more than one.
      errors.add("Note must not exceed " + MAX_NOTE_LENGTH + " bytes.");
    }
    return errors;
  }
}
