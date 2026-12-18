package ca.bc.gov.nrs.fta.tenure.tab.tenureapp;

import ca.bc.gov.nrs.fta.shared.dto.CodeOptionDto;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.TenureAppMetricsDtos.TenureAppFeatureDto;
import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Calls the two legacy packages behind FTA952 and FTA953, as their action classes did:
 *
 * <ul>
 *   <li>{@code THE.FTA_952X_TAMF_DET.mainline} — {@code GET} (the file header, the application's
 *       dates, metrics, latest hold, day counts and map features) and {@code SAVE} (the metrics
 *       record, added or updated, and the decision and issued dates);
 *   <li>{@code THE.FTA_953_APPLICATION_HOLD.mainline} — {@code GET} one hold, {@code ADD_NEW},
 *       {@code UPDATE}, {@code END_HOLD} and {@code DELETE} (the last four check that holds do
 *       not overlap).
 * </ul>
 *
 * <p>Every MAINLINE parameter is {@code IN OUT VARCHAR2} (FTA952's last is its map feature
 * cursor). Neither package commits; the caller's transaction does, and is rolled back when
 * {@code p_error_message} comes back set, as legacy's {@code store.rollback()}.
 */
@Component
public class TenureAppMetricsPackage {

  /** FTA_952X_TAMF_DET.mainline's VARCHAR2 parameters in order; the cursor follows them. */
  static final List<String> TAMF_PARAMS = List.of(
      "p_action", "p_forest_file_id", "p_pfu_revision_count", "p_cutting_permit_id",
      "p_cut_block_id", "p_file_type_cd", "p_file_type_desc", "p_admin_org", "p_licencee",
      "p_status", "p_status_date", "p_award_date", "p_expiry_date", "p_tenure_app_id",
      "p_ten_app_type", "p_show_mark_ind", "p_show_cp_ind", "p_show_cutblock_ind",
      "p_show_volume_ind", "p_show_chart_volume_ind", "p_show_location_ind", "p_show_area_ind",
      "p_show_length_ind", "p_show_chart_area_ind", "p_show_chart_block_ind",
      "p_show_map_block_ind", "p_show_p_of_c_ind", "p_block_header_name", "p_show_amend_id_ind",
      "p_harv_auth_metrics_id", "p_metric_hva_skey", "p_email_recd_date", "p_acceptance_date",
      "p_fn_consult_start_date", "p_fn_consult_end_date", "p_revision_count",
      "p_entry_timestamp", "p_update_userid", "p_update_timestamp", "p_submission_date",
      "p_application_hold_metrics_id", "p_hold_harv_auth_metrics_id",
      "p_application_hold_start_date", "p_application_hold_end_date",
      "p_application_hold_reason_cd", "p_application_hold_notes", "p_hold_revision_count",
      "p_hold_entry_userid", "p_hold_entry_timestamp", "p_hold_update_userid",
      "p_hold_update_timestamp", "p_decision_date", "p_issuance_date", "p_salvage_type_code",
      "p_ta_state_code", "p_total_daysonhold", "p_days_in_process", "p_days_on_hold",
      "p_net_days", "p_num_holds", "p_error_message");

  /**
   * FTA_952X_TAMF_DET.mainline bound by name: every VARCHAR2 in (binds 1..n), then out
   * (n+1..2n), then the cursor (2n+1). An action that opens no cursor (SAVE, an error, a failed
   * application) leaves it closed; an empty one stands in, so the driver never sees an unopened
   * cursor.
   */
  static final String TAMF_CALL = tamfCall();

  /** FTA_953_APPLICATION_HOLD.mainline's parameters in order, all IN OUT VARCHAR2. */
  static final List<String> HOLD_PARAMS = List.of(
      "p_action", "p_application_hold_metrics_id", "p_harv_auth_metrics_id",
      "p_application_hold_start_date", "p_application_hold_end_date",
      "p_application_hold_reason_cd", "p_application_hold_notes", "p_revision_count",
      "p_entry_userid", "p_update_userid", "p_error_message");

  static final String HOLD_CALL = "BEGIN the.fta_953_application_hold.mainline("
      + String.join(", ",
          HOLD_PARAMS.stream().map(p -> p + " => ?").toList())
      + "); END;";

  /**
   * The Hold Reason drop-down: FTA_CODE_LISTS.GET_APPL_HOLD_REASON_CD's table, in its order
   * (by code), without expired reasons, except the one the hold already has.
   */
  private static final String HOLD_REASONS_SQL =
      """
      SELECT application_hold_reason_code AS code, description
        FROM the.application_hold_reason_code
       WHERE (effective_date <= SYSDATE AND expiry_date > SYSDATE)
          OR application_hold_reason_code = :current
       ORDER BY application_hold_reason_code
      """;

  /** What FTA952's GET or SAVE returned: each parameter by name, and the map features. */
  public record Tamf(Map<String, String> values, List<TenureAppFeatureDto> features) {
    /** A returned parameter, null when blank. */
    public String get(String param) {
      String v = values.get(param);
      return v == null || v.isBlank() ? null : v.trim();
    }
  }

  private final NamedParameterJdbcTemplate named;
  private final JdbcTemplate jdbc;

  public TenureAppMetricsPackage(NamedParameterJdbcTemplate named) {
    this.named = named;
    this.jdbc = named.getJdbcTemplate();
  }

  private static String tamfCall() {
    int n = TAMF_PARAMS.size();
    StringBuilder sb = new StringBuilder("DECLARE v_c the.fta_952x_tamf_det.ref_map_features;"
        + " v_out SYS_REFCURSOR;");
    for (int i = 1; i <= n; i++) {
      sb.append(" v").append(i).append(" VARCHAR2(32767) := ?;");
    }
    sb.append(" BEGIN the.fta_952x_tamf_det.mainline(");
    for (int i = 1; i <= n; i++) {
      sb.append(TAMF_PARAMS.get(i - 1)).append(" => v").append(i).append(", ");
    }
    sb.append("p_map_features_results => v_c);");
    for (int i = 1; i <= n; i++) {
      sb.append(" ? := v").append(i).append(';');
    }
    sb.append(" IF v_c%ISOPEN THEN v_out := v_c;"
        + " ELSE OPEN v_out FOR SELECT NULL FROM dual WHERE 1 = 0; END IF;"
        + " ? := v_out; END;");
    return sb.toString();
  }

  /**
   * FTA952's GET for one application of a file, as Fta952xTamfDetAction.handleGet sent it: the
   * file, its type, the application.
   */
  public Tamf read(String forestFileId, String fileTypeCode, long tenureAppId) {
    Map<String, String> in = new HashMap<>();
    in.put("p_action", "GET");
    in.put("p_forest_file_id", forestFileId);
    in.put("p_file_type_cd", fileTypeCode);
    in.put("p_tenure_app_id", Long.toString(tenureAppId));
    return tamf(in, true);
  }

  /**
   * FTA952's SAVE, as handleSave sent it: the form's values back, with the user.
   *
   * @param in the SAVE inputs by parameter name ({@code p_action} is set here)
   * @return the package's {@code p_error_message}, blank when it passed
   */
  public String save(Map<String, String> in) {
    Map<String, String> args = new HashMap<>(in);
    args.put("p_action", "SAVE");
    return tamf(args, false).values().get("p_error_message");
  }

  private Tamf tamf(Map<String, String> in, boolean readFeatures) {
    int n = TAMF_PARAMS.size();
    return jdbc.execute(
        (Connection con) -> con.prepareCall(TAMF_CALL),
        (CallableStatement cs) -> {
          for (int i = 0; i < n; i++) {
            cs.setString(i + 1, in.get(TAMF_PARAMS.get(i)));
            cs.registerOutParameter(n + i + 1, Types.VARCHAR);
          }
          cs.registerOutParameter(2 * n + 1, Types.REF_CURSOR);
          cs.execute();
          Map<String, String> out = new HashMap<>();
          for (int i = 0; i < n; i++) {
            out.put(TAMF_PARAMS.get(i), cs.getString(n + i + 1));
          }
          List<TenureAppFeatureDto> features = new ArrayList<>();
          try (ResultSet rs = cs.getObject(2 * n + 1, ResultSet.class)) {
            String error = out.get("p_error_message");
            boolean failed = error != null && !TenureAppMetricsRules.warningsOnly(error);
            while (readFeatures && !failed && rs != null && rs.next()) {
              features.add(feature(rs));
            }
          }
          return new Tamf(Collections.unmodifiableMap(out), features);
        });
  }

  /** One row of {@code rec_map_features}, by position (the branches alias some differently). */
  static TenureAppFeatureDto feature(ResultSet rs) throws SQLException {
    return new TenureAppFeatureDto(
        toLong(rs.getString(1)),
        rs.getString(2),
        rs.getString(3),
        rs.getString(4),
        rs.getString(5),
        rs.getString(6),
        rs.getString(7),
        rs.getString(8),
        rs.getString(9),
        rs.getString(10),
        rs.getString(11),
        rs.getString(12),
        rs.getString(13),
        rs.getString(14),
        rs.getString(15),
        rs.getString(16),
        rs.getString(17),
        rs.getString(18),
        rs.getString(19),
        toLong(rs.getString(20)),
        "Y".equalsIgnoreCase(rs.getString(25)),
        rs.getString(27),
        rs.getString(28),
        rs.getString(29),
        toLong(rs.getString(30)),
        trim(rs.getString(26)),
        toLong(rs.getString(21)),
        toLong(rs.getString(22)),
        toLong(rs.getString(23)),
        toLong(rs.getString(24)));
  }

  /**
   * One FTA_953_APPLICATION_HOLD.mainline call.
   *
   * @param in the inputs by parameter name ({@code p_error_message} starts empty)
   * @return every parameter as the package left it
   */
  public Map<String, String> hold(Map<String, String> in) {
    int n = HOLD_PARAMS.size();
    return jdbc.execute(
        (Connection con) -> con.prepareCall(HOLD_CALL),
        (CallableStatement cs) -> {
          for (int i = 0; i < n; i++) {
            String p = HOLD_PARAMS.get(i);
            cs.setString(i + 1, "p_error_message".equals(p) ? null : in.get(p));
            cs.registerOutParameter(i + 1, Types.VARCHAR);
          }
          cs.execute();
          Map<String, String> out = new HashMap<>();
          for (int i = 0; i < n; i++) {
            out.put(HOLD_PARAMS.get(i), cs.getString(i + 1));
          }
          return Collections.unmodifiableMap(out);
        });
  }

  /** The Hold Reason options, keeping {@code currentCode} even when it has expired. */
  public List<CodeOptionDto> holdReasons(String currentCode) {
    return named.query(
        HOLD_REASONS_SQL,
        new MapSqlParameterSource("current", currentCode),
        (rs, i) -> new CodeOptionDto(rs.getString("code"), rs.getString("description")));
  }

  private static String trim(String s) {
    return s == null || s.isBlank() ? null : s.trim();
  }

  static Long toLong(String s) {
    if (s == null || s.isBlank()) {
      return null;
    }
    try {
      return Long.valueOf(s.trim());
    } catch (NumberFormatException e) {
      return null;
    }
  }
}
