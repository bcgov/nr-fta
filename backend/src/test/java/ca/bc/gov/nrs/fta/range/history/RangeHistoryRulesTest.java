package ca.bc.gov.nrs.fta.range.history;

import static org.assertj.core.api.Assertions.assertThat;

import ca.bc.gov.nrs.fta.range.history.RangeHistoryDtos.FieldChange;
import ca.bc.gov.nrs.fta.range.history.RangeHistoryDtos.HistoryEvent;
import ca.bc.gov.nrs.fta.range.history.RangeHistoryRules.FileSnapshot;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Unit Test | range history rules")
class RangeHistoryRulesTest {

  private static final LocalDateTime T0 = LocalDateTime.of(2020, 1, 1, 9, 0);

  private static Map<String, String> values(String status, String zone) {
    Map<String, String> v = new LinkedHashMap<>();
    v.put("Status", status);
    v.put("Zone", zone);
    return v;
  }

  private static FileSnapshot snap(String action, int minutes, String user, String status,
      String zone) {
    return new FileSnapshot(action, T0.plusMinutes(minutes), user, values(status, zone));
  }

  @Test
  void anInsertShowsTheValuesTheFileWasCreatedWith() {
    List<HistoryEvent> e = RangeHistoryRules.fileEvents(
        List.of(snap("INSERT", 0, "IDIR\\A", "PA - Pending", null)));
    assertThat(e).singleElement().satisfies(x -> {
      assertThat(x.action()).isEqualTo("Created");
      assertThat(x.userId()).isEqualTo("IDIR\\A");
      assertThat(x.changes()).containsExactly(new FieldChange("Status", null, "PA - Pending"));
    });
  }

  @Test
  void aTrailStartingWithAnUpdateIsFirstRecorded() {
    List<HistoryEvent> e = RangeHistoryRules.fileEvents(
        List.of(snap("UPDATE", 0, "IDIR\\A", "AC - Active", "Z1")));
    assertThat(e).singleElement().extracting(HistoryEvent::action).isEqualTo("First recorded");
  }

  @Test
  void eachUpdateShowsOnlyWhatChangedAndSavesWithoutAChangeAreLeftOut() {
    List<HistoryEvent> e = RangeHistoryRules.fileEvents(List.of(
        snap("INSERT", 0, "IDIR\\A", "PA - Pending", null),
        snap("UPDATE", 1, "IDIR\\B", "PA - Pending", null),
        snap("UPDATE", 2, "IDIR\\C", "AC - Active", "Z1")));
    assertThat(e).hasSize(2);
    assertThat(e.get(1).userId()).isEqualTo("IDIR\\C");
    assertThat(e.get(1).changes()).containsExactly(
        new FieldChange("Status", "PA - Pending", "AC - Active"),
        new FieldChange("Zone", null, "Z1"));
  }

  @Test
  void aDeleteIsShownAndTheNextCopyStartsAgain() {
    List<HistoryEvent> e = RangeHistoryRules.fileEvents(List.of(
        snap("INSERT", 0, "IDIR\\A", "PA - Pending", null),
        snap("DELETE", 1, null, "PA - Pending", null),
        snap("INSERT", 2, "IDIR\\A", "PA - Pending", null)));
    assertThat(e).extracting(HistoryEvent::action).containsExactly("Created", "Deleted", "Created");
  }

  @Test
  void aStatusLogEntryJoinsTheMatchingFileChange() {
    List<HistoryEvent> file = RangeHistoryRules.fileEvents(List.of(
        snap("INSERT", 0, "IDIR\\A", "PA - Pending", null),
        snap("UPDATE", 10, "IDIR\\B", "AC - Active", null)));
    HistoryEvent log = new HistoryEvent(T0.plusMinutes(12), "idir\\b", "File", "Changed",
        List.of(new FieldChange("Status", "PA - Pending", "AC - Active"),
            new FieldChange("Expiry date", null, "2030-12-31")),
        null, "Issued per letter");

    List<HistoryEvent> merged = RangeHistoryRules.mergeStatusChanges(file, List.of(log));

    assertThat(merged).hasSize(2);
    assertThat(merged.get(1).comment()).isEqualTo("Issued per letter");
    assertThat(merged.get(1).changes()).extracting(FieldChange::field)
        .containsExactly("Status", "Expiry date");
  }

  @Test
  void aStatusLogEntryWithoutAMatchStaysOnItsOwn() {
    List<HistoryEvent> file = RangeHistoryRules.fileEvents(List.of(
        snap("UPDATE", 0, "IDIR\\B", "AC - Active", null)));
    HistoryEvent otherUser = new HistoryEvent(T0, "IDIR\\X", "File", "Changed",
        List.of(new FieldChange("Status", "PA - Pending", "AC - Active")), null, "c");
    HistoryEvent tooLate = new HistoryEvent(T0.plusHours(1), "IDIR\\B", "File", "Changed",
        List.of(new FieldChange("Status", "PA - Pending", "AC - Active")), null, "c");

    assertThat(RangeHistoryRules.mergeStatusChanges(file, List.of(otherUser, tooLate)))
        .hasSize(3);
  }

  @Test
  void newestFirstPutsUndatedEventsLast() {
    HistoryEvent old = new HistoryEvent(T0, null, "Note", "Added", List.of(), null, null);
    HistoryEvent recent =
        new HistoryEvent(T0.plusDays(1), null, "Note", "Added", List.of(), null, null);
    HistoryEvent undated = new HistoryEvent(null, null, "Note", "Added", List.of(), null, null);
    assertThat(RangeHistoryRules.newestFirst(List.of(old, undated, recent)))
        .containsExactly(recent, old, undated);
  }

  @Test
  void aRecordCountsAsChangedOnlyWellAfterItsCreation() {
    assertThat(RangeHistoryRules.changedAfterCreation(T0, T0.plusSeconds(2))).isFalse();
    assertThat(RangeHistoryRules.changedAfterCreation(T0, T0.plusDays(3))).isTrue();
    assertThat(RangeHistoryRules.changedAfterCreation(T0, null)).isFalse();
  }

  @Test
  void excerptsTakeTheFirstLine() {
    assertThat(RangeHistoryRules.excerpt("  first\nsecond", 120)).isEqualTo("first");
    assertThat(RangeHistoryRules.excerpt("abcdef", 4)).isEqualTo("abc…");
    assertThat(RangeHistoryRules.codeDesc("AC", "Active")).isEqualTo("AC - Active");
    assertThat(RangeHistoryRules.codeDesc("AC", null)).isEqualTo("AC");
    assertThat(RangeHistoryRules.codeDesc(" ", "x")).isNull();
  }
}
