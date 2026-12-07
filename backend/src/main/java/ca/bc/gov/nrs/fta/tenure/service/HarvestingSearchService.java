package ca.bc.gov.nrs.fta.tenure.service;

import ca.bc.gov.nrs.fta.shared.csv.CsvStreamingJdbc;
import ca.bc.gov.nrs.fta.shared.csv.CsvWriter;
import ca.bc.gov.nrs.fta.shared.dto.PagedResponse;
import ca.bc.gov.nrs.fta.shared.sql.ClientNameSql;
import ca.bc.gov.nrs.fta.shared.sql.ColumnSort;
import ca.bc.gov.nrs.fta.tenure.dto.HarvestingSearchCriteria;
import ca.bc.gov.nrs.fta.tenure.dto.HarvestingSearchDto;
import ca.bc.gov.nrs.fta.shared.sql.SearchIds;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * FTA005 Harvesting Authority search.
 *
 * <p>Ports the standalone Oracle procedure {@code THE.FTA_005_HVA_SEARCH}. An
 * earlier version of this class was written against
 * {@code THE.FTA_HVA_SEARCH.PKS} and warned that its joins "may need
 * confirmation" — rightly so: that package declares only the REF CURSOR record
 * and contains no logic at all, so those joins were guesses and two of them
 * were wrong. This version follows the procedure line by line.
 *
 * <p>Three legacy behaviours are reproduced deliberately, because "fixing" them
 * would change which rows come back:
 *
 * <ul>
 *   <li>{@code hxref.primary_mark_ind = 'Y'} is an unguarded predicate on a
 *       table that is outer-joined. In Oracle that silently collapses the outer
 *       join to an inner join, so harvesting authorities with no
 *       {@code HARVESTING_HAULING_XREF} row never appear. Written as a plain
 *       {@code JOIN} here so the effect is explicit rather than accidental.
 *   <li>The same applies to the invoice-number predicate, which reaches
 *       {@code PIPELINE_SEGMENT} and {@code SEISMIC_LINE} — both outer-joined
 *       through {@code OIL_AND_GAS_AUTHORITY}.
 *   <li>{@code LIKE DECODE(p_search_only_og,'Y','A11','%')} excludes rows whose
 *       {@code file_type_code} is NULL even when the checkbox is off, because
 *       {@code NULL LIKE '%'} is not true.
 * </ul>
 *
 * <p>The SQL runs against the BC Gov shared Oracle ({@code THE}); there is no
 * local database, so it is exercised only in a deployed environment.
 */
@Service
public class HarvestingSearchService {

  private final NamedParameterJdbcTemplate jdbc;

  private final CsvStreamingJdbc streamingJdbc;

  public HarvestingSearchService(
      NamedParameterJdbcTemplate jdbc, CsvStreamingJdbc streamingJdbc) {
    this.jdbc = jdbc;
    this.streamingJdbc = streamingJdbc;
  }

  /**
   * The client sub-select, verbatim from the procedure.
   *
   * <p>A UNION of the cutting permit's own clients and the file's licensee. The
   * first branch is gated on a client number or type actually being supplied;
   * the second only contributes when no client type was given. The legacy
   * comment explains the intent: return the harvesting authority client if one
   * exists, otherwise fall back to the file's {@code A} client.
   */
  private static final String CLIENT_SUBQUERY =
      """
      (SELECT *
         FROM (SELECT ha2.forest_file_id,
                      ha2.cutting_permit_id,
                      hac.client_number,
                      hac.harvest_auth_client_type_code AS client_type_code
                 FROM the.harvesting_authority ha2,
                      the.harvesting_authority_client hac
                WHERE ha2.hva_skey = hac.hva_skey
                  AND (ha2.forest_file_id LIKE :forestFileId || '%' OR :forestFileId IS NULL)
                  AND (hac.client_locn_code = :clientLocationCode
                       OR :clientLocationCode IS NULL)
                  AND hac.harvest_auth_client_type_code = NVL(:clientTypeCode, 'L')
                  AND (:clientNumber IS NOT NULL OR :clientTypeCode IS NOT NULL)
                UNION
               SELECT pfu2.forest_file_id,
                      NULL,
                      ffc2.client_number,
                      ffc2.forest_file_client_type_code AS client_type_code
                 FROM the.prov_forest_use pfu2,
                      the.forest_file_client ffc2
                WHERE pfu2.forest_file_id = ffc2.forest_file_id
                  AND (pfu2.forest_file_id LIKE :forestFileId || '%' OR :forestFileId IS NULL)
                  AND (ffc2.client_locn_code = :clientLocationCode
                       OR :clientLocationCode IS NULL)
                  AND ffc2.forest_file_client_type_code = 'A'
                  AND :clientTypeCode IS NULL)) hac_ffc_client
      """;

  /**
   * The client column: {@code "name (ACRONYM)"}, name cut to 55 characters.
   *
   * <p>Legacy builds this from {@code SIL_GET_CLIENT_NAME} and
   * {@code SIL_GET_CLIENT_ACRONYM}, called per row. Both only read
   * {@code FOREST_CLIENT}, which is already joined here as {@code vcp}, so they
   * are expressed against that row instead.
   */
  private static final String CLIENT_LABEL =
      "SUBSTR(" + ClientNameSql.displayName("vcp") + ", 1, 55)"
          + " || ' (' || "
          + ClientNameSql.acronymOrNumber("vcp", "hac_ffc_client.client_number")
          + " || ')'";

  /** The selected columns, matching the legacy cursor record's order. */
  private static final String SELECT_LIST =
      """
      SELECT hva.hva_skey AS hva_skey,
             org.org_unit_code AS org_unit_code,
      """
          + "       " + CLIENT_LABEL + " AS client_name,\n"
          + """
             hac_ffc_client.client_number AS client_number,
             pfu.file_type_code AS file_type_code,
             pfu.forest_file_id AS forest_file_id,
             hva.cutting_permit_id AS cutting_permit_id,
             hxref.timber_mark AS timber_mark,
             og.ogc_number AS ogc_number,
             og.nts_mapblock AS nts_mapblock,
             og.nts_mapunit AS nts_mapunit,
             og.nts_quarter AS nts_mapquarter,
             og.mapsheet_grid AS nts_mapsheet_grid,
             og.mapsheet_letter AS nts_mapsheet_letter,
             og.mapsheet_square AS nts_mapsheet_square,
             og.program_number AS program_number,
             og.geographic_identifier AS geographic_identifier
      """;

  /**
   * The {@code GROUP BY}.
   *
   * <p>Groups on the {@code FOREST_CLIENT} columns the client label is built
   * from, not on the label expression itself: the sort uses the name without the
   * acronym, and Oracle only accepts an expression built from grouped columns or
   * matching a grouped expression whole — a sub-expression of the label raises
   * ORA-00979. Those columns are fixed per {@code client_number}, which is
   * already grouped, so the groups are unchanged.
   */
  private static final String GROUP_BY =
      """
       GROUP BY hva.hva_skey,
                org.org_unit_code,
                vcp.client_name,
                vcp.legal_first_name,
                vcp.legal_middle_name,
                vcp.client_acronym,
                hac_ffc_client.client_number,
                pfu.file_type_code,
                pfu.forest_file_id,
                hva.cutting_permit_id,
                hxref.timber_mark,
                og.ogc_number,
                og.nts_mapblock,
                og.nts_mapunit,
                og.nts_quarter,
                og.mapsheet_grid,
                og.mapsheet_letter,
                og.mapsheet_square,
                og.program_number,
                og.geographic_identifier
      """;

  private static final String FROM_AND_WHERE =
      """
        FROM the.prov_forest_use pfu,
             the.harvesting_authority hva,
             the.org_unit org,
             the.oil_and_gas_authority og,
             the.harvesting_hauling_xref hxref,
             the.pipeline_segment ps,
             the.seismic_line sl,
             the.forest_client vcp,
      """
          // Concatenated rather than interpolated with String.formatted: this SQL
          // is full of LIKE patterns ending in '%', and formatted() reads every
          // '%' as a format specifier — "|| '%'" parses as the conversion "'"
          // and throws UnknownFormatConversionException from the static
          // initializer, so the class never loads.
          + CLIENT_SUBQUERY
          + """
       WHERE pfu.forest_file_id = hva.forest_file_id
         AND hva.forest_district = org.org_unit_no
         AND hva.hva_skey = og.hva_skey (+)
         AND hva.hva_skey = hxref.hva_skey (+)
         AND hva.forest_file_id = hac_ffc_client.forest_file_id
         AND (hva.cutting_permit_id = hac_ffc_client.cutting_permit_id
              OR hac_ffc_client.cutting_permit_id IS NULL)
         AND og.hva_skey = ps.hva_skey (+)
         AND og.hva_skey = sl.hva_skey (+)
         AND hac_ffc_client.client_number = vcp.client_number
         AND hxref.primary_mark_ind = 'Y'
         AND (pfu.file_type_code = :fileTypeCode OR :fileTypeCode IS NULL)
         AND (pfu.file_type_code LIKE DECODE(:searchOnlyOg, 'Y', 'A11', '%'))
         AND (hva.forest_district = :forestDistrict OR :forestDistrict IS NULL)
         AND (hva.mgmt_unit_type_code = :mgmtUnitType
              OR pfu.mgmt_unit_type = :mgmtUnitType
              OR :mgmtUnitType IS NULL)
         AND (hva.mgmt_unit_id = :mgmtUnitId
              OR pfu.mgmt_unit_id = :mgmtUnitId
              OR :mgmtUnitId IS NULL)
         AND (hva.forest_file_id LIKE :forestFileId || '%' OR :forestFileId IS NULL)
         AND (hva.cutting_permit_id = :cuttingPermitId OR :cuttingPermitId IS NULL)
         AND (hva.harvesting_authority_id = :hvaId OR :hvaId IS NULL)
         AND (hva.harvest_auth_status_code = :harvestAuthStatusCode
              OR :harvestAuthStatusCode IS NULL)
         AND (hva.issue_date >= TO_DATE(:issueDateFrom, 'YYYY-MM-DD')
              OR :issueDateFrom IS NULL)
         AND (hva.issue_date <= TO_DATE(:issueDateTo, 'YYYY-MM-DD')
              OR :issueDateTo IS NULL)
         AND (hva.expiry_date >= TO_DATE(:expiryDateFrom, 'YYYY-MM-DD')
              OR :expiryDateFrom IS NULL)
         AND (hva.expiry_date <= TO_DATE(:expiryDateTo, 'YYYY-MM-DD')
              OR :expiryDateTo IS NULL)
         AND (hva.salvage_type_code = :salvageTypeCode OR :salvageTypeCode IS NULL)
         AND (hva.district_admn_zone = :zone OR :zone IS NULL)
         AND (hva.licence_to_cut_code = :purposeCode OR :purposeCode IS NULL)
         AND (hac_ffc_client.client_number = :clientNumber OR :clientNumber IS NULL)
         AND (hxref.timber_mark LIKE :timberMark || '%' OR :timberMark IS NULL)
         AND (og.ogc_number = TO_NUMBER(:ogcNumber) OR :ogcNumber IS NULL)
         AND (og.geographic_identifier = :geographicIdentifier
              OR :geographicIdentifier IS NULL)
         AND (og.nts_mapblock = :ntsMapBlock OR :ntsMapBlock IS NULL)
         AND (og.nts_mapunit = :ntsMapUnit OR :ntsMapUnit IS NULL)
         AND (og.nts_quarter = :ntsQuarter OR :ntsQuarter IS NULL)
         AND (og.mapsheet_grid = :ntsMapsheetGrid OR :ntsMapsheetGrid IS NULL)
         AND (og.mapsheet_letter = :ntsMapsheetLetter OR :ntsMapsheetLetter IS NULL)
         AND (og.mapsheet_square = :ntsMapsheetSquare OR :ntsMapsheetSquare IS NULL)
         AND (og.orig_invoice_number = :invoiceNumber
              OR ps.invoice_number = :invoiceNumber
              OR sl.invoice_number = :invoiceNumber
              OR :invoiceNumber IS NULL)
         AND (vcp.client_name LIKE '%' || UPPER(:clientName) || '%' OR :clientName IS NULL)
      """;

  static final String CLIENT_NUMBER_FILTER =
      "AND (hac_ffc_client.client_number = :clientNumber OR :clientNumber IS NULL)";

  /**
   * {@link #FROM_AND_WHERE} with the client number filter made unconditional when one is given.
   * Left as {@code (… = :clientNumber OR :clientNumber IS NULL)}, Oracle plans for a missing
   * client — about 2.8 s on TEST for one client; applied outright, 1.1 s. Package-visible for
   * tests.
   */
  static String fromAndWhere(MapSqlParameterSource params) {
    if (params.hasValue("clientNumber") && params.getValue("clientNumber") != null) {
      return FROM_AND_WHERE.replace(
          CLIENT_NUMBER_FILTER, "AND hac_ffc_client.client_number = :clientNumber");
    }
    return FROM_AND_WHERE;
  }

  /**
   * The legacy sort. {@code '3'} is the {@code DECODE} default rather than an
   * explicit branch, so any unrecognised value also sorts by file type.
   *
   * <p>A second, stable key is appended. The legacy single-key sort is not
   * deterministic, which does not matter for a cursor read straight through but
   * does matter here, where {@code OFFSET}/{@code FETCH} can otherwise repeat or
   * skip rows between pages.
   */
  private static final String ORDER_BY =
      """
       ORDER BY DECODE(:sortBy, '1', org.org_unit_code,
      """
          + "                                '2', SUBSTR(" + ClientNameSql.displayName("vcp") + ", 1, 55),\n"
          + """
                                pfu.file_type_code),
                pfu.forest_file_id,
                hva.cutting_permit_id,
                hva.hva_skey
      """;

  /**
   * Results-table columns a user can sort on, keyed as the frontend names them,
   * mapped to the grouped query's column aliases. NTS and NTS mapsheet are each one
   * cell on screen joined from three columns, so they sort on the same join.
   */
  private static final Map<String, String> SORT_COLUMNS = Map.ofEntries(
      Map.entry("orgUnitCode", "org_unit_code"),
      Map.entry("clientName", "client_name"),
      Map.entry("clientNumber", "client_number"),
      Map.entry("fileTypeCode", "file_type_code"),
      Map.entry("forestFileId", "forest_file_id"),
      Map.entry("cuttingPermitId", "cutting_permit_id"),
      Map.entry("timberMark", "timber_mark"),
      Map.entry("ogcNumber", "ogc_number"),
      Map.entry("nts",
          "TRIM(nts_mapquarter || ' ' || nts_mapunit || ' ' || nts_mapblock)"),
      Map.entry("ntsMapsheet",
          "TRIM(nts_mapsheet_grid || ' ' || nts_mapsheet_letter || ' ' || nts_mapsheet_square)"),
      Map.entry("programNumber", "program_number"),
      Map.entry("geographicIdentifier", "geographic_identifier"));

  /**
   * The rows in display order, unpaged — what the page query and the export share.
   *
   * <p>With a column sort the grouped query is wrapped and sorted on its aliases:
   * an {@code ORDER BY} on a grouped query may only name grouped expressions, and
   * the client label is not one. The file, permit and HVA key trail the column, as
   * they trail the legacy sort, so a row cannot land on two pages.
   */
  private static String resultsQuery(String sort, MapSqlParameterSource params) {
    String columnSort = ColumnSort.expression(sort, SORT_COLUMNS);
    if (columnSort == null) {
      return SELECT_LIST + fromAndWhere(params) + GROUP_BY + ORDER_BY;
    }
    return "SELECT * FROM (\n" + SELECT_LIST + fromAndWhere(params) + GROUP_BY + ")"
        + "\n ORDER BY " + columnSort + ", forest_file_id, cutting_permit_id, hva_skey\n";
  }

  /**
   * Validates the file id / cutting permit / HVA id combination.
   *
   * <p>The procedure checks this before opening its cursor whenever a file id is
   * supplied, and returns an error message instead of results when the
   * combination is invalid. The check is {@code THE.FTA_EDIT_CP_HVA}, ported
   * rather than called: a cutting permit, if given, must exist on the file;
   * failing that an HVA id, if given, must; with neither there is nothing to
   * check. Matching is case-insensitive, and a blank permit id compares as
   * {@code ' '}, which is how file-level authorities are keyed.
   *
   * @return the error message, or null when the combination is acceptable
   */
  public String validateFileKeys(String forestFileId, String cuttingPermitId, String hvaId) {
    String file = blankToNull(forestFileId);
    if (file == null) {
      return null;
    }
    String permit = blankToNull(cuttingPermitId);
    String hva = blankToNull(hvaId);

    String sql;
    String field;
    MapSqlParameterSource params = new MapSqlParameterSource("forestFileId", file);
    if (permit != null) {
      field = "cuttingPermitId";
      params.addValue("key", permit);
      sql = """
          SELECT COUNT(*) FROM the.harvesting_authority
           WHERE forest_file_id = UPPER(:forestFileId)
             AND UPPER(cutting_permit_id) = NVL(TRIM(UPPER(:key)), ' ')
          """;
    } else if (hva != null) {
      field = "hvaId";
      params.addValue("key", hva);
      sql = """
          SELECT COUNT(*) FROM the.harvesting_authority
           WHERE forest_file_id = UPPER(:forestFileId)
             AND UPPER(harvesting_authority_id) = TRIM(UPPER(:key))
          """;
    } else {
      return null;
    }
    Integer count = jdbc.queryForObject(sql, params, Integer.class);
    return count != null && count > 0
        ? null
        : "sil.error.usr.invalid.value:harvestingAuthoritySearch." + field + ".combination";
  }

  /**
   * Whether a timber mark exists.
   *
   * <p>Legacy's key search only short-circuits on a mark that validates against
   * the database ({@code HarvestingAuthoritySearchBOImpl.isValidTimberMark});
   * an invalid mark falls through to an ordinary search rather than erroring.
   * The test is {@code THE.FTA_EDIT_TIMBER_MARK}, ported: the mark has a
   * {@code HAULING_AUTHORITY} row.
   */
  public boolean isTimberMarkValid(String timberMark) {
    if (blankToNull(timberMark) == null) {
      return false;
    }
    Integer found = jdbc.queryForObject(
        """
        SELECT COUNT(*) FROM dual
         WHERE EXISTS (SELECT 1 FROM the.hauling_authority WHERE timber_mark = :timberMark)
        """,
        new MapSqlParameterSource("timberMark", SearchIds.upper(timberMark)),
        Integer.class);
    return found != null && found > 0;
  }

  /** Runs the search, returning one page of results. */
  public PagedResponse<HarvestingSearchDto> search(
      HarvestingSearchCriteria criteria, int page, int size) {
    return search(criteria, page, size, null);
  }

  /**
   * {@link #search(HarvestingSearchCriteria, int, int)} in a results-table column sort.
   *
   * @param sort {@code <column>,asc|desc} ({@link ColumnSort}); null keeps the
   *             criteria's {@code sortBy} order
   */
  public PagedResponse<HarvestingSearchDto> search(
      HarvestingSearchCriteria criteria, int page, int size, String sort) {
    MapSqlParameterSource params = bind(criteria);

    Long total = jdbc.queryForObject(
        "SELECT COUNT(*) FROM (" + SELECT_LIST + fromAndWhere(params) + GROUP_BY + ")",
        params,
        Long.class);
    long totalElements = total == null ? 0L : total;

    if (totalElements == 0) {
      return PagedResponse.ofPage(List.of(), page, size, 0);
    }

    String sql = resultsQuery(sort, params)
        + " OFFSET :offset ROWS FETCH NEXT :limit ROWS ONLY";
    params.addValue("offset", (long) page * size).addValue("limit", size);

    List<HarvestingSearchDto> rows = jdbc.query(sql, params, (rs, rowNum) ->
        new HarvestingSearchDto(
            rs.getObject("hva_skey", Long.class),
            rs.getString("org_unit_code"),
            rs.getString("client_name"),
            rs.getString("client_number"),
            rs.getString("file_type_code"),
            rs.getString("forest_file_id"),
            rs.getString("cutting_permit_id"),
            rs.getString("timber_mark"),
            rs.getString("ogc_number"),
            rs.getString("nts_mapblock"),
            rs.getString("nts_mapunit"),
            rs.getString("nts_mapquarter"),
            rs.getString("nts_mapsheet_grid"),
            rs.getString("nts_mapsheet_letter"),
            rs.getString("nts_mapsheet_square"),
            rs.getString("program_number"),
            rs.getString("geographic_identifier")));

    return PagedResponse.ofPage(rows, page, size, totalElements);
  }

  /**
   * Streams every matching harvesting authority to a CSV — the same criteria,
   * grouping and order as {@link #search}, with no paging.
   *
   * <p>The page query is reused whole (select list, {@code GROUP_BY} and
   * {@code ORDER_BY}) minus {@code OFFSET}/{@code FETCH}, not the count's
   * shape: the count only needs the row identities, whereas the values the
   * table shows come out of this select list and the grouping that collapses it.
   * Running anything else here would risk a file that disagrees with the screen.
   *
   * <p>Columns track the Harvesting Authority Search page's {@code BASE_HEADERS}
   * (plus {@code OG_HEADERS} when the oil and gas columns are on screen); keep
   * the two in step.
   *
   * @param showOilAndGas whether the five oil and gas columns are showing. The
   *     caller decides this the way the page does — the "only oil and gas" box
   *     ticked, or the file type being A11 — so the file carries the same
   *     columns the user is looking at.
   */
  public void exportCsv(
      HarvestingSearchCriteria criteria, boolean showOilAndGas, CsvWriter csv) {
    exportCsv(criteria, showOilAndGas, null, csv);
  }

  /**
   * {@link #exportCsv(HarvestingSearchCriteria, boolean, CsvWriter)} in the table's
   * column sort.
   */
  public void exportCsv(
      HarvestingSearchCriteria criteria, boolean showOilAndGas, String sort, CsvWriter csv) {

    List<Object> header = new ArrayList<>(List.of(
        "District",
        "Client name",
        "Client number",
        "File type",
        "File ID",
        "Cutting permit",
        "Timber mark"));
    if (showOilAndGas) {
      header.addAll(List.of(
          "OGC number",
          "NTS",
          "NTS mapsheet",
          "Program number",
          "Geographic identifier"));
    }
    csv.writeRow(header.toArray());

    MapSqlParameterSource params = bind(criteria);
    streamingJdbc.jdbc().query(
        resultsQuery(sort, params),
        params,
        // Cast required: a void lambda body matches both the RowCallbackHandler
        // and ResultSetExtractor overloads, so the compiler cannot choose.
        (RowCallbackHandler) rs -> {
          // A mutable list rather than List.of: every one of these columns is
          // nullable, and the oil and gas ones are only appended sometimes.
          List<Object> row = new ArrayList<>();
          row.add(rs.getString("org_unit_code"));
          row.add(rs.getString("client_name"));
          row.add(rs.getString("client_number"));
          row.add(rs.getString("file_type_code"));
          row.add(rs.getString("forest_file_id"));
          row.add(rs.getString("cutting_permit_id"));
          row.add(rs.getString("timber_mark"));
          if (showOilAndGas) {
            row.add(rs.getString("ogc_number"));
            row.add(joinParts(
                rs.getString("nts_mapquarter"),
                rs.getString("nts_mapunit"),
                rs.getString("nts_mapblock")));
            row.add(joinParts(
                rs.getString("nts_mapsheet_grid"),
                rs.getString("nts_mapsheet_letter"),
                rs.getString("nts_mapsheet_square")));
            row.add(rs.getString("program_number"));
            row.add(rs.getString("geographic_identifier"));
          }
          csv.writeRow(row.toArray());
        });
  }

  /**
   * The NTS parts as one value — space separated, blanks dropped.
   *
   * <p>The grid renders NTS and NTS Mapsheet as a single cell each, joined from
   * three source columns. This mirrors the page's {@code joinParts} so a CSV
   * cell reads the same as the one on screen rather than splitting into columns
   * the table does not have.
   */
  private static String joinParts(String... parts) {
    return Arrays.stream(parts)
        .filter(p -> p != null && !p.isBlank())
        .map(String::trim)
        .collect(Collectors.joining(" "));
  }

  private static MapSqlParameterSource bind(HarvestingSearchCriteria c) {
    return new MapSqlParameterSource()
        .addValue("forestDistrict", blankToNull(c.forestDistrict()))
        .addValue("mgmtUnitType", blankToNull(c.mgmtUnitType()))
        .addValue("mgmtUnitId", blankToNull(c.mgmtUnitId()))
        .addValue("forestFileId", SearchIds.upper(c.forestFileId()))
        .addValue("cuttingPermitId", SearchIds.upper(c.cuttingPermitId()))
        .addValue("timberMark", SearchIds.upper(c.timberMark()))
        .addValue("hvaId", SearchIds.upper(c.hvaId()))
        .addValue("fileTypeCode", blankToNull(c.fileTypeCode()))
        .addValue("harvestAuthStatusCode", blankToNull(c.harvestAuthStatusCode()))
        .addValue("clientNumber", blankToNull(c.clientNumber()))
        .addValue("clientLocationCode", blankToNull(c.clientLocationCode()))
        .addValue("clientName", blankToNull(c.clientName()))
        .addValue("clientTypeCode", blankToNull(c.clientTypeCode()))
        .addValue("issueDateFrom", blankToNull(c.issueDateFrom()))
        .addValue("issueDateTo", blankToNull(c.issueDateTo()))
        .addValue("expiryDateFrom", blankToNull(c.expiryDateFrom()))
        .addValue("expiryDateTo", blankToNull(c.expiryDateTo()))
        .addValue("salvageTypeCode", blankToNull(c.salvageTypeCode()))
        .addValue("zone", blankToNull(c.zone()))
        .addValue("invoiceNumber", blankToNull(c.invoiceNumber()))
        .addValue("searchOnlyOg", blankToNull(c.searchOnlyOg()))
        .addValue("ogcNumber", blankToNull(c.ogcNumber()))
        .addValue("geographicIdentifier", blankToNull(c.geographicIdentifier()))
        .addValue("purposeCode", blankToNull(c.purposeCode()))
        .addValue("ntsQuarter", blankToNull(c.ntsQuarter()))
        .addValue("ntsMapUnit", blankToNull(c.ntsMapUnit()))
        .addValue("ntsMapBlock", blankToNull(c.ntsMapBlock()))
        .addValue("ntsMapsheetGrid", blankToNull(c.ntsMapsheetGrid()))
        .addValue("ntsMapsheetLetter", blankToNull(c.ntsMapsheetLetter()))
        .addValue("ntsMapsheetSquare", blankToNull(c.ntsMapsheetSquare()))
        .addValue("sortBy", c.sortBy() == null ? "1" : c.sortBy());
  }

  private static String blankToNull(String s) {
    return (s == null || s.isBlank()) ? null : s;
  }
}
