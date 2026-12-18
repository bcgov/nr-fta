package ca.bc.gov.nrs.fta.tenure.tab.tenureapp;

import static org.assertj.core.api.Assertions.assertThat;

import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.TenureAppMetricsDtos.TenureAppHoldDto;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.TenureAppMetricsDtos.TenureAppHoldRequest;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.TenureAppMetricsDtos.TenureAppMetricsActions;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.TenureAppMetricsDtos.TenureAppMetricsSaveRequest;
import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** FTA952's and FTA953's form checks and button gates. */
@DisplayName("Unit Test | FTA952/953 tenure application metrics rules")
class TenureAppMetricsRulesTest {

  private static final LocalDate TODAY = LocalDate.of(2026, 12, 16);
  private static final LocalDate D = LocalDate.of(2026, 1, 5);

  private static TenureAppHoldDto hold(LocalDate end) {
    return new TenureAppHoldDto(9L, D, end, "LIC", "Licensee request", null, 0);
  }

  // ------------------------------------------------------------------ gates

  @Test
  void placeOnHoldNeedsMetricsWithAnEmailDateAndNoRunningHold() {
    assertThat(TenureAppMetricsRules.actions(null, D, null, null, null).placeOnHold()).isFalse();
    assertThat(TenureAppMetricsRules.actions(1L, null, null, null, null).placeOnHold()).isFalse();
    assertThat(TenureAppMetricsRules.actions(1L, D, null, null, null).placeOnHold()).isTrue();
    assertThat(TenureAppMetricsRules.actions(1L, D, hold(null), null, null).placeOnHold())
        .isFalse();
    assertThat(TenureAppMetricsRules.actions(1L, D, hold(D.plusDays(3)), null, null)
        .placeOnHold()).isTrue();
  }

  @Test
  void editNeedsALatestHoldEndNeedsItRunning() {
    TenureAppMetricsActions none = TenureAppMetricsRules.actions(1L, D, null, null, null);
    assertThat(none.editHold()).isFalse();
    assertThat(none.endHold()).isFalse();
    TenureAppMetricsActions running = TenureAppMetricsRules.actions(1L, D, hold(null), null, null);
    assertThat(running.editHold()).isTrue();
    assertThat(running.endHold()).isTrue();
    TenureAppMetricsActions ended =
        TenureAppMetricsRules.actions(1L, D, hold(D.plusDays(1)), null, null);
    assertThat(ended.editHold()).isTrue();
    assertThat(ended.endHold()).isFalse();
  }

  @Test
  void exportNeedsMetricsAndDecisionAndIssuedDatesAreEditableOnlyOnceSet() {
    assertThat(TenureAppMetricsRules.actions(null, null, null, null, null).export()).isFalse();
    assertThat(TenureAppMetricsRules.actions(1L, null, null, null, null).export()).isTrue();
    TenureAppMetricsActions a = TenureAppMetricsRules.actions(1L, null, null, D, null);
    assertThat(a.decisionDateEditable()).isTrue();
    assertThat(a.issuanceDateEditable()).isFalse();
  }

  // ------------------------------------------------------------------ FTA952 Save

  @Test
  void metricsSaveAcceptsBlanksAndOrderedPastDates() {
    assertThat(TenureAppMetricsRules.validateMetrics(
        new TenureAppMetricsSaveRequest(null, "", null, null, null, null), TODAY)).isEmpty();
    assertThat(TenureAppMetricsRules.validateMetrics(
        new TenureAppMetricsSaveRequest("2026-01-01", "2026-01-01", "2026-01-02", "2026-02-01",
            "2026-03-01", "2026-12-16"), TODAY)).isEmpty();
  }

  @Test
  void metricsSaveChecksFormatThenTodayThenOrder() {
    assertThat(TenureAppMetricsRules.validateMetrics(
        new TenureAppMetricsSaveRequest("2026-02-30", "2026-12-17", "2026-03-01", "2026-02-01",
            null, null), TODAY))
        .containsExactly(
            "Email Received Date must be a valid date in the format YYYY-MM-DD.",
            "Acceptance Date must be less than or equal to today's date.",
            "FN Consult Start Date must be less than or equal to FN Consult End Date.");
    assertThat(TenureAppMetricsRules.validateMetrics(
        new TenureAppMetricsSaveRequest("2026-02-02", "2026-02-01", null, null, null, null),
        TODAY))
        .containsExactly(
            "Email Rec'd Date must be less than or equal to Email Acceptance Date.");
  }

  // ------------------------------------------------------------------ FTA953

  @Test
  void placeOnHoldNeedsAStartAndAReasonAndNotesForOther() {
    assertThat(TenureAppMetricsRules.validatePlaceOnHold(
        new TenureAppHoldRequest(null, null, null, null, null), TODAY))
        .containsExactly("Hold Start Date is required.", "Hold Reason is required.");
    assertThat(TenureAppMetricsRules.validatePlaceOnHold(
        new TenureAppHoldRequest("2026-12-17", null, "OTHER", " ", null), TODAY))
        .containsExactly(
            TenureAppMetricsRules.OTHER_NEEDS_NOTES,
            "Hold Start Date must be less than or equal to today's date.");
    assertThat(TenureAppMetricsRules.validatePlaceOnHold(
        new TenureAppHoldRequest("2026-12-01", null, "OTHER", "Pending RP issuance", null),
        TODAY)).isEmpty();
  }

  @Test
  void notesAreLimitedTo200Characters() {
    assertThat(TenureAppMetricsRules.validatePlaceOnHold(
        new TenureAppHoldRequest("2026-12-01", null, "LIC", "x".repeat(201), null), TODAY))
        .containsExactly("Hold Notes must not exceed 200 characters.");
    assertThat(TenureAppMetricsRules.validatePlaceOnHold(
        new TenureAppHoldRequest("2026-12-01", null, "LIC", "x".repeat(200), null), TODAY))
        .isEmpty();
  }

  @Test
  void editAllowsNoEndButAnEndMustFollowTheStart() {
    assertThat(TenureAppMetricsRules.validateUpdateHold(
        new TenureAppHoldRequest("2026-12-01", null, "LIC", null, 0), TODAY)).isEmpty();
    assertThat(TenureAppMetricsRules.validateUpdateHold(
        new TenureAppHoldRequest("2026-12-01", "2026-12-01", "LIC", null, 0), TODAY))
        .containsExactly("Hold End Date must be greater than Hold Start Date.");
  }

  @Test
  void endHoldNeedsAnEndAfterTheStartAndNotInTheFuture() {
    assertThat(TenureAppMetricsRules.validateEndHold(
        new TenureAppHoldRequest("2026-12-01", null, "LIC", null, 0), TODAY))
        .containsExactly("Hold End Date is required.");
    assertThat(TenureAppMetricsRules.validateEndHold(
        new TenureAppHoldRequest("2026-12-01", "2026-12-20", "LIC", null, 0), TODAY))
        .containsExactly("Hold End Date must be less than or equal to today's date.");
    assertThat(TenureAppMetricsRules.validateEndHold(
        new TenureAppHoldRequest("2026-12-01", "2026-12-16", "LIC", null, 0), TODAY)).isEmpty();
  }

  // ------------------------------------------------------------------ messages

  @Test
  void warningsAreSeparatedFromErrors() {
    String note = "fta.web.error.user.custom.msg:~W,NOTE: Information may not be displayed"
        + " correctly for FTC submissions;";
    assertThat(TenureAppMetricsRules.warningsOnly(note)).isTrue();
    assertThat(TenureAppMetricsRules.warningsOnly(null)).isTrue();
    assertThat(TenureAppMetricsRules.warningText(note))
        .isEqualTo("NOTE: Information may not be displayed correctly for FTC submissions");
    String both = note + "fta.web.usr.database.record.invalid:FTA_952X_TAMF_DET,MAINLINE,T;";
    assertThat(TenureAppMetricsRules.warningsOnly(both)).isFalse();
    assertThat(TenureAppMetricsRules.errorPart(both))
        .isEqualTo("fta.web.usr.database.record.invalid:FTA_952X_TAMF_DET,MAINLINE,T;");
  }

  @Test
  void holdPackageMessagesReadAsText() {
    assertThat(TenureAppLegacyMessages.readable(
        "fta.web.error.user.custom.msg: This hold overlaps with an existing hold: 2026-01-01 to"
            + " 2026-01-09"))
        .isEqualTo("This hold overlaps with an existing hold: 2026-01-01 to 2026-01-09");
    assertThat(TenureAppLegacyMessages.readable(
        "fta.web.usr.database.proc.unexpected:FTA_953_APPLICATION_HOLD.ADD_HOLD,ORA-1;"))
        .startsWith("An unexpected error has occurred in procedure"
            + " FTA_953_APPLICATION_HOLD.ADD_HOLD,ORA-1.");
  }
}
