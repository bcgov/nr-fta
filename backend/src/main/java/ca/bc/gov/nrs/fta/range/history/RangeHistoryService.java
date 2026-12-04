package ca.bc.gov.nrs.fta.range.history;

import ca.bc.gov.nrs.fta.range.history.RangeHistoryDtos.FieldChange;
import ca.bc.gov.nrs.fta.range.history.RangeHistoryDtos.HistoryDto;
import ca.bc.gov.nrs.fta.range.history.RangeHistoryDtos.HistoryEvent;
import ca.bc.gov.nrs.fta.range.history.RangeHistoryRules.FileSnapshot;
import ca.bc.gov.nrs.fta.shared.sql.ClientNameSql;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/**
 * The range tenure History tab: what the database records about a range file's past. Not in
 * legacy; built from what is kept.
 *
 * <ul>
 *   <li>The file record (status, status date, file type, district, zone, management unit):
 *       every change, from {@code PROV_FOREST_USE_AUDIT}, with the status changes' comments
 *       from {@code FDC_AUDIT_LOG}.</li>
 *   <li>The range tenure record, clients, land base and notes: no audit table, so only when
 *       each record was added, and when it was last changed and by whom. A land base record
 *       removed (de-activated) shows its removal.</li>
 * </ul>
 *
 * <p>Range-specific fields (hay cutting area, tonnes, retirement date, file name), special
 * conditions, range usage and billing keep no history, so they don't appear.
 */
@Service
public class RangeHistoryService {

  private static final int NOTE_EXCERPT = 120;

  private static final String EXISTS_SQL =
      "SELECT COUNT(*) FROM the.prov_forest_use WHERE forest_file_id = :id";

  /** PFU_B_I_U_D's copies. Its own ENTRY_TIMESTAMP is when the change was written. */
  static final String FILE_AUDIT_SQL =
      """
      SELECT a.action,
             a.file_status_st,
             fsc.description               AS file_status_desc,
             a.file_status_date,
             a.file_type_code,
             ou.org_unit_code              AS district_code,
             ou.org_unit_name              AS district_name,
             a.district_admin_zone,
             a.mgmt_unit_type,
             a.mgmt_unit_id,
             a.pfu_entry_userid,
             a.pfu_update_userid,
             a.entry_timestamp             AS audited_at
        FROM the.prov_forest_use_audit a
        LEFT JOIN the.tenure_file_status_code fsc
               ON fsc.tenure_file_status_code = a.file_status_st
        LEFT JOIN the.org_unit ou ON ou.org_unit_no = a.forest_region
       WHERE a.forest_file_id = :id
       ORDER BY a.entry_timestamp, a.pfu_revision_count
      """;

  /** The file-level columns only; a range file has no mark or block. */
  static final String STATUS_LOG_SQL =
      """
      SELECT f.b_file_status_st, bs.description AS b_status_desc,
             f.a_file_status_st, aft.description AS a_status_desc,
             f.b_file_award_dt, f.a_file_award_dt,
             f.b_file_expiry_dt, f.a_file_expiry_dt,
             f.b_file_tenure_term, f.a_file_tenure_term,
             f.b_file_extend_dt, f.a_file_extend_dt,
             f.b_file_extend_cnt, f.a_file_extend_cnt,
             f.change_comments, f.entry_userid, f.entry_timestamp
        FROM the.fdc_audit_log f
        LEFT JOIN the.tenure_file_status_code bs ON bs.tenure_file_status_code = f.b_file_status_st
        LEFT JOIN the.tenure_file_status_code aft
               ON aft.tenure_file_status_code = f.a_file_status_st
       WHERE f.forest_file_id = :id
         AND f.timber_mark IS NULL
         AND f.cut_block_id IS NULL
       ORDER BY f.entry_timestamp
      """;

  static final String RANGE_TENURE_SQL =
      """
      SELECT rt.entry_userid, rt.entry_timestamp, rt.update_userid, rt.update_timestamp
        FROM the.range_tenure rt
       WHERE rt.forest_file_id = :id
      """;

  static final String CLIENTS_SQL =
      """
      SELECT ffc.client_number, ffc.client_locn_code,
             %s                            AS client_name,
             fctc.description              AS client_type_desc,
             ffc.licensee_start_date, ffc.licensee_end_date,
             ffc.entry_userid, ffc.entry_timestamp, ffc.update_userid, ffc.update_timestamp
        FROM the.forest_file_client ffc
        LEFT JOIN the.file_client_type_code fctc
               ON fctc.file_client_type_code = ffc.forest_file_client_type_code
        LEFT JOIN the.forest_client fc ON fc.client_number = ffc.client_number
       WHERE ffc.forest_file_id = :id
      """.formatted(ClientNameSql.displayName("fc"));

  static final String LAND_BASE_SQL =
      """
      SELECT rlb.description, rlb.range_land_base_pid, rlb.range_land_base_id,
             rlb.range_land_base_act_ind,
             rlb.entry_userid, rlb.entry_timestamp, rlb.update_userid, rlb.update_timestamp
        FROM the.range_land_base rlb
       WHERE rlb.forest_file_id = :id
      """;

  static final String NOTES_SQL =
      """
      SELECT pfn.note, pfn.revision_count,
             pfn.entry_userid, pfn.entry_timestamp, pfn.update_userid, pfn.update_timestamp
        FROM the.provforest_note pfn
       WHERE pfn.forest_file_id = :id
      """;

  private final NamedParameterJdbcTemplate jdbc;

  public RangeHistoryService(NamedParameterJdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  /**
   * The file's history, newest first.
   *
   * @throws ResponseStatusException 404 if the file does not exist
   */
  public HistoryDto history(String forestFileId) {
    MapSqlParameterSource p = new MapSqlParameterSource("id", forestFileId);
    Integer count = jdbc.queryForObject(EXISTS_SQL, p, Integer.class);
    if (count == null || count == 0) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "File not found.");
    }

    List<FileSnapshot> snapshots = jdbc.query(FILE_AUDIT_SQL, p, (rs, i) -> snapshot(rs));
    List<HistoryEvent> fileEvents = RangeHistoryRules.fileEvents(snapshots);
    List<HistoryEvent> statusEvents = jdbc.query(STATUS_LOG_SQL, p, (rs, i) -> statusEvent(rs));

    List<HistoryEvent> events = new ArrayList<>(
        RangeHistoryRules.mergeStatusChanges(fileEvents, statusEvents));
    jdbc.query(RANGE_TENURE_SQL, p, rs -> {
      addRecord(events, rs, "Range tenure", "Range tenure details", null);
    });
    jdbc.query(CLIENTS_SQL, p, rs -> {
      addRecord(events, rs, "Client", clientDetail(rs), null);
    });
    jdbc.query(LAND_BASE_SQL, p, rs -> {
      boolean removed = "N".equals(rs.getString("range_land_base_act_ind"));
      addRecord(events, rs, "Land base", landBaseDetail(rs), removed ? "Removed" : null);
    });
    jdbc.query(NOTES_SQL, p, rs -> {
      String detail = RangeHistoryRules.excerpt(rs.getString("note"), NOTE_EXCERPT);
      long revisions = rs.getLong("revision_count");
      // A note is saved with revision 1; a higher count means it was edited.
      addRecord(events, rs, "Note", detail, revisions > 1 ? "Edited" : "");
    });

    LocalDateTime since = snapshots.isEmpty() ? null : snapshots.get(0).when();
    return new HistoryDto(RangeHistoryRules.newestFirst(events), since);
  }

  private static FileSnapshot snapshot(ResultSet rs) throws SQLException {
    Map<String, String> v = new LinkedHashMap<>();
    v.put(RangeHistoryRules.STATUS, RangeHistoryRules.codeDesc(
        rs.getString("file_status_st"), rs.getString("file_status_desc")));
    v.put("Status date", date(rs, "file_status_date"));
    v.put("File type", blankToNull(rs.getString("file_type_code")));
    v.put("District", RangeHistoryRules.codeDesc(
        rs.getString("district_code"), rs.getString("district_name")));
    v.put("Zone", blankToNull(rs.getString("district_admin_zone")));
    v.put("Management unit", blankToNull(join(
        rs.getString("mgmt_unit_type"), rs.getString("mgmt_unit_id"))));
    String action = rs.getString("action");
    // The trigger copies the row's own audit columns: on a delete they name the last editor,
    // not whoever deleted it.
    String user = switch (action == null ? "" : action) {
      case "INSERT" -> blankToNull(rs.getString("pfu_entry_userid"));
      case "DELETE" -> null;
      default -> blankToNull(rs.getString("pfu_update_userid"));
    };
    return new FileSnapshot(action, rs.getObject("audited_at", LocalDateTime.class), user, v);
  }

  private static HistoryEvent statusEvent(ResultSet rs) throws SQLException {
    List<FieldChange> c = new ArrayList<>();
    change(c, RangeHistoryRules.STATUS,
        RangeHistoryRules.codeDesc(rs.getString("b_file_status_st"), rs.getString("b_status_desc")),
        RangeHistoryRules.codeDesc(rs.getString("a_file_status_st"), rs.getString("a_status_desc")));
    change(c, "Issue date", date(rs, "b_file_award_dt"), date(rs, "a_file_award_dt"));
    change(c, "Expiry date", date(rs, "b_file_expiry_dt"), date(rs, "a_file_expiry_dt"));
    change(c, "Term (months)", rs.getString("b_file_tenure_term"),
        rs.getString("a_file_tenure_term"));
    change(c, "Replacement date", date(rs, "b_file_extend_dt"), date(rs, "a_file_extend_dt"));
    change(c, "Replacement count", rs.getString("b_file_extend_cnt"),
        rs.getString("a_file_extend_cnt"));
    return new HistoryEvent(
        rs.getObject("entry_timestamp", LocalDateTime.class),
        blankToNull(rs.getString("entry_userid")),
        RangeHistoryRules.FILE,
        "Changed",
        c,
        null,
        blankToNull(rs.getString("change_comments")));
  }

  /**
   * A record without an audit table: its creation, then its last change when that came later.
   *
   * @param lastAction "Removed", "Edited" or null ("Last changed"); empty for none at all
   */
  private static void addRecord(List<HistoryEvent> events, ResultSet rs, String area,
      String detail, String lastAction) throws SQLException {
    LocalDateTime entered = rs.getObject("entry_timestamp", LocalDateTime.class);
    LocalDateTime updated = rs.getObject("update_timestamp", LocalDateTime.class);
    events.add(new HistoryEvent(entered, blankToNull(rs.getString("entry_userid")), area, "Added",
        List.of(), detail, null));
    boolean removed = "Removed".equals(lastAction);
    if (removed || (!"".equals(lastAction)
        && RangeHistoryRules.changedAfterCreation(entered, updated))) {
      events.add(new HistoryEvent(updated, blankToNull(rs.getString("update_userid")), area,
          lastAction == null ? "Last changed" : lastAction, List.of(), detail, null));
    }
  }

  private static String clientDetail(ResultSet rs) throws SQLException {
    StringBuilder b = new StringBuilder();
    b.append(join(rs.getString("client_number"), rs.getString("client_locn_code")));
    String name = blankToNull(rs.getString("client_name"));
    if (name != null) {
      b.append(' ').append(name);
    }
    String type = blankToNull(rs.getString("client_type_desc"));
    if (type != null) {
      b.append(" (").append(type).append(')');
    }
    return b.toString();
  }

  private static String landBaseDetail(ResultSet rs) throws SQLException {
    List<String> parts = new ArrayList<>();
    String pid = blankToNull(rs.getString("range_land_base_pid"));
    if (pid != null) {
      parts.add("PID " + pid);
    }
    String id = blankToNull(rs.getString("range_land_base_id"));
    if (id != null) {
      parts.add("ID " + id);
    }
    String desc = blankToNull(rs.getString("description"));
    if (desc != null) {
      parts.add(RangeHistoryRules.excerpt(desc, NOTE_EXCERPT));
    }
    return parts.isEmpty() ? null : String.join(" · ", parts);
  }

  private static void change(List<FieldChange> c, String field, String before, String after) {
    if (!Objects.equals(before, after)) {
      c.add(new FieldChange(field, before, after));
    }
  }

  private static String date(ResultSet rs, String column) throws SQLException {
    LocalDate d = rs.getObject(column, LocalDate.class);
    return d == null ? null : d.toString();
  }

  private static String join(String a, String b) {
    String x = blankToNull(a);
    String y = blankToNull(b);
    if (x == null) {
      return y;
    }
    return y == null ? x : x + " " + y;
  }

  private static String blankToNull(String s) {
    return s == null || s.isBlank() ? null : s.trim();
  }
}
