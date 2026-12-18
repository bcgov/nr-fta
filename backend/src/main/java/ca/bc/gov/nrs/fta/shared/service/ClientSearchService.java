package ca.bc.gov.nrs.fta.shared.service;

import ca.bc.gov.nrs.fta.shared.csv.CsvStreamingJdbc;
import ca.bc.gov.nrs.fta.shared.csv.CsvWriter;
import ca.bc.gov.nrs.fta.shared.dto.ClientLocationDto;
import ca.bc.gov.nrs.fta.shared.dto.ClientSearchDto;
import ca.bc.gov.nrs.fta.shared.dto.PagedResponse;
import ca.bc.gov.nrs.fta.shared.sql.ClientNameSql;
import ca.bc.gov.nrs.fta.shared.sql.ColumnSort;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Locale;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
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

  private static final Logger LOG = LoggerFactory.getLogger(ClientSearchService.class);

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
   * clients matching what the user has typed — one row per client, its location
   * columns null. The client's locations are a separate pick ({@link #locations}),
   * offered once a client is chosen.
   *
   * <p>All digits is read as a client number (contains), anything else as a name, in
   * two passes:
   *
   * <ol>
   *   <li><b>Words.</b> Every typed word must appear somewhere in the client's name —
   *       the company or surname, the legal first name or the legal middle name — so
   *       "PLYWOOD" finds "ABC PLYWOOD LTD" and "margaret mcleod" (or "mcleod
   *       margaret") finds MCLEOD, MARGARET. Names that start with the text come
   *       first.</li>
   *   <li><b>Spelling.</b> When two or more words were typed and the first pass left
   *       room, individuals whose first and last names are spelled <em>like</em> the
   *       first and last typed words, in either order — "margarite mcload" finds
   *       MCLEOD, MARGUERITE. Oracle's {@code UTL_MATCH.JARO_WINKLER_SIMILARITY} scores
   *       each name part (0–100): at least {@value #SURNAME_MIN} for the surname and
   *       {@value #FIRST_NAME_MIN} for the first name, best scores first. The whole
   *       name is not scored as one string, which ranks MACDONALD, MARGARET as close
   *       to "margarite mcload" as MCLEOD. Only surnames starting with the first
   *       letter of one of those two words are scored, which keeps the scan cheap.
   *       The Forest Client API's fuzzy search uses the same function.</li>
   * </ol>
   *
   * <p>A leading {@code %} cannot use the {@code CLIENT_NAME} index, so both passes
   * scan {@code FOREST_CLIENT}; the field's minimum length, its debounce and the row
   * limit keep that bounded. Names are compared bare because {@code FOREST_CLIENT}
   * holds them upper-cased (the typed text is upper-cased here instead).
   */
  public List<ClientSearchDto> suggest(String query, int limit) {
    String text = blankToNull(query);
    if (text == null) {
      return List.of();
    }
    String typed = text.trim().toUpperCase(Locale.CANADA);
    if (typed.chars().allMatch(Character::isDigit)) {
      return jdbc.query(
          SUGGEST_COLUMNS + SUGGEST_FROM
              + " WHERE t2.client_number LIKE '%' || :typed || '%'\n" + HAS_LOCATION
              + " ORDER BY CASE WHEN t2.client_number LIKE :typed || '%' THEN 0 ELSE 1 END,\n"
              + "          t2.client_name, t2.client_number\n"
              + " FETCH FIRST :limit ROWS ONLY",
          new MapSqlParameterSource().addValue("typed", typed).addValue("limit", limit),
          ROW_MAPPER);
    }

    List<String> words = suggestWords(typed);
    if (words.isEmpty()) {
      return List.of();
    }
    List<ClientSearchDto> found =
        new ArrayList<>(jdbc.query(wordsSql(words.size()), wordsParams(typed, words, limit),
            ROW_MAPPER));
    if (words.size() < 2 || found.size() >= limit) {
      return found;
    }

    String first = words.get(0);
    String last = words.get(words.size() - 1);
    MapSqlParameterSource params = new MapSqlParameterSource()
        .addValue("w1", first)
        .addValue("w2", last)
        .addValue("i1", first.substring(0, 1))
        .addValue("i2", last.substring(0, 1))
        .addValue("limit", limit);
    List<ClientSearchDto> alike;
    try {
      alike = jdbc.query(spelledLikeSql(), params, ROW_MAPPER);
    } catch (DataAccessException e) {
      // The word matches still stand; a missing UTL_MATCH grant must not empty the field.
      LOG.warn("Client name spelling match unavailable: {}", e.getMessage());
      return found;
    }
    Set<String> seen = new HashSet<>();
    found.forEach(c -> seen.add(c.clientNumber()));
    for (ClientSearchDto c : alike) {
      if (found.size() >= limit) {
        break;
      }
      if (seen.add(c.clientNumber())) {
        found.add(c);
      }
    }
    return found;
  }

  /** The most typed words the name pass matches on; more adds nothing but cost. */
  static final int MAX_WORDS = 4;

  /** Least surname similarity (0–100) for the spelling pass. */
  static final int SURNAME_MIN = 85;

  /** Least first-name similarity (0–100) for the spelling pass. */
  static final int FIRST_NAME_MIN = 80;

  /**
   * The typed name's words: split on spaces and commas ("MCLEOD, MARGARET"), each kept
   * to letters, digits and the punctuation names carry, with {@code %} and {@code _} gone
   * so they cannot act as wildcards. At most {@link #MAX_WORDS}.
   */
  static List<String> suggestWords(String typed) {
    List<String> words = new ArrayList<>();
    for (String w : typed.split("[\\s,]+")) {
      String clean = w.replaceAll("[%_\\\\]", "");
      if (!clean.isEmpty() && words.size() < MAX_WORDS) {
        words.add(clean);
      }
    }
    return words;
  }

  /** The words pass: each word somewhere in the client's name parts. */
  static String wordsSql(int wordCount) {
    StringBuilder where = new StringBuilder(" WHERE 1 = 1\n");
    for (int i = 0; i < wordCount; i++) {
      where.append("   AND (t2.client_name LIKE '%' || :w").append(i).append(" || '%'")
          .append(" OR t2.legal_first_name LIKE '%' || :w").append(i).append(" || '%'")
          .append(" OR t2.legal_middle_name LIKE '%' || :w").append(i).append(" || '%')\n");
    }
    return SUGGEST_COLUMNS + SUGGEST_FROM + where + HAS_LOCATION
        + " ORDER BY CASE WHEN t2.client_name LIKE :typed || '%' THEN 0"
        + " WHEN t2.client_name LIKE :w0 || '%' THEN 1 ELSE 2 END,\n"
        + "          t2.client_name, t2.legal_first_name, t2.client_number\n"
        + " FETCH FIRST :limit ROWS ONLY";
  }

  private static MapSqlParameterSource wordsParams(String typed, List<String> words, int limit) {
    MapSqlParameterSource p = new MapSqlParameterSource()
        .addValue("typed", typed.replaceAll("[%_\\\\]", ""))
        .addValue("limit", limit);
    for (int i = 0; i < words.size(); i++) {
      p.addValue("w" + i, words.get(i));
    }
    return p;
  }

  /** Clients that have a location: only those can be picked. */
  private static final String HAS_LOCATION =
      "   AND EXISTS (SELECT 1 FROM the.client_location t3"
          + " WHERE t3.client_number = t2.client_number)\n";

  /**
   * The spelling pass (see {@link #suggest}): individuals scored on first and last name in
   * both orders — {@code :w1} as the first name and {@code :w2} as the surname, or the
   * reverse — kept when one order clears both minimums.
   */
  static String spelledLikeSql() {
    return "SELECT * FROM (\n"
          + "  SELECT s.*,\n"
          + "         CASE WHEN fs >= " + FIRST_NAME_MIN + " AND ls >= " + SURNAME_MIN
          + " THEN fs + ls ELSE 0 END AS score_a,\n"
          + "         CASE WHEN rfs >= " + FIRST_NAME_MIN + " AND rls >= " + SURNAME_MIN
          + " THEN rfs + rls ELSE 0 END AS score_b\n"
          + "    FROM (\n"
          + SUGGEST_COLUMNS
          + "           , UTL_MATCH.JARO_WINKLER_SIMILARITY(t2.legal_first_name, :w1) AS fs,\n"
          + "             UTL_MATCH.JARO_WINKLER_SIMILARITY(t2.client_name, :w2) AS ls,\n"
          + "             UTL_MATCH.JARO_WINKLER_SIMILARITY(t2.legal_first_name, :w2) AS rfs,\n"
          + "             UTL_MATCH.JARO_WINKLER_SIMILARITY(t2.client_name, :w1) AS rls\n"
          + SUGGEST_FROM
          + "   WHERE t2.legal_first_name IS NOT NULL\n"
          + "     AND SUBSTR(t2.client_name, 1, 1) IN (:i1, :i2)\n"
          + HAS_LOCATION
          + "  ) s\n"
          + ") WHERE score_a > 0 OR score_b > 0\n"
          + " ORDER BY GREATEST(score_a, score_b) DESC, client_name, legal_first_name,"
          + " client_number\n"
          + " FETCH FIRST :limit ROWS ONLY";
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
