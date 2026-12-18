package ca.bc.gov.nrs.fta.mark.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ca.bc.gov.nrs.fta.mark.dto.MarkDetailDto;
import ca.bc.gov.nrs.fta.mark.dto.MarkEditRules;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.web.server.ResponseStatusException;

/** A mark note can be changed by its author, and only its author. */
@DisplayName("Unit Test | MarkNoteWriteService update")
class MarkNoteUpdateTest {

  private static final String AUTHOR = "IDIR\\JSAMPLE";

  private final NamedParameterJdbcTemplate jdbc = mock(NamedParameterJdbcTemplate.class);
  private final MarkNoteWriteService service = new MarkNoteWriteService(jdbc);

  private void given(String author) {
    when(jdbc.queryForObject(contains("private_mark_certificate"), any(SqlParameterSource.class),
        eq(String.class))).thenReturn("12A345");
    when(jdbc.queryForObject(contains("SELECT pfn.entry_userid"), any(SqlParameterSource.class),
        eq(String.class))).thenReturn(author);
  }

  @Test
  void theAuthorChangesTheirNote() {
    given(AUTHOR);
    when(jdbc.update(contains("UPDATE the.provforest_note"), any(SqlParameterSource.class)))
        .thenReturn(1);

    service.update("12A345", false, 7L, "  Corrected.  ", 1L, "idir\\jsample");

    verify(jdbc).update(contains("UPDATE the.provforest_note"), any(SqlParameterSource.class));
  }

  @Test
  void anyoneElseIsRefused() {
    given(AUTHOR);

    assertThatThrownBy(() -> service.update("12A345", false, 7L, "Changed.", 1L, "IDIR\\OTHER"))
        .isInstanceOf(ResponseStatusException.class)
        .hasMessageContaining("Only the person who wrote a note");
    verify(jdbc, never()).update(anyString(), any(SqlParameterSource.class));
  }

  @Test
  void aStaleRevisionIsAConflict() {
    given(AUTHOR);
    when(jdbc.update(contains("UPDATE the.provforest_note"), any(SqlParameterSource.class)))
        .thenReturn(0);

    assertThatThrownBy(() -> service.update("12A345", false, 7L, "Changed.", 1L, AUTHOR))
        .isInstanceOf(ResponseStatusException.class)
        .hasMessageContaining("changed by someone else");
  }

  @Test
  void aBlankNoteOrMissingRevisionIsRefused() {
    assertThatThrownBy(() -> service.update("12A345", false, 7L, "  ", 1L, AUTHOR))
        .hasMessageContaining("A note is required.");
    assertThatThrownBy(() -> service.update("12A345", false, 7L, "Text", null, AUTHOR))
        .hasMessageContaining("Revision count is required.");
  }

  @Test
  void isAuthorIgnoresCaseAndNeedsAUser() {
    assertThat(MarkDetailDto.isAuthor(AUTHOR, "idir\\jsample")).isTrue();
    assertThat(MarkDetailDto.isAuthor(AUTHOR, "IDIR\\OTHER")).isFalse();
    assertThat(MarkDetailDto.isAuthor(AUTHOR, "")).isFalse();
    assertThat(MarkDetailDto.isAuthor(null, AUTHOR)).isFalse();
  }

  @Test
  void onlyTheAuthorsNotesAreMarkedEditable() {
    MarkDetailDto mark = mark(List.of(note(AUTHOR), note("IDIR\\OTHER")));
    MarkEditRules rules = MarkEditRules.of(mark, true, false);

    List<MarkDetailDto.Note> notes = mark.withEditRules(rules, AUTHOR).notes();

    assertThat(rules.notes()).isTrue();
    assertThat(notes).extracting(MarkDetailDto.Note::canEdit).containsExactly(true, false);
  }

  @Test
  void noNoteIsEditableWithoutTheRightToWriteNotes() {
    MarkDetailDto mark = mark(List.of(note(AUTHOR)));
    MarkEditRules rules = MarkEditRules.of(mark, false, false);

    assertThat(mark.withEditRules(rules, AUTHOR).notes())
        .extracting(MarkDetailDto.Note::canEdit).containsExactly(false);
  }

  private static MarkDetailDto.Note note(String author) {
    return new MarkDetailDto.Note(author, LocalDateTime.of(2026, 1, 1, 9, 0), "Text", 7L, 1L,
        false);
  }

  private static MarkDetailDto mark(List<MarkDetailDto.Note> notes) {
    return new MarkDetailDto(
        "12A345", "150557", "12A345", "B01", "HI", null, null, null, null, null, 60,
        "1867", "DVA", "00001", "00", "Holder", "S", "H", null, null, null, null, null, null,
        null, null, null, null, null, null, null, null, null, null, null, null, null, null, 0,
        null, null, null, null, 1L, null, true, List.of(), List.of(), List.of(), notes, null);
  }
}
