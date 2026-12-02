package ca.bc.gov.nrs.fta.tenure.tab.notes;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** Pins FTA970's note rules: legacy's text checks, and who may change a note. */
class NotesRulesTest {

  @Test
  void authorMayEditOwnNote() {
    assertThat(NotesRules.canEdit("IDIR\\JSMITH", "IDIR\\JSMITH", false)).isTrue();
    // Audit ids are upper-cased; older rows may not be.
    assertThat(NotesRules.canEdit("idir\\jsmith", "IDIR\\JSMITH", false)).isTrue();
  }

  @Test
  void othersMayNotEditUnlessAdministrator() {
    assertThat(NotesRules.canEdit("IDIR\\JSMITH", "IDIR\\BDOE", false)).isFalse();
    assertThat(NotesRules.canEdit(null, "IDIR\\BDOE", false)).isFalse();
    assertThat(NotesRules.canEdit("IDIR\\JSMITH", "", false)).isFalse();
    assertThat(NotesRules.canEdit(null, null, false)).isFalse();
    assertThat(NotesRules.canEdit("IDIR\\JSMITH", "IDIR\\BDOE", true)).isTrue();
  }

  @Test
  void noteIsMandatory() {
    assertThat(NotesRules.validate(null)).containsExactly("Note is mandatory.");
    assertThat(NotesRules.validate("   ")).containsExactly("Note is mandatory.");
  }

  @Test
  void noteAtMost4000Characters() {
    assertThat(NotesRules.validate("x".repeat(4000))).isEmpty();
    // Checked as typed: surrounding spaces count, as they are stored.
    assertThat(NotesRules.validate(" " + "x".repeat(3999)))
        .isEmpty();
    assertThat(NotesRules.validate(" " + "x".repeat(4000)))
        .containsExactly("Note must not exceed 4000 characters.");
    assertThat(NotesRules.validate("x".repeat(4001)))
        .containsExactly("Note must not exceed 4000 characters.");
  }

  @Test
  void noteAtMost4000Utf8Bytes() {
    assertThat(NotesRules.validate("é".repeat(2000))).isEmpty();
    assertThat(NotesRules.validate("é".repeat(2001)))
        .containsExactly("Note must not exceed 4000 bytes.");
  }
}
