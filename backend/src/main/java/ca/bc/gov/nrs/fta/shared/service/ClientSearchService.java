package ca.bc.gov.nrs.fta.shared.service;

import ca.bc.gov.nrs.fta.shared.csv.CsvStreamingJdbc;
import ca.bc.gov.nrs.fta.shared.csv.CsvWriter;
import ca.bc.gov.nrs.fta.shared.dto.ClientLocationDto;
import ca.bc.gov.nrs.fta.shared.dto.ClientSearchDto;
import ca.bc.gov.nrs.fta.shared.dto.PagedResponse;
import ca.bc.gov.nrs.fta.shared.sql.ClientNameSql;
import ca.bc.gov.nrs.fta.shared.sql.ColumnSort;
import java.util.List;
import java.util.Map;
import java.util.Locale;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * Client search business logic.
 *
 * <p>Ports the legacy Oracle package
 * {@code THE.FTA_SIL_21_CLIENT_SEARCH_V002.get_client_search}. Every criterion
 * is a prefix match except the client number, which the legacy package matches
 * exactly — a partial client number returning near-misses would be worse than
 * returning nothing.
 *
 * <p>The SQL runs against the BC Gov shared Oracle ({@code THE}) via the
 * configured {@code DataSource}; there is no local database, so it is exercised
 * only in a deployed environment.
 */
@Service
public class ClientSearchService {

  private final NamedParameterJdbcTemplate jdbc;

  private final CsvStreamingJdbc streamingJdbc;

  public ClientSearchService(NamedParameterJdbcTemplate jdbc, CsvStreamingJdbc streamingJdbc) {
    this.jdbc = jdbc;
    this.streamingJdbc = streamingJdbc;
  }

  /**
   * The selected columns.
   *
   * <p>The client name comes from {@link ClientNameSql#displayName}, not from
   * the legacy package's own concatenation. SIL21 builds the name as
   * {@code TRIM(client_name || ', ' || middle || ', ' || first)}, which leaves a
   * company — with no legal first or middle name — reading "ABC LIMITED
   * PARTNERSHIP, ,". The shared helper appends the legal names only when there
   * are some, and it is what every other screen in this application already
   * uses, so a client reads the same everywhere.
   */
  private static final String SELECT_COLUMNS =
      """
      SELECT t2.client_number                              AS client_number,
             t1.client_acronym                             AS client_acronym,
             NVL(t1.client_acronym, t2.client_number)      AS display_client_number,
      """
          + "       " + ClientNameSql.displayName("t2") + " AS client_name,\n"
          + """
             t2.legal_first_name                           AS legal_first_name,
             t2.legal_middle_name                          AS legal_middle_name,
             t3.client_locn_code                           AS client_locn_code,
             t3.client_locn_name                           AS client_locn_name,
             t3.city                                       AS city,
             t2.client_status_code                         AS client_status_code
      """;

  /**
   * The tables and predicates, shared verbatim by the page query and the count,
   * so a count can never filter differently from the rows it is counting.
   */
  private static final String FROM_WHERE =
      """
        FROM the.forest_client t2
        JOIN the.client_location t3    ON t3.client_number = t2.client_number
        LEFT JOIN the.client_acronym t1 ON t1.client_number = t2.client_number
       WHERE (:clientAcronym  IS NULL OR t1.client_acronym LIKE UPPER(:clientAcronym) || '%')
         AND (:clientNumber   IS NULL OR t2.client_number = :clientNumber)
         AND (:clientName     IS NULL OR UPPER(t2.client_name) LIKE UPPER(:clientName) || '%')
         AND (:legalFirstName IS NULL
              OR UPPER(t2.legal_first_name) LIKE UPPER(:legalFirstName) || '%')
         AND (:legalMiddleName IS NULL
              OR UPPER(t2.legal_middle_name) LIKE UPPER(:legalMiddleName) || '%')
      """;

  // The legacy cursor's order. Deterministic, so a row cannot appear on two
  // different pages once OFFSET is applied.
  private static final String ORDER_BY =
      """
       ORDER BY t2.client_name,
                t2.legal_first_name,
                t2.legal_middle_name,
                t3.client_locn_code
      """;

  /**
   * Results-table columns a user can sort on, keyed as the frontend names them, mapped to
   * the wrapped query's aliases (so "client name" is the displayed name).
   */
  private static final Map<String, String> SORT_COLUMNS = Map.of(
      "clientAcronym", "client_acronym",
      "clientNumber", "client_number",
      "clientLocnCode", "client_locn_code",
      "clientName", "client_name",
      "clientLocnName", "client_locn_name",
      "city", "city",
      "clientStatusCode", "client_status_code");

  /**
   * The rows, unpaged. With a column sort they are sorted outside the select, on its
   * aliases; client number and location (unique together) trail it so a row cannot land
   * on two pages. Without one, the legacy order.
   */
  private static String resultsQuery(String sort) {
    String columnSort = ColumnSort.expression(sort, SORT_COLUMNS);
    if (columnSort == null) {
      return SELECT_COLUMNS + FROM_WHERE + ORDER_BY;
    }
    return "SELECT * FROM (\n" + SELECT_COLUMNS + FROM_WHERE + ")\n ORDER BY " + columnSort
        + ", client_number, client_locn_code\n";
  }

  private static final RowMapper<ClientSearchDto> ROW_MAPPER =
      (rs, rowNum) -> new ClientSearchDto(
          rs.getString("client_number"),
          rs.getString("client_acronym"),
          rs.getString("display_client_number"),
          rs.getString("client_name"),
          rs.getString("legal_first_name"),
          rs.getString("legal_middle_name"),
          rs.getString("client_locn_code"),
          rs.getString("client_locn_name"),
          rs.getString("city"),
          rs.getString("client_status_code"));

  /**
   * Client search — mirrors {@code FTA_SIL_21_CLIENT_SEARCH_V002.get_client_search}.
   *
   * @param clientNumber    exact client number, or null
   * @param clientAcronym   client acronym (prefix match), or null
   * @param clientName      client surname / name (prefix match), or null
   * @param legalFirstName  legal first name (prefix match), or null
   * @param legalMiddleName legal middle name (prefix match), or null
   * @param page            0-indexed page number
   * @param size            rows per page
   */
  public PagedResponse<ClientSearchDto> search(
      String clientNumber,
      String clientAcronym,
      String clientName,
      String legalFirstName,
      String legalMiddleName,
      int page,
      int size) {
    return search(clientNumber, clientAcronym, clientName, legalFirstName, legalMiddleName,
        page, size, null);
  }

  /**
   * {@link #search(String, String, String, String, String, int, int)} in a results-table
   * column sort.
   *
   * @param sort {@code <column>,asc|desc} ({@link ColumnSort}); null keeps the legacy order
   */
  public PagedResponse<ClientSearchDto> search(
      String clientNumber,
      String clientAcronym,
      String clientName,
      String legalFirstName,
      String legalMiddleName,
      int page,
      int size,
      String sort) {
    MapSqlParameterSource params =
        criteria(clientNumber, clientAcronym, clientName, legalFirstName, legalMiddleName);

    Long total = jdbc.queryForObject("SELECT COUNT(*)\n" + FROM_WHERE, params, Long.class);
    long totalElements = total == null ? 0L : total;

    MapSqlParameterSource pageParams = new MapSqlParameterSource()
        .addValues(params.getValues())
        .addValue("offset", (long) page * size)
        .addValue("size", size);

    List<ClientSearchDto> rows = jdbc.query(
        resultsQuery(sort)
            + " OFFSET :offset ROWS FETCH NEXT :size ROWS ONLY",
        pageParams,
        ROW_MAPPER);

    return PagedResponse.ofPage(rows, page, size, totalElements);
  }

  /**
   * Streams every matching client to a CSV, the same criteria and order as
   * {@link #search} with no paging.
   *
   * <p>Columns match the Client Search table on screen (see the frontend page's
   * {@code HEADERS}); keep the two in step.
   */
  public void exportCsv(
      String clientNumber,
      String clientAcronym,
      String clientName,
      String legalFirstName,
      String legalMiddleName,
      CsvWriter csv) {
    exportCsv(clientNumber, clientAcronym, clientName, legalFirstName, legalMiddleName, null,
        csv);
  }

  /** {@link #exportCsv(String, String, String, String, String, CsvWriter)} in a column sort. */
  public void exportCsv(
      String clientNumber,
      String clientAcronym,
      String clientName,
      String legalFirstName,
      String legalMiddleName,
      String sort,
      CsvWriter csv) {

    csv.writeRow(
        "Client acronym",
        "Client number",
        "Location code",
        "Client name",
        "Location",
        "City",
        "Status");

    streamingJdbc.jdbc().query(
        resultsQuery(sort),
        criteria(clientNumber, clientAcronym, clientName, legalFirstName, legalMiddleName),
        // Cast required: a void lambda body matches both the RowCallbackHandler
        // and ResultSetExtractor overloads, so the compiler cannot choose.
        (RowCallbackHandler) rs -> csv.writeRow(
            rs.getString("client_acronym"),
            rs.getString("client_number"),
            rs.getString("client_locn_code"),
            rs.getString("client_name"),
            rs.getString("client_locn_name"),
            rs.getString("city"),
            rs.getString("client_status_code")));
  }

  /**
   * The type-ahead behind every forest client autocomplete: up to {@code limit}
   * clients whose number or name contains what the user has typed — one row per
   * client, its location columns null. The client's locations are a separate pick
   * ({@link #locations}), offered once a client is chosen.
   *
   * <p>All digits is read as a client number, anything else as a name — rather
   * than OR-ing both. Both are contains matches, so "PLYWOOD" finds
   * "ABC PLYWOOD LTD"; rows that start with the text sort first, so a prefix
   * typist still sees their client at the top.
   *
   * <p>A leading {@code %} cannot use the {@code CLIENT_NAME} index, so this is a
   * scan of {@code FOREST_CLIENT}; the minimum length the field enforces and the
   * row limit keep it bounded. The name column is left bare because
   * {@code FOREST_CLIENT} holds names upper-cased (the typed text is upper-cased
   * here instead).
   */
  public List<ClientSearchDto> suggest(String query, int limit) {
    String text = blankToNull(query);
    if (text == null) {
      return List.of();
    }
    String typed = text.trim().toUpperCase(Locale.CANADA);
    boolean byNumber = typed.chars().allMatch(Character::isDigit);

    MapSqlParameterSource params = new MapSqlParameterSource()
        .addValue("typed", typed)
        .addValue("limit", limit);

    String column = byNumber ? "t2.client_number" : "t2.client_name";
    String predicate = " WHERE " + column + " LIKE '%' || :typed || '%'\n"
        + "   AND EXISTS (SELECT 1 FROM the.client_location t3"
        + " WHERE t3.client_number = t2.client_number)\n";
    String orderBy = " ORDER BY CASE WHEN " + column + " LIKE :typed || '%' THEN 0 ELSE 1 END,\n"
        + "          t2.client_name, t2.client_number\n";

    return jdbc.query(
        SUGGEST_COLUMNS + SUGGEST_FROM + predicate + orderBy + " FETCH FIRST :limit ROWS ONLY",
        params,
        ROW_MAPPER);
  }

  /**
   * The suggest query's columns: {@link #SELECT_COLUMNS} for one row per client. A client
   * may hold more than one acronym, so the first is taken rather than joined; the location
   * columns are null, as a location is picked separately.
   */
  private static final String SUGGEST_COLUMNS =
      """
      SELECT t2.client_number                              AS client_number,
             t1.client_acronym                             AS client_acronym,
             NVL(t1.client_acronym, t2.client_number)      AS display_client_number,
      """
          + "       " + ClientNameSql.displayName("t2") + " AS client_name,\n"
          + """
             t2.legal_first_name                           AS legal_first_name,
             t2.legal_middle_name                          AS legal_middle_name,
             CAST(NULL AS VARCHAR2(2))                     AS client_locn_code,
             CAST(NULL AS VARCHAR2(40))                    AS client_locn_name,
             CAST(NULL AS VARCHAR2(30))                    AS city,
             t2.client_status_code                         AS client_status_code
      """;

  /**
   * Every location of one client, in location-code order, for the location field beside a
   * picked client. Expired locations are included and flagged: a search may need to find
   * files held at one, and a form's own checks decide whether one may be used.
   *
   * @param clientNumber the picked client's number; anything not 1–8 digits returns nothing
   */
  public List<ClientLocationDto> locations(String clientNumber) {
    if (clientNumber == null || !clientNumber.trim().matches("\\d{1,8}")) {
      return List.of();
    }
    return jdbc.query(
        """
        SELECT client_locn_code, client_locn_name, city, locn_expired_ind
          FROM the.client_location
         WHERE client_number = :clientNumber
         ORDER BY client_locn_code
        """,
        new MapSqlParameterSource("clientNumber", clientNumber.trim()),
        (rs, n) -> new ClientLocationDto(
            rs.getString("client_locn_code"),
            rs.getString("client_locn_name"),
            rs.getString("city"),
            "Y".equals(rs.getString("locn_expired_ind"))));
  }

  /**
   * The suggest query's tables: the client and its first acronym. Locations are only
   * required to exist; a type-ahead filters on one typed value, not the screen's five
   * criteria.
   */
  private static final String SUGGEST_FROM =
      """
        FROM the.forest_client t2
        LEFT JOIN (SELECT client_number, MIN(client_acronym) AS client_acronym
                     FROM the.client_acronym
                    GROUP BY client_number) t1 ON t1.client_number = t2.client_number
      """;

  private static MapSqlParameterSource criteria(
      String clientNumber,
      String clientAcronym,
      String clientName,
      String legalFirstName,
      String legalMiddleName) {
    return new MapSqlParameterSource()
        .addValue("clientNumber", blankToNull(clientNumber))
        .addValue("clientAcronym", blankToNull(clientAcronym))
        .addValue("clientName", blankToNull(clientName))
        .addValue("legalFirstName", blankToNull(legalFirstName))
        .addValue("legalMiddleName", blankToNull(legalMiddleName));
  }

  private static String blankToNull(String s) {
    return (s == null || s.isBlank()) ? null : s;
  }
}
