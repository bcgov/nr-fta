package ca.bc.gov.nrs.fta.shared.service;

import ca.bc.gov.nrs.fta.configuration.CodeListCacheConfiguration;
import ca.bc.gov.nrs.fta.shared.dto.CodeOptionDto;
import ca.bc.gov.nrs.fta.shared.dto.ManagementUnitDto;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * The code lists behind the search-screen dropdowns.
 *
 * <p>Every {@code THE} code table is laid out the same way — a code column, a
 * {@code DESCRIPTION}, and an {@code EFFECTIVE_DATE}/{@code EXPIRY_DATE} pair —
 * so the queries are generated from that one shape. Expired codes are filtered
 * out: they still exist on historical records but must not be offered as new
 * criteria.
 *
 * <p>Every label reads "{@code CODE - description}". The code is what appears on
 * the other screens, in correspondence and in the exported CSVs, so it belongs
 * in front of the description wherever a user picks from a list; the value
 * submitted back is still the bare code.
 *
 * <p>Every list is cached in memory and the cache is cleared on a schedule; see
 * {@link CodeListCacheConfiguration}. Search screens open with several of these at once, and
 * the tables behind them rarely change.
 *
 * <p>Org units are the exception. The legacy screen submits the numeric
 * {@code ORG_UNIT_NO} (the package's {@code p_admin_org_unit_no}, which it
 * feeds to {@code SIL_GET_ORG_LEVEL}) while displaying
 * "{@code code - name}", so the value and the label come from different
 * columns.
 */
@Service
public class CodeListService {

  private final NamedParameterJdbcTemplate jdbc;

  public CodeListService(NamedParameterJdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  private static final RowMapper<CodeOptionDto> MAPPER =
      (rs, rowNum) -> new CodeOptionDto(rs.getString("code"), rs.getString("description"));

  /**
   * The uniform code-table query, for the tables that follow the standard shape.
   *
   * <p>The label carries the code in front of the description — "A01 - Forest
   * Licence". The codes are what appear on other screens, in correspondence and
   * in the exported CSVs, so a user picking from a list needs to see them. The
   * value submitted is still the bare code.
   *
   * <p>Ordering is on the code, which is also the order the labels read in, so
   * the prefixes run A01, A02, B01 down the list. The two lists that do not use
   * this helper — org units and range zones — compose the same shape in their
   * own SQL; range unit statuses show their description alone.
   */
  private static String codeSql(String column, String table) {
    return """
        SELECT %s AS code,
               %s || ' - ' || description AS description
          FROM %s
         WHERE SYSDATE BETWEEN effective_date AND expiry_date
         ORDER BY %s
        """.formatted(column, column, table, column);
  }


  // Three-character codes only, as legacy's org unit lists filter them
  // (FTA_CODE_LISTS: LENGTH(ORG_UNIT_CODE) = 3).
  private static final String ORG_UNITS_SQL =
      """
      SELECT TO_CHAR(org_unit_no)                   AS code,
             org_unit_code || ' - ' || org_unit_name AS description
        FROM the.org_unit
       WHERE SYSDATE BETWEEN effective_date AND expiry_date
         AND LENGTH(org_unit_code) = 3
       ORDER BY org_unit_code
      """;

  /** Every org unit, expired and HQ/regional ones too: to name the one a record stores. */
  private static final String ALL_ORG_UNITS_SQL =
      """
      SELECT TO_CHAR(org_unit_no)                   AS code,
             org_unit_code || ' - ' || org_unit_name AS description
        FROM the.org_unit
       ORDER BY org_unit_code,
                CASE WHEN SYSDATE BETWEEN effective_date AND expiry_date THEN 0 ELSE 1 END,
                expiry_date DESC
      """;

  /**
   * Management units, ported from the legacy {@code SIL_004_MGMT_SRCH} picker
   * screen (SIL004): every unit with its type, spelled-out type and name.
   *
   * <p>Legacy offered this as a popup search reached from the tenure screens;
   * here it backs a single autocomplete, so the whole list is fetched once and
   * filtered in the browser rather than queried per keystroke.
   *
   * <p>For the search screens, unlike legacy, expired units are left out — the same rule
   * every other list here follows. The private mark forms take the whole table, as legacy's
   * popup and its {@code SIL_EDIT_MGMT_UNIT} check did there ({@code all}).
   */
  private static final String MANAGEMENT_UNITS_SQL =
      """
      SELECT fmu.mgmt_unit_type_code                                  AS mgmt_unit_type_code,
             fmu.mgmt_unit_id                                         AS mgmt_unit_id,
             fmu.mgmt_unit_type_code || ' - ' || mutc.description     AS type_description,
             fmu.description                                         AS description
        FROM the.forest_mgmt_unit fmu
        JOIN the.mgmt_unit_type_code mutc
              ON mutc.mgmt_unit_type_code = fmu.mgmt_unit_type_code
       WHERE (:all = 'Y' OR SYSDATE BETWEEN fmu.effective_date AND fmu.expiry_date)
       ORDER BY fmu.mgmt_unit_type_code, fmu.mgmt_unit_id
      """;

  private static final RowMapper<ManagementUnitDto> MANAGEMENT_UNIT_MAPPER =
      (rs, rowNum) -> new ManagementUnitDto(
          rs.getString("mgmt_unit_type_code"),
          rs.getString("mgmt_unit_id"),
          rs.getString("type_description"),
          rs.getString("description"));

  /**
   * Management units for the autocompletes (legacy SIL004): current ones only, or with
   * {@code all} every unit, expired included.
   */
  @Cacheable(cacheNames = CodeListCacheConfiguration.CODE_LISTS,
      key = "#root.methodName + #all")
  public List<ManagementUnitDto> managementUnits(boolean all) {
    return jdbc.query(MANAGEMENT_UNITS_SQL,
        new MapSqlParameterSource("all", all ? "Y" : "N"),
        MANAGEMENT_UNIT_MAPPER);
  }

  /** Administrative org units, keyed by the numeric id the search package expects. */
  @Cacheable(cacheNames = CodeListCacheConfiguration.CODE_LISTS, key = "#root.methodName")
  public List<CodeOptionDto> orgUnits() {
    return jdbc.query(ORG_UNITS_SQL, MAPPER);
  }

  /**
   * Every org unit, expired included, as "CODE - name": what a record's stored admin org is
   * shown as, however old the record.
   */
  @Cacheable(cacheNames = CodeListCacheConfiguration.CODE_LISTS, key = "#root.methodName")
  public List<CodeOptionDto> allOrgUnits() {
    return jdbc.query(ALL_ORG_UNITS_SQL, MAPPER);
  }

  /**
   * Range file types (RANGE_FILE_TYPE_CODE), for FTA680's Tenure Type dropdown
   * (legacy {@code sil.lookup.filteredFileTypeCodes} with "R"). Legacy listed
   * them all, expired or not.
   */
  @Cacheable(cacheNames = CodeListCacheConfiguration.CODE_LISTS, key = "#root.methodName")
  public List<CodeOptionDto> rangeFileTypes() {
    return jdbc.query(
        """
        SELECT range_file_type_code AS code,
               range_file_type_code || ' - ' || description AS description
          FROM the.range_file_type_code
         ORDER BY range_file_type_code
        """,
        MAPPER);
  }

  /**
   * Range tenure statuses, for FTA001R's Status (legacy {@code fta.lookup.rangeTenureStatusCode},
   * {@code FTA_CODE_LISTS.GET_RANGE_TENURE_STATUS_CODE} with valid-only N): every code, expired
   * ones too, by code — as {@link #rangeFileTypes()} for its File Type. Labelled by description
   * alone, as the range tenure page shows a status.
   */
  @Cacheable(cacheNames = CodeListCacheConfiguration.CODE_LISTS, key = "#root.methodName")
  public List<CodeOptionDto> rangeTenureStatuses() {
    return jdbc.query(
        """
        SELECT range_tenure_status_code AS code,
               description
          FROM the.range_tenure_status_code
         ORDER BY range_tenure_status_code
        """,
        MAPPER);
  }

  /**
   * Billing instructions a user may choose on FTA680 (legacy
   * {@code fta.lookup.billingInstrCodeNoB}): every unexpired code but "B",
   * which only the system records.
   */
  @Cacheable(cacheNames = CodeListCacheConfiguration.CODE_LISTS, key = "#root.methodName")
  public List<CodeOptionDto> billingInstructions() {
    return jdbc.query(
        """
        SELECT billing_instruction_code AS code,
               billing_instruction_code || ' - ' || description AS description
          FROM the.billing_instruction_code
         WHERE billing_instruction_code <> 'B'
           AND expiry_date > SYSDATE
         ORDER BY billing_instruction_code
        """,
        MAPPER);
  }

  @Cacheable(cacheNames = CodeListCacheConfiguration.CODE_LISTS, key = "#root.methodName")
  public List<CodeOptionDto> fileTypes() {
    return jdbc.query(codeSql("file_type_code", "the.file_type_code"), MAPPER);
  }

  /**
   * The file types Add New Tenure offers: legacy FTA010's current FILE_TYPE_ADDNEW_CODE rows
   * (GET_FILE_TYPE_ADDNEW_CODE) that Headquarters may add (FTA_FILE_CP_AUTHORITY at the FILE
   * level; every FTA_ADMIN gets Headquarters' rules), without the range types.
   */
  @Cacheable(cacheNames = CodeListCacheConfiguration.CODE_LISTS, key = "#root.methodName")
  public List<CodeOptionDto> addNewFileTypes() {
    return jdbc.query("""
        SELECT a.file_type_addnew_code AS code,
               a.file_type_addnew_code || ' - ' || a.description AS description
          FROM the.file_type_addnew_code a
         WHERE SYSDATE BETWEEN a.effective_date AND a.expiry_date
           AND a.file_type_addnew_code NOT IN ('E01', 'E02', 'H01', 'H02')
           AND EXISTS (SELECT 1 FROM the.fta_file_level_authority fla
                        WHERE fla.file_type_code = a.file_type_addnew_code
                          AND fla.file_level_type = 'FILE'
                          AND fla.org_level_code = 'H')
         ORDER BY a.file_type_addnew_code
        """, MAPPER);
  }

  /**
   * File statuses. {@code TENURE_FILE_STATUS_CODE}, not {@code FILE_STATUS_CODE}
   * — the latter is a different table with a different key, and the search
   * filters {@code pfu.file_status_st}, which is the tenure one.
   */
  @Cacheable(cacheNames = CodeListCacheConfiguration.CODE_LISTS, key = "#root.methodName")
  public List<CodeOptionDto> fileStatuses() {
    return jdbc.query(
        codeSql("tenure_file_status_code", "the.tenure_file_status_code"), MAPPER);
  }

  @Cacheable(cacheNames = CodeListCacheConfiguration.CODE_LISTS, key = "#root.methodName")
  public List<CodeOptionDto> fileClientTypes() {
    return jdbc.query(codeSql("file_client_type_code", "the.file_client_type_code"), MAPPER);
  }

  @Cacheable(cacheNames = CodeListCacheConfiguration.CODE_LISTS, key = "#root.methodName")
  public List<CodeOptionDto> fileSources() {
    return jdbc.query(codeSql("file_source_code", "the.file_source_code"), MAPPER);
  }

  @Cacheable(cacheNames = CodeListCacheConfiguration.CODE_LISTS, key = "#root.methodName")
  public List<CodeOptionDto> mapNotationTypes() {
    return jdbc.query(
        codeSql("map_notation_type_code", "the.map_notation_type_code"), MAPPER);
  }

  /**
   * Range unit statuses, for the FTA006 range unit / pasture search and the range unit page.
   * Labelled by description alone, without the usual code prefix.
   */
  @Cacheable(cacheNames = CodeListCacheConfiguration.CODE_LISTS, key = "#root.methodName")
  public List<CodeOptionDto> rangeUnitStatuses() {
    return jdbc.query(RANGE_UNIT_STATUSES_SQL, MAPPER);
  }

  static final String RANGE_UNIT_STATUSES_SQL = """
      SELECT range_unit_status_code AS code,
             description
        FROM the.range_unit_status_code
       WHERE SYSDATE BETWEEN effective_date AND expiry_date
       ORDER BY range_unit_status_code
      """;

  /**
   * Range zones, for the FTA001R range tenure search.
   *
   * <p>The one code list that takes a filter: zones belong to a district, and
   * the legacy screen repopulates this list whenever Admin Org Unit changes.
   * Passing no district returns every zone.
   *
   * <p>{@code RANGE_ZONE} carries no effective/expiry pair, so this cannot use
   * the uniform code-table query.
   */
  // Keyed by position (#p0), not by parameter name: names are only visible when the code is
  // compiled with -parameters, and without them every district would share one entry.
  @Cacheable(cacheNames = CodeListCacheConfiguration.CODE_LISTS, key = "'rangeZones:' + (#p0 == null ? '' : #p0.trim())")
  public List<CodeOptionDto> rangeZones(String adminDistrictNo) {
    String sql =
        """
        SELECT rz.range_zone_code                                   AS code,
               rz.range_zone_code || ' - ' || rz.zone_description   AS description
          FROM the.range_zone rz
         WHERE (:adminDistrictNo IS NULL
                OR rz.admin_forest_district_no = TO_NUMBER(:adminDistrictNo))
         ORDER BY rz.range_zone_code
        """;
    return jdbc.query(
        sql,
        new org.springframework.jdbc.core.namedparam.MapSqlParameterSource(
            "adminDistrictNo",
            (adminDistrictNo == null || adminDistrictNo.isBlank()) ? null : adminDistrictNo.trim()),
        MAPPER);
  }

  /**
   * Land districts, for the FTA002 timber mark search.
   *
   * <p>Reads {@code PRIMARY_LAND_INDEX_CODE}. The legacy procedure names are
   * crossed over relative to the tables they read —
   * {@code PKG_SIL_CODE_LISTS.GET_LAND_DISTRICT_CODE} selects from
   * {@code PRIMARY_LAND_INDEX_CODE}, and {@code GET_PRIMARY_ID_CODE} selects
   * from {@code SECONDARY_LAND_INDEX_CODE}. Matching the names to the
   * similarly-named tables would wire both dropdowns to the wrong list.
   */
  @Cacheable(cacheNames = CodeListCacheConfiguration.CODE_LISTS, key = "#root.methodName")
  public List<CodeOptionDto> landDistricts() {
    return jdbc.query(
        codeSql("primary_land_index_code", "the.primary_land_index_code"), MAPPER);
  }

  /** Primary IDs, for the FTA002 timber mark search. Reads the secondary index — see above. */
  @Cacheable(cacheNames = CodeListCacheConfiguration.CODE_LISTS, key = "#root.methodName")
  public List<CodeOptionDto> primaryIds() {
    return jdbc.query(
        codeSql("secondary_land_index_code", "the.secondary_land_index_code"), MAPPER);
  }

  /** Salvage types, for the FTA002 and FTA005 searches. */
  @Cacheable(cacheNames = CodeListCacheConfiguration.CODE_LISTS, key = "#root.methodName")
  public List<CodeOptionDto> salvageTypes() {
    return jdbc.query(codeSql("salvage_type_code", "the.salvage_type_code"), MAPPER);
  }

  /** Quota types, to describe a cutting permit's (FTA902). */
  @Cacheable(cacheNames = CodeListCacheConfiguration.CODE_LISTS, key = "#root.methodName")
  public List<CodeOptionDto> quotaTypes() {
    return jdbc.query(codeSql("quota_type_code", "the.quota_type_code"), MAPPER);
  }

  /** Crown lands regions (FTA902's Land Region), to describe a cutting permit's. */
  @Cacheable(cacheNames = CodeListCacheConfiguration.CODE_LISTS, key = "#root.methodName")
  public List<CodeOptionDto> crownLandsRegions() {
    return jdbc.query(
        codeSql("crown_lands_region_code", "the.crown_lands_region_code"), MAPPER);
  }

  /**
   * Harvest authority statuses — the FTA002 "Mark Status" list and the FTA005
   * "CP Status" list both resolve to {@code fta.lookup.harvestAuthStatusCode}.
   */
  @Cacheable(cacheNames = CodeListCacheConfiguration.CODE_LISTS, key = "#root.methodName")
  public List<CodeOptionDto> harvestAuthStatuses() {
    return jdbc.query(
        codeSql("harvest_auth_status_code", "the.harvest_auth_status_code"), MAPPER);
  }

  /** Cut block statuses, for the FTA003 cut block search. */
  @Cacheable(cacheNames = CodeListCacheConfiguration.CODE_LISTS, key = "#root.methodName")
  public List<CodeOptionDto> blockStatuses() {
    return jdbc.query(codeSql("block_status_code", "the.block_status_code"), MAPPER);
  }

  /**
   * Districts — ORG_UNIT rows at the district level, for the FTA510 District
   * dropdown (legacy {@code sil.lookup.districtOrgUnitCode}). The code is the
   * ORG_UNIT_NO, as {@link #orgUnits()}.
   */
  @Cacheable(cacheNames = CodeListCacheConfiguration.CODE_LISTS, key = "#root.methodName")
  public List<CodeOptionDto> districts() {
    return jdbc.query(
        """
        SELECT TO_CHAR(org_unit_no)                   AS code,
               org_unit_code || ' - ' || org_unit_name AS description
          FROM the.org_unit
         WHERE org_level_code = 'D'
           AND SYSDATE BETWEEN effective_date AND expiry_date
         ORDER BY org_unit_code
        """,
        MAPPER);
  }

  /**
   * Districts as legacy FTA685 / FTA686 listed them ({@code fta.lookup.districtFilteredCodes},
   * {@code FTA_CODE_LISTS.GET_DISTRICT_FILTERED} for a user with no district): district-level
   * units that are their own district rollup, not yet expired, by code. The code is the
   * ORG_UNIT_NO, as {@link #districts()}.
   */
  @Cacheable(cacheNames = CodeListCacheConfiguration.CODE_LISTS, key = "#root.methodName")
  public List<CodeOptionDto> billingReportDistricts() {
    return jdbc.query(
        """
        SELECT TO_CHAR(org_unit_no)                   AS code,
               org_unit_code || ' - ' || org_unit_name AS description
          FROM the.org_unit
         WHERE org_unit_no = rollup_dist_no
           AND org_level_code = 'D'
           AND expiry_date > SYSDATE
         ORDER BY org_unit_code
        """,
        MAPPER);
  }

  /**
   * Districts as legacy's {@code sil.lookup.districtOrgUnitCode}
   * ({@code PKG_SIL_CODE_LISTS.GET_DISTRICT_ORG_UNIT_CODE}) lists them, for FTA902's District:
   * three-character codes starting with D, not yet expired, by code. Unlike {@link #districts()}
   * it goes by the code rather than the org level and ignores the effective date, as legacy does.
   * The code is the ORG_UNIT_NO, as {@link #districts()}.
   */
  @Cacheable(cacheNames = CodeListCacheConfiguration.CODE_LISTS, key = "#root.methodName")
  public List<CodeOptionDto> districtOrgUnits() {
    return jdbc.query(
        """
        SELECT TO_CHAR(org_unit_no)                   AS code,
               org_unit_code || ' - ' || org_unit_name AS description
          FROM the.org_unit
         WHERE org_unit_code LIKE 'D%'
           AND LENGTH(org_unit_code) = 3
           AND expiry_date > SYSDATE
         ORDER BY org_unit_code
        """,
        MAPPER);
  }

  /**
   * A tenure's admin org units as legacy's {@code sil.lookup.orgunit}
   * ({@code PKG_SIL_CODE_LISTS.GET_ORG_UNIT}) lists them for FTA100's Admin Org: every district
   * and region (a unit that is its own rollup) and the three-character HQ units, not yet expired —
   * districts first, then regions, then HQ, each by code. The code is the ORG_UNIT_NO.
   */
  @Cacheable(cacheNames = CodeListCacheConfiguration.CODE_LISTS, key = "#root.methodName")
  public List<CodeOptionDto> tenureAdminOrgUnits() {
    return jdbc.query(
        """
        SELECT TO_CHAR(org_unit_no)                   AS code,
               org_unit_code || ' - ' || org_unit_name AS description
          FROM the.org_unit
         WHERE (org_unit_no = rollup_region_no
                OR org_unit_no = rollup_dist_no
                OR (org_unit_code LIKE 'H%' AND LENGTH(org_unit_code) = 3))
           AND expiry_date > SYSDATE
         ORDER BY DECODE(SUBSTR(org_unit_code, 1, 1), 'D', 0, 'R', 1, 'H', 2, 3), org_unit_code
        """,
        MAPPER);
  }

  /**
   * Tenure Search's Admin Org list: current regions and districts only. The search filters on
   * nothing else — legacy FTA_001_TENR_SRCH adds no condition for any other level, so choosing
   * a Headquarters unit such as HTH returned the same as choosing none. "All organization
   * units" covers that case.
   */
  @Cacheable(cacheNames = CodeListCacheConfiguration.CODE_LISTS, key = "#root.methodName")
  public List<CodeOptionDto> tenureSearchOrgUnits() {
    return jdbc.query(
        """
        SELECT TO_CHAR(org_unit_no)                   AS code,
               org_unit_code || ' - ' || org_unit_name AS description
          FROM the.org_unit
         WHERE SYSDATE BETWEEN effective_date AND expiry_date
           AND LENGTH(org_unit_code) = 3
           AND org_level_code IN ('R', 'D')
         ORDER BY org_unit_code
        """,
        MAPPER);
  }

  /**
   * Regions — ORG_UNIT rows at the region level, for the FTA640 Region dropdown
   * (legacy {@code fta.lookup.regionOrgUnitCode}). The code is the ORG_UNIT_NO,
   * as {@link #districts()}.
   */
  /**
   * Each district's region: district ORG_UNIT_NO to its ROLLUP_REGION_NO, so a screen can offer
   * only the districts of the region picked (e.g. Archive Tenures).
   */
  @Cacheable(cacheNames = CodeListCacheConfiguration.CODE_LISTS, key = "#root.methodName")
  public Map<String, String> districtRegions() {
    Map<String, String> out = new HashMap<>();
    jdbc.query(
        """
        SELECT TO_CHAR(org_unit_no) AS district, TO_CHAR(rollup_region_no) AS region
          FROM the.org_unit
         WHERE org_unit_no = rollup_dist_no
           AND rollup_region_no IS NOT NULL
        """,
        rs -> {
          out.put(rs.getString("district"), rs.getString("region"));
        });
    return out;
  }

  @Cacheable(cacheNames = CodeListCacheConfiguration.CODE_LISTS, key = "#root.methodName")
  public List<CodeOptionDto> regions() {
    return jdbc.query(
        """
        SELECT TO_CHAR(org_unit_no)                   AS code,
               org_unit_code || ' - ' || org_unit_name AS description
          FROM the.org_unit
         WHERE org_level_code = 'R'
           AND SYSDATE BETWEEN effective_date AND expiry_date
         ORDER BY org_unit_code
        """,
        MAPPER);
  }

  /** Marking requirements (MARKING_METHOD_CODE), for the FTA510 edit form. */
  @Cacheable(cacheNames = CodeListCacheConfiguration.CODE_LISTS, key = "#root.methodName")
  public List<CodeOptionDto> markingMethods() {
    return jdbc.query(codeSql("marking_method_code", "the.marking_method_code"), MAPPER);
  }

  /** Marking instruments (MARKING_INSTRUMENT_CODE), for the FTA510 edit form. */
  @Cacheable(cacheNames = CodeListCacheConfiguration.CODE_LISTS, key = "#root.methodName")
  public List<CodeOptionDto> markingInstruments() {
    return jdbc.query(
        codeSql("marking_instrument_code", "the.marking_instrument_code"), MAPPER);
  }

  /**
   * Each district's default cascade split, from {@code DIST_TENR_DEFLT} — what
   * legacy's {@code FTA_GET_DEFAULT_CASCADE} returns. The code is the district's
   * {@code ORG_UNIT_NO}, as in {@link #districts()}; the description is the
   * cascade split code. Districts without a default are absent.
   */
  @Cacheable(cacheNames = CodeListCacheConfiguration.CODE_LISTS, key = "#root.methodName")
  public List<CodeOptionDto> districtDefaultCascades() {
    return jdbc.query(
        """
        SELECT TO_CHAR(admin_forest_dist) AS code,
               cascade_ind                AS description
          FROM the.dist_tenr_deflt
         WHERE cascade_ind IS NOT NULL
        """,
        MAPPER);
  }

  /** Cascade split codes, for the FTA510 edit form. */
  @Cacheable(cacheNames = CodeListCacheConfiguration.CODE_LISTS, key = "#root.methodName")
  public List<CodeOptionDto> cascadeSplits() {
    return jdbc.query(codeSql("cascade_split_code", "the.cascade_split_code"), MAPPER);
  }

  /**
   * Private mark types — the FTA510 Mark Type dropdown (legacy
   * {@code fta.lookup.privateMarkTypeCode}). B15 and B16 are left out: legacy treats them
   * as view-only and refuses to assign a mark of either.
   */
  @Cacheable(cacheNames = CodeListCacheConfiguration.CODE_LISTS, key = "#root.methodName")
  public List<CodeOptionDto> privateMarkTypes() {
    return jdbc.query(
        """
        SELECT private_mark_type_code AS code,
               private_mark_type_code || ' - ' || description AS description
          FROM the.private_mark_type_code
         WHERE SYSDATE BETWEEN effective_date AND expiry_date
           AND private_mark_type_code NOT IN ('B15', 'B16')
         ORDER BY private_mark_type_code
        """,
        MAPPER);
  }

  /** Private mark amendment statuses (PRIVATE_MARK_AMEND_STATUS_CODE). */
  @Cacheable(cacheNames = CodeListCacheConfiguration.CODE_LISTS, key = "#root.methodName")
  public List<CodeOptionDto> privateMarkAmendStatuses() {
    return jdbc.query(
        codeSql("private_mark_amend_status_code", "the.private_mark_amend_status_code"),
        MAPPER);
  }

  /**
   * Private mark statuses, for the FTA500 application/amendment list.
   *
   * <p>Not {@code MARK_STATUS_CODE} — that one belongs to
   * {@code TIMBER_MARK.mark_status_st}. This list backs
   * {@code PRIVATE_MARK_CERTIFICATE.private_mark_status_code} and the amendment
   * status beside it, whose values are HN, PA, PI, DV, HI, HX and EX (expired).
   */
  @Cacheable(cacheNames = CodeListCacheConfiguration.CODE_LISTS, key = "#root.methodName")
  public List<CodeOptionDto> privateMarkStatuses() {
    return jdbc.query(
        codeSql("private_mark_status_code", "the.private_mark_status_code"), MAPPER);
  }

  /**
   * Licence-to-cut codes — the FTA005 "Purpose" dropdown.
   *
   * <p>The control is drawn inside the screen's "Oil and Gas Criteria" box, but
   * it filters {@code HARVESTING_AUTHORITY.licence_to_cut_code}, an ordinary
   * harvesting authority column rather than an oil-and-gas one. Legacy resolves
   * the list through {@code fta.lookup.og.masterLicenceToCutCode}.
   *
   * <p>It is a filter only: {@code licence_to_cut_code} is not selected by the
   * search and never appears in the results grid.
   */
  @Cacheable(cacheNames = CodeListCacheConfiguration.CODE_LISTS, key = "#root.methodName")
  public List<CodeOptionDto> licenceToCutCodes() {
    return jdbc.query(codeSql("licence_to_cut_code", "the.licence_to_cut_code"), MAPPER);
  }

  /**
   * Harvest authority client types — the FTA005 "Client Type" dropdown.
   *
   * <p>Legacy defaults this to {@code L} (the licensee of the cutting permit)
   * inside its client sub-select. Leaving it unset changes the search shape
   * rather than merely widening it: with no client type the sub-select falls
   * back to the file's {@code A} client from {@code FOREST_FILE_CLIENT}.
   */
  @Cacheable(cacheNames = CodeListCacheConfiguration.CODE_LISTS, key = "#root.methodName")
  public List<CodeOptionDto> harvestAuthClientTypes() {
    return jdbc.query(
        codeSql("harvest_auth_client_type_code", "the.harvest_auth_client_type_code"), MAPPER);
  }


}
