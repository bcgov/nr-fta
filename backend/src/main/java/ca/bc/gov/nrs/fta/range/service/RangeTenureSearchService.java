package ca.bc.gov.nrs.fta.range.service;

import ca.bc.gov.nrs.fta.range.dto.RangeTenureSearchDto;
import ca.bc.gov.nrs.fta.shared.csv.CsvStreamingJdbc;
import ca.bc.gov.nrs.fta.shared.dto.PagedResponse;
import ca.bc.gov.nrs.fta.shared.sql.ClientNameSql;
import ca.bc.gov.nrs.fta.shared.sql.ColumnSort;
import ca.bc.gov.nrs.fta.shared.sql.SearchIds;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/**
 * Range tenure search business logic.
 *
 * <p>Ports the legacy Oracle package {@code THE.FTA_001R_TENR_SRCH} (Range
 * Tenure Search) to a native query against the shared {@code THE} schema. The
 * SELECT / FROM list mirrors the package body's {@code GET_LIST} procedure and
 * the WHERE clause mirrors {@code BUILD_WHERE_CLAUSE} — each filter is written in
 * only when its value is supplied, as legacy did. Unlike legacy, any number of
 * criteria may be given, none included (legacy required two). Column selection matches the package's {@code rec_tenure_results}
 * record.
 *
 * <p>The client name matches as BUILD_WHERE_CLAUSE did: {@code client_name || ', ' ||
 * legal_first_name || ' ' || legal_middle_name LIKE} the input, upper-cased as the screen's
 * forceFormats did, with only the user's own {@code %} wildcards ({@link RangeTenureSearchRules}).
 * A management unit type is checked as the form's SIL_EDIT_MGMT_UNIT validator did.
 *
 * <p>The SQL runs against the BC Gov shared Oracle ({@code THE}) via the
 * configured {@code DataSource}; there is no local database, so it is exercised
 * only in a deployed environment.
 */
@Service
public class RangeTenureSearchService {

  private final NamedParameterJdbcTemplate jdbc;

  private final CsvStreamingJdbc streamingJdbc;

  public RangeTenureSearchService(
      NamedParameterJdbcTemplate jdbc, CsvStreamingJdbc streamingJdbc) {
    this.jdbc = jdbc;
    this.streamingJdbc = streamingJdbc;
  }

  // The client name is built from the joined V_CLIENT_PUBLIC row rather than
  // by calling SIL_GET_CLIENT_NAME per row; see ClientNameSql. Concatenated, not
  // String.formatted, because the SQL below contains LIKE '%' patterns.
  private static final String SELECT_COLUMNS =
      """
      SELECT ou.org_unit_code AS org_unit_code,
             fcl.client_number AS client_number,
             fcl.client_locn_code AS client_locn_code,
      """
          + "       SUBSTR(" + ClientNameSql.displayName("fc") + ", 1, 60) AS client_name,\n"
          + """
             pfu.forest_file_id AS forest_file_id,
             pfu.file_type_code AS file_type_code,
             fcl.forest_file_client_type_code
               || DECODE(fcl.forest_file_client_type_code, NULL, NULL, ' - ')
               || fclt.description AS file_client_type_desc,
             pfu.mgmt_unit_type AS mgmt_unit_type,
             pfu.mgmt_unit_id AS mgmt_unit_id,
             pfu.file_status_st AS file_status_code,
             SUBSTR(pfu.file_status_st || ' - ' || sts.description, 1, 30) AS file_status_desc,
             sts.description AS file_status_description,
             tt.legal_effective_dt AS issue_date,
             NVL(tt.current_expiry_dt, tt.initial_expiry_dt) AS expiry_date
      """;

  /**
   * The FROM and WHERE for one set of criteria, written with only the filters entered.
   *
   * <p>Legacy's BUILD_WHERE_CLAUSE likewise added only the entered filters. One generic
   * {@code (:x IS NULL OR col = :x)} statement would leave Oracle a single plan for every
   * combination, unable to use the indexes a narrow search needs, which matters now that the
   * search runs with any number of criteria, none included.
   *
   * <p>The count joins only what filters or can repeat a row (terms, client rows, provision
   * years); the lookups the page shows (status, org unit, client type, client) are one row or
   * none per row, so leaving them out cannot change the count.
   *
   * @param p        the bind values from {@link #criteria}; a null value means "not entered"
   * @param forCount true for the count, which needs no display joins
   */
  static String fromWhere(MapSqlParameterSource p, boolean forCount) {
    boolean district = entered(p, "districtNo");
    boolean clientName = entered(p, "clientName");
    boolean provision = entered(p, "provisionCriteria") && "Y".equals(p.getValue("provisionCriteria"));

    StringBuilder from = new StringBuilder("  FROM the.prov_forest_use pfu\n");
    if (!forCount) {
      from.append("  LEFT OUTER JOIN the.tenure_file_status_code sts\n")
          .append("         ON pfu.file_status_st = sts.tenure_file_status_code\n");
    }
    if (!forCount || district) {
      from.append("  LEFT OUTER JOIN the.range_tenure rt\n")
          .append("         ON pfu.forest_file_id = rt.forest_file_id\n");
    }
    if (!forCount) {
      from.append("  LEFT OUTER JOIN the.org_unit ou\n")
          .append("         ON rt.admin_forest_district_no = ou.org_unit_no\n");
    }
    from.append("  LEFT OUTER JOIN the.tenure_term tt\n")
        .append("         ON pfu.forest_file_id = tt.forest_file_id\n")
        // Legacy's client type filter (blank meaning the main licensee 'A') drops every file
        // without a matching client row, so this join is inner.
        .append("  JOIN the.forest_file_client fcl\n")
        .append("         ON fcl.forest_file_id = pfu.forest_file_id\n")
        .append("        AND fcl.forest_file_client_type_code = :fileClientType\n");
    if (!forCount) {
      from.append("  LEFT OUTER JOIN the.file_client_type_code fclt\n")
          .append("         ON fclt.file_client_type_code = fcl.forest_file_client_type_code\n");
    }
    if (!forCount || clientName) {
      from.append(clientName ? "  JOIN" : "  LEFT OUTER JOIN")
          .append(" the.v_client_public fc\n")
          .append("         ON fc.client_number = fcl.client_number\n");
    }
    // Legacy joined RANGE_PROVISION only when one of its criteria was entered: joined
    // otherwise, a tenure would repeat once per provision year. Every provision filter
    // rejects a missing row, so the join is inner.
    if (provision) {
      from.append("  JOIN the.range_provision rp\n")
          .append("         ON rp.forest_file_id = pfu.forest_file_id\n");
    }

    List<String> where = new ArrayList<>();
    // A blank file type means the range types, E* and H*.
    where.add(!entered(p, "fileTypeCode")
        ? "(pfu.file_type_code LIKE 'E%' OR pfu.file_type_code LIKE 'H%')"
        : "pfu.file_type_code = :fileTypeCode");
    addIf(where, p, "regionNo", "pfu.forest_region = :regionNo");
    addIf(where, p, "districtNo", "rt.admin_forest_district_no = :districtNo");
    addIf(where, p, "forestFileId", "pfu.forest_file_id LIKE :forestFileId || '%'");
    addIf(where, p, "mgmtUnitType", "pfu.mgmt_unit_type = :mgmtUnitType");
    addIf(where, p, "mgmtUnitId", "pfu.mgmt_unit_id = :mgmtUnitId");
    addIf(where, p, "zone", "pfu.district_admin_zone = :zone");
    addIf(where, p, "fileStatus", "pfu.file_status_st = :fileStatus");
    addIf(where, p, "issueDateFrom",
        "tt.legal_effective_dt >= TO_DATE(:issueDateFrom, 'YYYY-MM-DD')");
    addIf(where, p, "issueDateTo",
        "tt.legal_effective_dt <= TO_DATE(:issueDateTo, 'YYYY-MM-DD')");
    addIf(where, p, "expiryDateFrom",
        "NVL(tt.current_expiry_dt, tt.initial_expiry_dt) >= TO_DATE(:expiryDateFrom, 'YYYY-MM-DD')");
    addIf(where, p, "expiryDateTo",
        "NVL(tt.current_expiry_dt, tt.initial_expiry_dt) <= TO_DATE(:expiryDateTo, 'YYYY-MM-DD')");
    addIf(where, p, "clientNumber", "fcl.client_number = :clientNumber");
    addIf(where, p, "clientLocnCode", "fcl.client_locn_code = :clientLocnCode");
    addIf(where, p, "clientName",
        "fc.client_name || ', ' || fc.legal_first_name || ' ' || fc.legal_middle_name"
            + " LIKE :clientName");
    addIf(where, p, "provisionYear", "rp.calendar_year = :provisionYear");
    addIf(where, p, "authorizedUseFrom", "rp.authorized_use >= :authorizedUseFrom");
    addIf(where, p, "authorizedUseTo", "rp.authorized_use <= :authorizedUseTo");
    addIf(where, p, "temporaryIncreaseFrom", "rp.temp_increase >= :temporaryIncreaseFrom");
    addIf(where, p, "temporaryIncreaseTo", "rp.temp_increase <= :temporaryIncreaseTo");
    addIf(where, p, "billableNonUseFrom", "rp.non_use_billable >= :billableNonUseFrom");
    addIf(where, p, "billableNonUseTo", "rp.non_use_billable <= :billableNonUseTo");
    addIf(where, p, "nonBillableNonUseFrom",
        "rp.non_use_nonbillable >= :nonBillableNonUseFrom");
    addIf(where, p, "nonBillableNonUseTo", "rp.non_use_nonbillable <= :nonBillableNonUseTo");
    addIf(where, p, "totalAnnualUseFrom", "rp.total_annual_use >= :totalAnnualUseFrom");
    addIf(where, p, "totalAnnualUseTo", "rp.total_annual_use <= :totalAnnualUseTo");

    return from + " WHERE " + String.join("\n   AND ", where) + "\n";
  }

  private static void addIf(
      List<String> where, MapSqlParameterSource p, String param, String condition) {
    if (entered(p, param)) {
      where.add(condition);
    }
  }

  private static boolean entered(MapSqlParameterSource p, String param) {
    return p.hasValue(param) && p.getValue(param) != null;
  }

  // The legacy sort is org unit then file. A file can carry several client rows
  // and tenure terms, so the rest of the key breaks those ties — without it
  // OFFSET/FETCH could repeat or skip rows between pages. Rows still tied after
  // this show identical values, so their relative order cannot be seen.
  private static final String ORDER_BY =
      "\n ORDER BY ou.org_unit_code, pfu.forest_file_id, fcl.client_number,"
          + " fcl.client_locn_code, fcl.forest_file_client_type_code,"
          + " tt.legal_effective_dt, NVL(tt.current_expiry_dt, tt.initial_expiry_dt)";

  /**
   * Results-table columns a user can sort on, keyed as the frontend names them, mapped to
   * the wrapped query's aliases.
   */
  private static final Map<String, String> SORT_COLUMNS = Map.of(
      "orgUnitCode", "org_unit_code",
      "clientName", "client_name",
      "fileClientTypeDesc", "file_client_type_desc",
      "fileTypeCode", "file_type_code",
      "forestFileId", "forest_file_id",
      "fileStatusDesc", "file_status_desc",
      "issueDate", "issue_date",
      "expiryDate", "expiry_date");

  /**
   * The rows, unpaged. With a column sort they are sorted outside the select, on its
   * aliases (the client name is also a column of the joined client view, which Oracle's
   * OFFSET rewrite can trip over: ORA-00918), with the legacy key trailing to break ties.
   * Without one, the legacy order.
   */
  private static String resultsQuery(String sort, String fromWhere) {
    String columnSort = ColumnSort.expression(sort, SORT_COLUMNS);
    if (columnSort == null) {
      return SELECT_COLUMNS + fromWhere + ORDER_BY;
    }
    return "SELECT * FROM (\n" + SELECT_COLUMNS + fromWhere + ")\n ORDER BY " + columnSort
        + ", org_unit_code, forest_file_id, client_number, client_locn_code,"
        + " file_client_type_desc, issue_date, expiry_date";
  }

  /**
   * Range tenure search — mirrors {@code FTA_001R_TENR_SRCH.mainline}
   * ({@code GET} action). Each filter is applied only when its bind value is
   * non-null.
   */
  public PagedResponse<RangeTenureSearchDto> search(
      String forestFileId,
      String fileTypeCode,
      String orgUnitNo,
      String zone,
      String clientName,
      String clientNumber,
      String clientLocnCode,
      String fileClientType,
      String fileStatus,
      String mgmtUnitType,
      String mgmtUnitId,
      String issueDateFrom,
      String issueDateTo,
      String expiryDateFrom,
      String expiryDateTo,
      String provisionYear,
      String authorizedUseFrom,
      String authorizedUseTo,
      String temporaryIncreaseFrom,
      String temporaryIncreaseTo,
      String billableNonUseFrom,
      String billableNonUseTo,
      String nonBillableNonUseFrom,
      String nonBillableNonUseTo,
      String totalAnnualUseFrom,
      String totalAnnualUseTo,
      int page,
      int size) {
    return search(
        forestFileId, fileTypeCode, orgUnitNo, zone, clientName, clientNumber, clientLocnCode,
        fileClientType, fileStatus, mgmtUnitType, mgmtUnitId, issueDateFrom, issueDateTo,
        expiryDateFrom, expiryDateTo, provisionYear, authorizedUseFrom, authorizedUseTo,
        temporaryIncreaseFrom, temporaryIncreaseTo, billableNonUseFrom, billableNonUseTo,
        nonBillableNonUseFrom, nonBillableNonUseTo, totalAnnualUseFrom, totalAnnualUseTo, page,
        size, null);
  }

  /**
   * {@link #search} in a results-table column sort.
   *
   * @param sort {@code <column>,asc|desc} ({@link ColumnSort}); null keeps the legacy order
   */
  public PagedResponse<RangeTenureSearchDto> search(
      String forestFileId,
      String fileTypeCode,
      String orgUnitNo,
      String zone,
      String clientName,
      String clientNumber,
      String clientLocnCode,
      String fileClientType,
      String fileStatus,
      String mgmtUnitType,
      String mgmtUnitId,
      String issueDateFrom,
      String issueDateTo,
      String expiryDateFrom,
      String expiryDateTo,
      String provisionYear,
      String authorizedUseFrom,
      String authorizedUseTo,
      String temporaryIncreaseFrom,
      String temporaryIncreaseTo,
      String billableNonUseFrom,
      String billableNonUseTo,
      String nonBillableNonUseFrom,
      String nonBillableNonUseTo,
      String totalAnnualUseFrom,
      String totalAnnualUseTo,
      int page,
      int size,
      String sort) {
    requireValidMgmtUnit(mgmtUnitType, mgmtUnitId);
    MapSqlParameterSource params = criteria(
        forestFileId, fileTypeCode, orgUnitNo, zone,
        clientName, clientNumber, clientLocnCode, fileClientType, fileStatus,
        mgmtUnitType, mgmtUnitId,
        issueDateFrom, issueDateTo, expiryDateFrom, expiryDateTo,
        provisionYear, authorizedUseFrom, authorizedUseTo,
        temporaryIncreaseFrom, temporaryIncreaseTo,
        billableNonUseFrom, billableNonUseTo,
        nonBillableNonUseFrom, nonBillableNonUseTo,
        totalAnnualUseFrom, totalAnnualUseTo);

    Long total = jdbc.queryForObject(
        "SELECT COUNT(*)\n" + fromWhere(params, true), params, Long.class);
    long totalElements = total == null ? 0L : total;

    MapSqlParameterSource pageParams = new MapSqlParameterSource()
        .addValues(params.getValues())
        .addValue("offset", (long) page * size)
        .addValue("size", size);

    List<RangeTenureSearchDto> rows = jdbc.query(
        resultsQuery(sort, fromWhere(params, false))
            + "\n OFFSET :offset ROWS FETCH NEXT :size ROWS ONLY",
        pageParams,
        (rs, rowNum) -> new RangeTenureSearchDto(
            rs.getString("org_unit_code"),
            rs.getString("client_number"),
            rs.getString("client_locn_code"),
            rs.getString("client_name"),
            rs.getString("forest_file_id"),
            rs.getString("file_type_code"),
            rs.getString("file_client_type_desc"),
            rs.getString("mgmt_unit_type"),
            rs.getString("mgmt_unit_id"),
            rs.getString("file_status_code"),
            rs.getString("file_status_desc"),
            rs.getString("file_status_description"),
            rs.getObject("issue_date", java.time.LocalDate.class),
            rs.getObject("expiry_date", java.time.LocalDate.class)));

    return PagedResponse.ofPage(rows, page, size, totalElements);
  }

  /**
   * The bind values for one set of search criteria, shared by the page query
   * and its count so the two cannot filter differently.
   */
  private MapSqlParameterSource criteria(
      String forestFileId,
      String fileTypeCode,
      String orgUnitNo,
      String zone,
      String clientName,
      String clientNumber,
      String clientLocnCode,
      String fileClientType,
      String fileStatus,
      String mgmtUnitType,
      String mgmtUnitId,
      String issueDateFrom,
      String issueDateTo,
      String expiryDateFrom,
      String expiryDateTo,
      String provisionYear,
      String authorizedUseFrom,
      String authorizedUseTo,
      String temporaryIncreaseFrom,
      String temporaryIncreaseTo,
      String billableNonUseFrom,
      String billableNonUseTo,
      String nonBillableNonUseFrom,
      String nonBillableNonUseTo,
      String totalAnnualUseFrom,
      String totalAnnualUseTo) {
    MapSqlParameterSource params = new MapSqlParameterSource()
        .addValue("forestFileId", SearchIds.upper(forestFileId))
        .addValue("fileTypeCode", blankToNull(fileTypeCode))
        .addValue("zone", blankToNull(zone))
        .addValue("clientName", RangeTenureSearchRules.clientName(clientName))
        .addValue("clientNumber", blankToNull(clientNumber))
        .addValue("clientLocnCode", blankToNull(clientLocnCode))
        // Blank means the main licensee, as BUILD_WHERE_CLAUSE defaulted it.
        .addValue("fileClientType",
            blankToNull(fileClientType) == null ? "A" : fileClientType)
        .addValue("fileStatus", blankToNull(fileStatus))
        .addValue("mgmtUnitType", blankToNull(mgmtUnitType))
        .addValue("mgmtUnitId", blankToNull(mgmtUnitId))
        .addValue("issueDateFrom", blankToNull(issueDateFrom))
        .addValue("issueDateTo", blankToNull(issueDateTo))
        .addValue("expiryDateFrom", blankToNull(expiryDateFrom))
        .addValue("expiryDateTo", blankToNull(expiryDateTo))
        .addValue("provisionYear", blankToNull(provisionYear))
        .addValue("authorizedUseFrom", blankToNull(authorizedUseFrom))
        .addValue("authorizedUseTo", blankToNull(authorizedUseTo))
        .addValue("temporaryIncreaseFrom", blankToNull(temporaryIncreaseFrom))
        .addValue("temporaryIncreaseTo", blankToNull(temporaryIncreaseTo))
        .addValue("billableNonUseFrom", blankToNull(billableNonUseFrom))
        .addValue("billableNonUseTo", blankToNull(billableNonUseTo))
        .addValue("nonBillableNonUseFrom", blankToNull(nonBillableNonUseFrom))
        .addValue("nonBillableNonUseTo", blankToNull(nonBillableNonUseTo))
        .addValue("totalAnnualUseFrom", blankToNull(totalAnnualUseFrom))
        .addValue("totalAnnualUseTo", blankToNull(totalAnnualUseTo));

    addOrgUnitFilter(params, orgUnitNo);

    // Legacy joins RANGE_PROVISION only when one of its criteria is entered (fromWhere).
    boolean provisionCriteria = java.util.stream.Stream.of(
            provisionYear, authorizedUseFrom, authorizedUseTo,
            temporaryIncreaseFrom, temporaryIncreaseTo,
            billableNonUseFrom, billableNonUseTo,
            nonBillableNonUseFrom, nonBillableNonUseTo,
            totalAnnualUseFrom, totalAnnualUseTo)
        .anyMatch(v -> blankToNull(v) != null);
    params.addValue("provisionCriteria", provisionCriteria ? "Y" : "N");

    return params;
  }

  /**
   * The form's {@code mgmtValidator} ({@code SIL_EDIT_MGMT_UNIT}): with a type, the type/id pair
   * (or, with no id, the type) must be a FOREST_MGMT_UNIT. Expired units count, as there.
   *
   * @throws ResponseStatusException 400 with legacy's message otherwise
   */
  private void requireValidMgmtUnit(String mgmtUnitType, String mgmtUnitId) {
    if (blankToNull(mgmtUnitType) == null) {
      return;
    }
    Long n = jdbc.queryForObject(
        """
        SELECT COUNT(*) FROM the.forest_mgmt_unit
         WHERE mgmt_unit_type_code = UPPER(TRIM(:type))
           AND (TRIM(:unitId) IS NULL OR mgmt_unit_id = UPPER(TRIM(:unitId)))
        """,
        new MapSqlParameterSource().addValue("type", mgmtUnitType).addValue("unitId", mgmtUnitId),
        Long.class);
    if (n == null || n == 0) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, RangeTenureSearchRules.MGMT_UNIT_INVALID);
    }
  }

  /**
   * The admin org unit filter, following {@code BUILD_WHERE_CLAUSE}: the caller
   * passes an org unit number, and its level decides what it filters.
   * <ul>
   *   <li>a region matches files whose {@code pfu.forest_region} is that region;</li>
   *   <li>a district matches files whose {@code rt.admin_forest_district_no} is
   *       that district;</li>
   *   <li>anything else — another level, an unknown number — adds no filter at
   *       all, because the legacy level lookup returns null and neither branch
   *       applies.</li>
   * </ul>
   */
  private void addOrgUnitFilter(MapSqlParameterSource params, String orgUnitNo) {
    Long regionNo = null;
    Long districtNo = null;
    Long unitNo = parseLong(blankToNull(orgUnitNo));
    if (unitNo != null) {
      List<String> levels = jdbc.queryForList(
          "SELECT org_level_code FROM the.org_unit WHERE org_unit_no = :orgUnitNo",
          new MapSqlParameterSource("orgUnitNo", unitNo),
          String.class);
      String level = levels.isEmpty() ? null : levels.get(0);
      if ("R".equals(level)) {
        regionNo = unitNo;
      } else if ("D".equals(level)) {
        districtNo = unitNo;
      }
    }
    params.addValue("regionNo", regionNo, Types.NUMERIC);
    params.addValue("districtNo", districtNo, Types.NUMERIC);
  }

  private static Long parseLong(String s) {
    if (s == null) {
      return null;
    }
    try {
      return Long.valueOf(s.trim());
    } catch (NumberFormatException e) {
      return null;
    }
  }

  private static String blankToNull(String s) {
    return (s == null || s.isBlank()) ? null : s;
  }
}
