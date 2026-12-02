package ca.bc.gov.nrs.fta.shared.service;

import ca.bc.gov.nrs.fta.shared.csv.CsvStreamingJdbc;
import ca.bc.gov.nrs.fta.shared.csv.CsvWriter;
import ca.bc.gov.nrs.fta.shared.dto.CodeOptionDto;
import ca.bc.gov.nrs.fta.shared.dto.MgmtUnitSearchDto;
import ca.bc.gov.nrs.fta.shared.dto.PagedResponse;
import ca.bc.gov.nrs.fta.shared.sql.ColumnSort;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * SIL004 — Management Unit Search: the management units ({@code FOREST_MGMT_UNIT}) of one type,
 * or of every type.
 *
 * <p>Ports {@code SIL_004_MGMT_SRCH_V002.GET_LIST}. Its one criterion is the Management Unit
 * Type (legacy's {@code p_mgmt_skey}, which despite the name holds the type code); blank means
 * every type. Expired units are listed too, as legacy listed them. Its type list is
 * {@code PKG_SIL_CODE_LISTS.GET_MGMT_UNIT_TYPE_CODE}: every type, expired ones too, by code.
 *
 * <p>Legacy also opened SIL004 from the Mgmt Unit fields of other screens to pick a unit; here
 * those fields are an autocomplete over the same units, so this page is the search alone.
 */
@Service
public class MgmtUnitSearchService {

  private final NamedParameterJdbcTemplate jdbc;

  private final CsvStreamingJdbc streamingJdbc;

  public MgmtUnitSearchService(NamedParameterJdbcTemplate jdbc, CsvStreamingJdbc streamingJdbc) {
    this.jdbc = jdbc;
    this.streamingJdbc = streamingJdbc;
  }

  private static final String SELECT_COLUMNS =
      """
      SELECT fmu.mgmt_unit_type_code                              AS mgmt_unit_type_code,
             fmu.mgmt_unit_type_code || ' - ' || mutc.description AS mgmt_unit_type_desc,
             fmu.mgmt_unit_id                                     AS mgmt_unit_id,
             fmu.description                                      AS description,
             fmu.expiry_date                                      AS expiry_date
      """;

  /**
   * The tables and predicate, shared verbatim by the page query and the count, so a count can
   * never filter differently from the rows it is counting.
   */
  private static final String FROM_WHERE =
      """
        FROM the.forest_mgmt_unit fmu
        JOIN the.mgmt_unit_type_code mutc
          ON mutc.mgmt_unit_type_code = fmu.mgmt_unit_type_code
       WHERE (:mgmtUnitTypeCode IS NULL OR fmu.mgmt_unit_type_code = :mgmtUnitTypeCode)
      """;

  /** GET_MGMT_UNIT_TYPE_CODE: every type, expired ones too, by code. */
  private static final String TYPES_SQL =
      """
      SELECT mgmt_unit_type_code                       AS code,
             mgmt_unit_type_code || ' - ' || description AS description
        FROM the.mgmt_unit_type_code
       ORDER BY mgmt_unit_type_code
      """;

  /**
   * Results-table columns a user can sort on, keyed as the frontend names them, mapped to the
   * wrapped query's aliases.
   */
  private static final Map<String, String> SORT_COLUMNS = Map.of(
      "mgmtUnitTypeDesc", "mgmt_unit_type_desc",
      "mgmtUnitId", "mgmt_unit_id",
      "description", "description",
      "expiryDate", "expiry_date");

  /** Legacy's order, by type then id; also the tie-breaker (the pair is the key). */
  private static final String DEFAULT_ORDER = "mgmt_unit_type_code, mgmt_unit_id";

  /** The rows, unpaged, in the column sort or else legacy's order. */
  static String resultsQuery(String sort) {
    return "SELECT * FROM (\n" + SELECT_COLUMNS + FROM_WHERE + ")"
        + ColumnSort.orderBy(sort, SORT_COLUMNS, DEFAULT_ORDER, DEFAULT_ORDER)
        + "\n";
  }

  private static final RowMapper<MgmtUnitSearchDto> ROW_MAPPER =
      (rs, rowNum) -> new MgmtUnitSearchDto(
          rs.getString("mgmt_unit_type_code"),
          rs.getString("mgmt_unit_type_desc"),
          rs.getString("mgmt_unit_id"),
          rs.getString("description"),
          rs.getObject("expiry_date", LocalDate.class));

  /** The Management Unit Type list, for the search's one criterion. */
  public List<CodeOptionDto> types() {
    return jdbc.query(TYPES_SQL, (rs, n) ->
        new CodeOptionDto(rs.getString("code"), rs.getString("description")));
  }

  /**
   * The management units of {@code mgmtUnitTypeCode}, or of every type when it is blank.
   *
   * @param sort {@code <column>,asc|desc} ({@link ColumnSort}); null keeps legacy's order
   */
  public PagedResponse<MgmtUnitSearchDto> search(
      String mgmtUnitTypeCode, int page, int size, String sort) {
    MapSqlParameterSource params = criteria(mgmtUnitTypeCode);

    Long total = jdbc.queryForObject("SELECT COUNT(*)\n" + FROM_WHERE, params, Long.class);
    long totalElements = total == null ? 0L : total;

    MapSqlParameterSource pageParams = new MapSqlParameterSource()
        .addValues(params.getValues())
        .addValue("offset", (long) page * size)
        .addValue("size", size);

    List<MgmtUnitSearchDto> rows = jdbc.query(
        resultsQuery(sort) + " OFFSET :offset ROWS FETCH NEXT :size ROWS ONLY",
        pageParams,
        ROW_MAPPER);

    return PagedResponse.ofPage(rows, page, size, totalElements);
  }

  /**
   * Every matching unit as a CSV, the same criterion and order as {@link #search}, unpaged.
   * Columns match the page's table (its {@code HEADERS}); keep the two in step.
   */
  public void exportCsv(String mgmtUnitTypeCode, String sort, CsvWriter csv) {
    csv.writeRow(
        "Management unit type", "Management unit ID", "Management unit name", "Expiry date");

    streamingJdbc.jdbc().query(
        resultsQuery(sort),
        criteria(mgmtUnitTypeCode),
        // Cast required: a void lambda body matches both the RowCallbackHandler
        // and ResultSetExtractor overloads, so the compiler cannot choose.
        (RowCallbackHandler) rs -> csv.writeRow(
            rs.getString("mgmt_unit_type_desc"),
            rs.getString("mgmt_unit_id"),
            rs.getString("description"),
            rs.getObject("expiry_date", LocalDate.class)));
  }

  private static MapSqlParameterSource criteria(String mgmtUnitTypeCode) {
    String type = mgmtUnitTypeCode == null || mgmtUnitTypeCode.isBlank()
        ? null
        : mgmtUnitTypeCode.trim().toUpperCase(Locale.ROOT);
    return new MapSqlParameterSource().addValue("mgmtUnitTypeCode", type);
  }
}
