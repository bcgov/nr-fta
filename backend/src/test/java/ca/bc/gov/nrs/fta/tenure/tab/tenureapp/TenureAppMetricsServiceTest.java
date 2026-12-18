package ca.bc.gov.nrs.fta.tenure.tab.tenureapp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ca.bc.gov.nrs.fta.shared.dto.CodeOptionDto;
import ca.bc.gov.nrs.fta.tenure.metrics.ApplicationMetricsService;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.TenureAppMetricsDtos.TenureAppFeatureDto;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.TenureAppMetricsDtos.TenureAppHoldRequest;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.TenureAppMetricsDtos.TenureAppMetricsDto;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.TenureAppMetricsDtos.TenureAppMetricsSaveRequest;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.TenureAppMetricsPackage.Tamf;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** How FTA952 and FTA953 are driven: the read, Save, and the hold actions. */
@DisplayName("Unit Test | FTA952/953 tenure application metrics service")
class TenureAppMetricsServiceTest {

  private static final String FILE = "A12345";
  private static final long APP = 77L;
  private static final String USER = "IDIR\\JSMITH";
  private static final Clock CLOCK = Clock.fixed(
      LocalDate.of(2026, 12, 16).atStartOfDay(ZoneId.of("America/Vancouver")).toInstant(),
      ZoneId.of("America/Vancouver"));

  private TenureAppMetricsPackage pkg;
  private TenureAppIssuePermitDao apps;
  private ApplicationMetricsService export;
  private TenureAppMetricsService service;

  @BeforeEach
  void setUp() {
    pkg = mock(TenureAppMetricsPackage.class);
    apps = mock(TenureAppIssuePermitDao.class);
    export = mock(ApplicationMetricsService.class);
    when(apps.applicationState(FILE, APP)).thenReturn(Optional.of("APP"));
    when(apps.fileType(FILE)).thenReturn(Optional.of("A01"));
    when(pkg.holdReasons(any())).thenReturn(List.of(new CodeOptionDto("LIC", "Licensee")));
    service = new TenureAppMetricsService(pkg, apps, export, CLOCK);
  }

  /** FTA952's GET answer: metrics 5 with an e-mail date, and the given latest hold. */
  private void tamf(Long holdId, String holdEnd, String decision) {
    Map<String, String> v = new HashMap<>();
    v.put("p_ten_app_type", "CP");
    v.put("p_ta_state_code", "APP");
    v.put("p_harv_auth_metrics_id", "5");
    v.put("p_submission_date", "2026-01-02");
    v.put("p_email_recd_date", "2026-01-03");
    v.put("p_decision_date", decision);
    v.put("p_salvage_type_code", "WFC");
    v.put("p_show_cp_ind", "Y");
    v.put("p_show_mark_ind", "N");
    v.put("p_num_holds", holdId == null ? "0" : "1");
    v.put("p_total_daysonhold", "4");
    v.put("p_days_in_process", "30");
    v.put("p_net_days", "26");
    v.put("p_application_hold_metrics_id", holdId == null ? null : holdId.toString());
    v.put("p_application_hold_reason_cd", holdId == null ? null : "Licensee request");
    TenureAppFeatureDto f = new TenureAppFeatureDto(APP, "d", "p", "CP", "12", null, null,
        "MK1", "B1", null, "Cut Block", "CB", null, "1.0000", null, "100", null, null, null,
        900L, true, null, null, null, 3L, "JPG", 1L, 2L, 3L, 4L);
    when(pkg.read(FILE, "A01", APP)).thenReturn(new Tamf(v, List.of(f)));
    if (holdId != null) {
      Map<String, String> h = new HashMap<>();
      h.put("p_application_hold_start_date", "2026-02-01");
      h.put("p_application_hold_end_date", holdEnd);
      h.put("p_application_hold_reason_cd", "LIC");
      h.put("p_application_hold_notes", "n");
      h.put("p_revision_count", "2");
      when(pkg.hold(argThat(in -> in != null && "GET".equals(in.get("p_action")))))
          .thenReturn(h);
    }
  }

  @Test
  void readsTheApplicationAndItsLatestHold() {
    tamf(9L, null, null);
    TenureAppMetricsDto dto = service.get(FILE, APP);
    assertThat(dto.harvAuthMetricsId()).isEqualTo(5L);
    assertThat(dto.emailRecdDate()).isEqualTo(LocalDate.of(2026, 1, 3));
    assertThat(dto.wildfireSalvage()).isTrue();
    assertThat(dto.onHold()).isTrue();
    assertThat(dto.latestHold().reasonCode()).isEqualTo("LIC");
    assertThat(dto.latestHold().reasonDesc()).isEqualTo("Licensee request");
    assertThat(dto.latestHold().revisionCount()).isEqualTo(2);
    assertThat(dto.netDays()).isEqualTo(26);
    assertThat(dto.columns().cuttingPermit()).isTrue();
    assertThat(dto.columns().mark()).isFalse();
    assertThat(dto.features()).hasSize(1);
    assertThat(dto.actions().placeOnHold()).isFalse();
    assertThat(dto.actions().endHold()).isTrue();
    verify(pkg).holdReasons("LIC");
  }

  @Test
  void anApplicationNotOnTheFileIs404() {
    when(apps.applicationState(FILE, 8L)).thenReturn(Optional.empty());
    assertThatThrownBy(() -> service.get(FILE, 8L))
        .isInstanceOf(ResponseStatusException.class)
        .extracting(e -> ((ResponseStatusException) e).getStatusCode())
        .isEqualTo(HttpStatus.NOT_FOUND);
  }

  @Test
  void saveSendsTheDatesAndTheUserButNoDecisionDateTheApplicationLacks() {
    tamf(null, null, null);
    when(pkg.save(any())).thenReturn(null);
    service.save(FILE, APP, new TenureAppMetricsSaveRequest(
        "2026-01-03", "2026-01-04", "2026-01-05", "", "2026-02-01", null), USER);
    @SuppressWarnings("unchecked")
    ArgumentCaptor<Map<String, String>> in = ArgumentCaptor.forClass(Map.class);
    verify(pkg).save(in.capture());
    assertThat(in.getValue())
        .containsEntry("p_tenure_app_id", "77")
        .containsEntry("p_harv_auth_metrics_id", "5")
        .containsEntry("p_email_recd_date", "2026-01-03")
        .containsEntry("p_acceptance_date", "2026-01-04")
        .containsEntry("p_fn_consult_end_date", null)
        .containsEntry("p_decision_date", null)
        .containsEntry("p_update_userid", USER);
  }

  @Test
  void saveSendsAnExistingDecisionDate() {
    tamf(null, null, "2026-03-01");
    service.save(FILE, APP, new TenureAppMetricsSaveRequest(
        null, null, null, null, "2026-03-02", null), USER);
    verify(pkg).save(argThat(in -> "2026-03-02".equals(in.get("p_decision_date"))));
  }

  @Test
  void aFailedCheckOrPackageRefusalIs400() {
    assertThatThrownBy(() -> service.save(FILE, APP, new TenureAppMetricsSaveRequest(
        "2027-01-01", null, null, null, null, null), USER))
        .hasMessageContaining("must be less than or equal to today's date");
    verify(pkg, never()).save(any());

    tamf(null, null, "2026-03-01");
    when(pkg.save(any())).thenReturn("fta.web.error.user.custom.msg: Decision Date may be"
        + " modified or changed but it cannot be cleared or set to null. Please press Cancel.;");
    assertThatThrownBy(() -> service.save(FILE, APP, new TenureAppMetricsSaveRequest(
        null, null, null, null, null, null), USER))
        .isInstanceOf(ResponseStatusException.class)
        .hasMessageContaining("cannot be cleared");
  }

  @Test
  void placeOnHoldAddsAHoldToTheMetricsRecord() {
    tamf(null, null, null);
    when(pkg.hold(argThat(in -> in != null && "ADD_NEW".equals(in.get("p_action")))))
        .thenReturn(Map.of());
    service.placeOnHold(FILE, APP,
        new TenureAppHoldRequest("2026-12-01", null, "LIC", "waiting", null), USER);
    verify(pkg).hold(argThat(in -> in != null && "ADD_NEW".equals(in.get("p_action"))
        && "5".equals(in.get("p_harv_auth_metrics_id"))
        && "2026-12-01".equals(in.get("p_application_hold_start_date"))
        && in.get("p_application_hold_end_date") == null
        && USER.equals(in.get("p_entry_userid"))));
  }

  @Test
  void placeOnHoldWhileAHoldRunsIs409() {
    tamf(9L, null, null);
    assertThatThrownBy(() -> service.placeOnHold(FILE, APP,
        new TenureAppHoldRequest("2026-12-01", null, "LIC", null, null), USER))
        .extracting(e -> ((ResponseStatusException) e).getStatusCode())
        .isEqualTo(HttpStatus.CONFLICT);
    verify(pkg, never()).hold(argThat(in -> in != null && "ADD_NEW".equals(in.get("p_action"))));
  }

  @Test
  void onlyTheLatestHoldCanBeChanged() {
    tamf(9L, null, null);
    assertThatThrownBy(() -> service.updateHold(FILE, APP, 8L,
        new TenureAppHoldRequest("2026-12-01", null, "LIC", null, 2), USER))
        .extracting(e -> ((ResponseStatusException) e).getStatusCode())
        .isEqualTo(HttpStatus.CONFLICT);
    assertThatThrownBy(() -> service.deleteHold(FILE, APP, 8L, 2))
        .extracting(e -> ((ResponseStatusException) e).getStatusCode())
        .isEqualTo(HttpStatus.CONFLICT);
  }

  @Test
  void anotherUsersChangeIs409AndAnOverlapIs400() {
    tamf(9L, null, null);
    when(pkg.hold(argThat(in -> in != null && "END_HOLD".equals(in.get("p_action")))))
        .thenReturn(Map.of("p_error_message",
            "fta.web.usr.database.record.modified:FTA_953_APPLICATION_HOLD.END_HOLD,"
                + "APPLICATION_HOLD_METRICS;"));
    assertThatThrownBy(() -> service.endHold(FILE, APP, 9L,
        new TenureAppHoldRequest("2026-12-01", "2026-12-10", "LIC", null, 2), USER))
        .extracting(e -> ((ResponseStatusException) e).getStatusCode())
        .isEqualTo(HttpStatus.CONFLICT);

    when(pkg.hold(argThat(in -> in != null && "UPDATE".equals(in.get("p_action")))))
        .thenReturn(Map.of("p_error_message", "fta.web.error.user.custom.msg: This hold overlaps"
            + " with an existing hold: 2026-01-01 to 2026-01-09"));
    assertThatThrownBy(() -> service.updateHold(FILE, APP, 9L,
        new TenureAppHoldRequest("2026-01-05", null, "LIC", null, 2), USER))
        .isInstanceOf(ResponseStatusException.class)
        .hasMessageContaining("This hold overlaps with an existing hold")
        .extracting(e -> ((ResponseStatusException) e).getStatusCode())
        .isEqualTo(HttpStatus.BAD_REQUEST);
  }

  @Test
  void endingAnEndedHoldIs409() {
    tamf(9L, "2026-02-05", null);
    assertThatThrownBy(() -> service.endHold(FILE, APP, 9L,
        new TenureAppHoldRequest("2026-02-01", "2026-02-06", "LIC", null, 2), USER))
        .hasMessageContaining(TenureAppMetricsRules.HOLD_ENDED);
  }

  @Test
  void deleteSendsTheRevisionCount() {
    tamf(9L, null, null);
    when(pkg.hold(argThat(in -> in != null && "DELETE".equals(in.get("p_action")))))
        .thenReturn(Map.of());
    service.deleteHold(FILE, APP, 9L, 2);
    verify(pkg).hold(argThat(in -> in != null && "DELETE".equals(in.get("p_action"))
        && "9".equals(in.get("p_application_hold_metrics_id"))
        && "2".equals(in.get("p_revision_count"))));
  }

  @Test
  void exportNeedsAMetricsRecord() {
    tamf(null, null, null);
    ApplicationMetricsService.Workbook wb = new ApplicationMetricsService.Workbook("x.xlsx",
        new byte[] {1});
    when(export.exportSingle(anyLong())).thenReturn(wb);
    assertThat(service.export(FILE, APP)).isSameAs(wb);
    verify(export).exportSingle(5L);
  }

  @Test
  void aReadErrorIsReported() {
    Map<String, String> v = new HashMap<>();
    v.put("p_error_message", "fta.web.usr.database.record.invalid:FTA_952X_TAMF_DET,GET,"
        + "TENURE_APPLICATION;");
    when(pkg.read(anyString(), anyString(), anyLong())).thenReturn(new Tamf(v, List.of()));
    assertThatThrownBy(() -> service.get(FILE, APP))
        .hasMessageContaining("No Records Found");
  }
}
