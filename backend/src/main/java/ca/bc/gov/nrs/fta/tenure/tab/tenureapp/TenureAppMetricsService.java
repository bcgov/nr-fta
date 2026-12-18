package ca.bc.gov.nrs.fta.tenure.tab.tenureapp;

import ca.bc.gov.nrs.fta.tenure.metrics.ApplicationMetricsService;
import ca.bc.gov.nrs.fta.tenure.metrics.ApplicationMetricsService.Workbook;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.TenureAppMetricsDtos.TenureAppFeatureColumns;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.TenureAppMetricsDtos.TenureAppHoldDto;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.TenureAppMetricsDtos.TenureAppHoldRequest;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.TenureAppMetricsDtos.TenureAppMetricsDto;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.TenureAppMetricsDtos.TenureAppMetricsSaveRequest;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.TenureAppMetricsPackage.Tamf;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * A tenure application's details and metrics — legacy FTA952 (Tenure Application Detail, the
 * Details/Metrics button on FTA950's rows) and FTA953 (Application Hold, its hold popup).
 *
 * <p>Both legacy packages are called rather than ported: {@code FTA_952X_TAMF_DET} reads the
 * application (dates, metrics, latest hold, day counts, map features) and saves its metrics;
 * {@code FTA_953_APPLICATION_HOLD} reads, places, edits, ends and deletes a hold. This adds the
 * forms' field checks and the screen's button gates ({@link TenureAppMetricsRules}) and, like the
 * action classes, rolls the work back when the package reports an error, and reads the screen
 * again after a change.
 *
 * <p>Who may write is the URL rule (FTA_ADMIN and the two harvest roles, legacy's Feature Admin,
 * Senior Admin and Admin Staff); anyone who reads the tenure's applications may read this.
 */
@Service
public class TenureAppMetricsService {

  private static final ZoneId PACIFIC = ZoneId.of("America/Vancouver");

  /** fta.web.warning.save.success. */
  static final String SAVED = "Save successful.";

  /** fta_952x_tamf_det's salvage type for a wildfire salvage cutting permit. */
  private static final String WILDFIRE_SALVAGE = "WFC";

  private final TenureAppMetricsPackage pkg;
  private final TenureAppIssuePermitDao apps;
  private final ApplicationMetricsService export;
  private final Clock clock;

  @Autowired
  public TenureAppMetricsService(
      TenureAppMetricsPackage pkg, TenureAppIssuePermitDao apps, ApplicationMetricsService export) {
    this(pkg, apps, export, Clock.system(PACIFIC));
  }

  TenureAppMetricsService(
      TenureAppMetricsPackage pkg,
      TenureAppIssuePermitDao apps,
      ApplicationMetricsService export,
      Clock clock) {
    this.pkg = pkg;
    this.apps = apps;
    this.export = export;
    this.clock = clock;
  }

  // ------------------------------------------------------------------ read

  /**
   * The application's details and metrics.
   *
   * @throws ResponseStatusException 404 when the application is not on the file; 500 with the
   *     package's message when it reports one
   */
  public TenureAppMetricsDto get(String forestFileId, long tenureAppId) {
    requireOnFile(forestFileId, tenureAppId);
    return read(forestFileId, tenureAppId);
  }

  private TenureAppMetricsDto read(String forestFileId, long tenureAppId) {
    String fileType = apps.fileType(forestFileId)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Tenure not found."));
    Tamf t = pkg.read(forestFileId, fileType, tenureAppId);
    String raw = t.values().get("p_error_message");
    String error = TenureAppMetricsRules.errorPart(raw);
    if (error != null) {
      throw new ResponseStatusException(
          HttpStatus.INTERNAL_SERVER_ERROR, TenureAppLegacyMessages.readable(error));
    }

    Long metricsId = TenureAppMetricsPackage.toLong(t.get("p_harv_auth_metrics_id"));
    LocalDate email = date(t.get("p_email_recd_date"));
    LocalDate decision = date(t.get("p_decision_date"));
    LocalDate issuance = date(t.get("p_issuance_date"));
    TenureAppHoldDto latest = latestHold(t);

    return new TenureAppMetricsDto(
        tenureAppId,
        forestFileId,
        t.get("p_ten_app_type"),
        t.get("p_ta_state_code"),
        metricsId,
        date(t.get("p_submission_date")),
        email,
        date(t.get("p_acceptance_date")),
        date(t.get("p_fn_consult_start_date")),
        date(t.get("p_fn_consult_end_date")),
        decision,
        issuance,
        WILDFIRE_SALVAGE.equals(t.get("p_salvage_type_code")),
        latest,
        latest != null && latest.endDate() == null,
        integer(t.get("p_days_on_hold")),
        integer(t.get("p_num_holds")),
        integer(t.get("p_total_daysonhold")),
        integer(t.get("p_days_in_process")),
        integer(t.get("p_net_days")),
        TenureAppMetricsRules.actions(metricsId, email, latest, decision, issuance),
        columns(t, fileType),
        t.features(),
        pkg.holdReasons(latest == null ? null : latest.reasonCode()),
        TenureAppMetricsRules.warningText(raw));
  }

  /**
   * The latest hold FTA952's GET names, read through FTA953's GET for its code and revision
   * count (FTA952 returns the reason's description only).
   */
  private TenureAppHoldDto latestHold(Tamf t) {
    Long holdId = TenureAppMetricsPackage.toLong(t.get("p_application_hold_metrics_id"));
    if (holdId == null) {
      return null;
    }
    Map<String, String> in = new HashMap<>();
    in.put("p_action", "GET");
    in.put("p_application_hold_metrics_id", holdId.toString());
    Map<String, String> out = pkg.hold(in);
    String error = out.get("p_error_message");
    if (error != null && !error.isBlank()) {
      throw new ResponseStatusException(
          HttpStatus.INTERNAL_SERVER_ERROR, TenureAppLegacyMessages.readable(error));
    }
    return new TenureAppHoldDto(
        holdId,
        date(blankToNull(out.get("p_application_hold_start_date"))),
        date(blankToNull(out.get("p_application_hold_end_date"))),
        blankToNull(out.get("p_application_hold_reason_cd")),
        t.get("p_application_hold_reason_cd"),
        blankToNull(out.get("p_application_hold_notes")),
        integer(blankToNull(out.get("p_revision_count"))));
  }

  private static TenureAppFeatureColumns columns(Tamf t, String fileType) {
    return new TenureAppFeatureColumns(
        yes(t, "p_show_amend_id_ind"),
        yes(t, "p_show_location_ind"),
        yes(t, "p_show_cp_ind"),
        yes(t, "p_show_mark_ind"),
        yes(t, "p_show_cutblock_ind"),
        yes(t, "p_show_chart_area_ind"),
        yes(t, "p_show_map_block_ind"),
        t.get("p_block_header_name"),
        yes(t, "p_show_p_of_c_ind"),
        yes(t, "p_show_chart_volume_ind"),
        "F05".equals(fileType),
        yes(t, "p_show_area_ind"),
        yes(t, "p_show_volume_ind"),
        yes(t, "p_show_length_ind"));
  }

  // ------------------------------------------------------------------ FTA952 Save

  /**
   * FTA952's Save: adds the application's metrics record, or updates it and the decision and
   * issued dates. As on legacy's screen, a decision or issued date the application does not have
   * yet is not taken.
   *
   * @throws ResponseStatusException 404 when the application is not on the file; 400 on a failed
   *     check or the package's refusal
   */
  @Transactional
  public TenureAppMetricsDto save(
      String forestFileId, long tenureAppId, TenureAppMetricsSaveRequest q, String userId) {
    requireOnFile(forestFileId, tenureAppId);
    TenureAppMetricsSaveRequest req = q == null
        ? new TenureAppMetricsSaveRequest(null, null, null, null, null, null)
        : q;
    refuse(TenureAppMetricsRules.validateMetrics(req, LocalDate.now(clock)));
    TenureAppMetricsDto current = read(forestFileId, tenureAppId);

    Map<String, String> in = new HashMap<>();
    in.put("p_forest_file_id", forestFileId);
    in.put("p_tenure_app_id", Long.toString(tenureAppId));
    in.put("p_harv_auth_metrics_id", metricsIdOf(current));
    in.put("p_email_recd_date", blankToNull(req.emailRecdDate()));
    in.put("p_acceptance_date", blankToNull(req.acceptanceDate()));
    in.put("p_fn_consult_start_date", blankToNull(req.fnConsultStartDate()));
    in.put("p_fn_consult_end_date", blankToNull(req.fnConsultEndDate()));
    in.put("p_decision_date",
        current.actions().decisionDateEditable() ? blankToNull(req.decisionDate()) : null);
    in.put("p_issuance_date",
        current.actions().issuanceDateEditable() ? blankToNull(req.issuanceDate()) : null);
    in.put("p_update_userid", userId);
    fail(pkg.save(in));
    return read(forestFileId, tenureAppId);
  }

  // ------------------------------------------------------------------ FTA953

  /**
   * Place on Hold (FTA953 ADD_NEW): a new hold on the application's metrics record.
   *
   * @throws ResponseStatusException 409 when the screen would not offer it; 400 on a failed
   *     check or the package's refusal (an overlapping hold)
   */
  @Transactional
  public TenureAppMetricsDto placeOnHold(
      String forestFileId, long tenureAppId, TenureAppHoldRequest q, String userId) {
    requireOnFile(forestFileId, tenureAppId);
    TenureAppHoldRequest req = orEmpty(q);
    refuse(TenureAppMetricsRules.validatePlaceOnHold(req, LocalDate.now(clock)));
    TenureAppMetricsDto current = read(forestFileId, tenureAppId);
    if (!current.actions().placeOnHold()) {
      throw new ResponseStatusException(
          HttpStatus.CONFLICT, TenureAppMetricsRules.PLACE_ON_HOLD_BLOCKED);
    }
    Map<String, String> in = holdArgs("ADD_NEW", null, current, req, userId);
    in.put("p_application_hold_end_date", null);
    in.put("p_revision_count", null);
    failHold(pkg.hold(in));
    return read(forestFileId, tenureAppId);
  }

  /**
   * Edit Current Hold's Save (FTA953 UPDATE).
   *
   * @throws ResponseStatusException 409 when it is not the latest hold, or another user changed
   *     it; 400 on a failed check or the package's refusal
   */
  @Transactional
  public TenureAppMetricsDto updateHold(
      String forestFileId, long tenureAppId, long holdId, TenureAppHoldRequest q, String userId) {
    requireOnFile(forestFileId, tenureAppId);
    TenureAppHoldRequest req = orEmpty(q);
    refuse(TenureAppMetricsRules.validateUpdateHold(req, LocalDate.now(clock)));
    TenureAppMetricsDto current = read(forestFileId, tenureAppId);
    requireLatest(current, holdId);
    failHold(pkg.hold(holdArgs("UPDATE", holdId, current, req, userId)));
    return read(forestFileId, tenureAppId);
  }

  /**
   * End Hold (FTA953 END_HOLD): records the end date (the other fields may change with it).
   *
   * @throws ResponseStatusException 409 when it is not the latest hold, it has ended, or another
   *     user changed it; 400 on a failed check or the package's refusal
   */
  @Transactional
  public TenureAppMetricsDto endHold(
      String forestFileId, long tenureAppId, long holdId, TenureAppHoldRequest q, String userId) {
    requireOnFile(forestFileId, tenureAppId);
    TenureAppHoldRequest req = orEmpty(q);
    refuse(TenureAppMetricsRules.validateEndHold(req, LocalDate.now(clock)));
    TenureAppMetricsDto current = read(forestFileId, tenureAppId);
    requireLatest(current, holdId);
    if (!current.actions().endHold()) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, TenureAppMetricsRules.HOLD_ENDED);
    }
    failHold(pkg.hold(holdArgs("END_HOLD", holdId, current, req, userId)));
    return read(forestFileId, tenureAppId);
  }

  /**
   * Delete Hold (FTA953 DELETE), from Edit Current Hold.
   *
   * @throws ResponseStatusException 409 when it is not the latest hold, or another user changed
   *     it
   */
  @Transactional
  public TenureAppMetricsDto deleteHold(
      String forestFileId, long tenureAppId, long holdId, Integer revisionCount) {
    requireOnFile(forestFileId, tenureAppId);
    TenureAppMetricsDto current = read(forestFileId, tenureAppId);
    requireLatest(current, holdId);
    Map<String, String> in = new HashMap<>();
    in.put("p_action", "DELETE");
    in.put("p_application_hold_metrics_id", Long.toString(holdId));
    in.put("p_harv_auth_metrics_id", metricsIdOf(current));
    in.put("p_revision_count", revisionCount == null ? null : revisionCount.toString());
    failHold(pkg.hold(in));
    return read(forestFileId, tenureAppId);
  }

  // ------------------------------------------------------------------ Export

  /**
   * FTA952's Export: the metrics workbook (FTA008's sheets) for this application.
   *
   * @throws ResponseStatusException 404 when the application is not on the file; 409 when it has
   *     no metrics record yet
   */
  public Workbook export(String forestFileId, long tenureAppId) {
    requireOnFile(forestFileId, tenureAppId);
    TenureAppMetricsDto current = read(forestFileId, tenureAppId);
    if (current.harvAuthMetricsId() == null) {
      throw new ResponseStatusException(
          HttpStatus.CONFLICT, "The application has no metrics to export; save them first.");
    }
    return export.exportSingle(current.harvAuthMetricsId());
  }

  // ------------------------------------------------------------------ helpers

  private void requireOnFile(String forestFileId, long tenureAppId) {
    if (apps.applicationState(forestFileId, tenureAppId).isEmpty()) {
      throw new ResponseStatusException(
          HttpStatus.NOT_FOUND, "Tenure application " + tenureAppId + " is not on this file.");
    }
  }

  private static void requireLatest(TenureAppMetricsDto current, long holdId) {
    if (current.latestHold() == null || current.latestHold().holdId() != holdId) {
      throw new ResponseStatusException(
          HttpStatus.CONFLICT, TenureAppMetricsRules.NOT_LATEST_HOLD);
    }
  }

  private static Map<String, String> holdArgs(
      String action, Long holdId, TenureAppMetricsDto current, TenureAppHoldRequest q,
      String userId) {
    Map<String, String> in = new HashMap<>();
    in.put("p_action", action);
    in.put("p_application_hold_metrics_id", holdId == null ? null : holdId.toString());
    in.put("p_harv_auth_metrics_id", metricsIdOf(current));
    in.put("p_application_hold_start_date", blankToNull(q.startDate()));
    in.put("p_application_hold_end_date", blankToNull(q.endDate()));
    in.put("p_application_hold_reason_cd", blankToNull(q.reasonCode()));
    in.put("p_application_hold_notes", blankToNull(q.notes()));
    in.put("p_revision_count", q.revisionCount() == null ? null : q.revisionCount().toString());
    in.put("p_entry_userid", userId);
    in.put("p_update_userid", userId);
    return in;
  }

  private static String metricsIdOf(TenureAppMetricsDto current) {
    return current.harvAuthMetricsId() == null ? null : current.harvAuthMetricsId().toString();
  }

  private static TenureAppHoldRequest orEmpty(TenureAppHoldRequest q) {
    return q == null ? new TenureAppHoldRequest(null, null, null, null, null) : q;
  }

  private static void refuse(List<String> errors) {
    if (!errors.isEmpty()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, String.join(" ", errors));
    }
  }

  /** FTA952 SAVE: 400 with the package's message (rolling back) when it gave one. */
  private static void fail(String error) {
    String message = TenureAppLegacyMessages.readable(error);
    if (message != null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
  }

  /** FTA953: 409 when another user changed the hold, else 400, rolling back. */
  private static void failHold(Map<String, String> out) {
    String error = out.get("p_error_message");
    String message = TenureAppLegacyMessages.readable(error);
    if (message != null) {
      throw new ResponseStatusException(
          error.contains("fta.web.usr.database.record.modified")
              ? HttpStatus.CONFLICT
              : HttpStatus.BAD_REQUEST,
          message);
    }
  }

  private static boolean yes(Tamf t, String param) {
    return "Y".equals(t.get(param));
  }

  private static String blankToNull(String s) {
    return s == null || s.isBlank() ? null : s.trim();
  }

  private static LocalDate date(String s) {
    if (s == null) {
      return null;
    }
    try {
      return LocalDate.parse(s.length() > 10 ? s.substring(0, 10) : s);
    } catch (DateTimeParseException e) {
      return null;
    }
  }

  private static Integer integer(String s) {
    Long l = TenureAppMetricsPackage.toLong(s);
    return l == null ? null : l.intValue();
  }
}
