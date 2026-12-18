package ca.bc.gov.nrs.fta.shared.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ca.bc.gov.nrs.fta.shared.dto.ClientSearchDto;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

@DisplayName("Unit Test | ClientSearchService suggest")
class ClientSearchServiceSuggestTest {

  private final NamedParameterJdbcTemplate jdbc = mock(NamedParameterJdbcTemplate.class);
  private final ClientSearchService service = new ClientSearchService(jdbc, null);

  private static ClientSearchDto client(String number, String name) {
    return new ClientSearchDto(number, null, number, name, null, null, null, null, null, "ACT");
  }

  @SuppressWarnings("unchecked")
  private void wordsReturn(List<ClientSearchDto> rows) {
    when(jdbc.query(argThat((String sql) -> !sql.contains("UTL_MATCH")),
        any(MapSqlParameterSource.class), any(RowMapper.class))).thenReturn((List) rows);
  }

  @SuppressWarnings("unchecked")
  private void spellingReturns(List<ClientSearchDto> rows) {
    when(jdbc.query(contains("UTL_MATCH"), any(MapSqlParameterSource.class),
        any(RowMapper.class))).thenReturn((List) rows);
  }

  @Test
  @DisplayName("typed words split on spaces and commas, upper-case kept, wildcards dropped")
  void words() {
    assertThat(ClientSearchService.suggestWords("MCLEOD, MARGARET")).containsExactly(
        "MCLEOD", "MARGARET");
    assertThat(ClientSearchService.suggestWords("  MARGARET   A  MCLEOD ")).containsExactly(
        "MARGARET", "A", "MCLEOD");
    assertThat(ClientSearchService.suggestWords("AB%C _ D\\")).containsExactly("ABC", "D");
    assertThat(ClientSearchService.suggestWords("A B C D E F")).hasSize(
        ClientSearchService.MAX_WORDS);
  }

  @Test
  @DisplayName("each word must appear in the surname/company, first or middle name")
  void wordsSql() {
    String sql = ClientSearchService.wordsSql(2);
    assertThat(sql)
        .contains("t2.client_name LIKE '%' || :w0 || '%'")
        .contains("t2.legal_first_name LIKE '%' || :w1 || '%'")
        .contains("t2.legal_middle_name LIKE '%' || :w1 || '%'")
        .contains("EXISTS (SELECT 1 FROM the.client_location");
  }

  @Test
  @DisplayName("the spelling pass scores first and last name in both orders, with minimums")
  void spellingSql() {
    String sql = ClientSearchService.spelledLikeSql();
    assertThat(sql)
        .contains("JARO_WINKLER_SIMILARITY(t2.legal_first_name, :w1) AS fs")
        .contains("JARO_WINKLER_SIMILARITY(t2.client_name, :w2) AS ls")
        .contains("JARO_WINKLER_SIMILARITY(t2.legal_first_name, :w2) AS rfs")
        .contains("JARO_WINKLER_SIMILARITY(t2.client_name, :w1) AS rls")
        .contains("fs >= " + ClientSearchService.FIRST_NAME_MIN + " AND ls >= "
            + ClientSearchService.SURNAME_MIN)
        .contains("t2.legal_first_name IS NOT NULL")
        .contains("SUBSTR(t2.client_name, 1, 1) IN (:i1, :i2)")
        .contains("SELECT t2.client_number");
  }

  @Test
  @DisplayName("all digits is a client number search, with no name passes")
  @SuppressWarnings("unchecked")
  void number() {
    service.suggest("0012", 10);
    ArgumentCaptor<String> sql = ArgumentCaptor.forClass(String.class);
    verify(jdbc).query(sql.capture(), any(MapSqlParameterSource.class), any(RowMapper.class));
    assertThat(sql.getValue()).contains("t2.client_number LIKE '%' || :typed || '%'")
        .doesNotContain("UTL_MATCH");
  }

  @Test
  @DisplayName("one word: the words pass only")
  @SuppressWarnings("unchecked")
  void oneWord() {
    wordsReturn(List.of());
    service.suggest("mcleod", 10);
    verify(jdbc, times(1)).query(any(String.class), any(MapSqlParameterSource.class),
        any(RowMapper.class));
    verify(jdbc, never()).query(contains("UTL_MATCH"), any(MapSqlParameterSource.class),
        any(RowMapper.class));
  }

  @Test
  @DisplayName("a full name with room left adds spelled-alike people after the word matches")
  void fullNameAddsSpelledAlike() {
    wordsReturn(List.of(client("1", "MCLEOD, MARGARET")));
    spellingReturns(List.of(client("1", "MCLEOD, MARGARET"), client("2", "MCLEOD, MARGUERITE"),
        client("3", "MACLEOD, MARGARET")));

    List<ClientSearchDto> found = service.suggest("margarite mcload", 10);

    assertThat(found).extracting(ClientSearchDto::clientNumber).containsExactly("1", "2", "3");
  }

  @Test
  @DisplayName("the spelling pass gets the first and last typed words and their initials")
  @SuppressWarnings("unchecked")
  void spellingParams() {
    wordsReturn(List.of());
    spellingReturns(List.of());
    service.suggest("margarite a mcload", 10);
    ArgumentCaptor<MapSqlParameterSource> p = ArgumentCaptor.forClass(MapSqlParameterSource.class);
    verify(jdbc).query(contains("UTL_MATCH"), p.capture(), any(RowMapper.class));
    assertThat(p.getValue().getValue("w1")).isEqualTo("MARGARITE");
    assertThat(p.getValue().getValue("w2")).isEqualTo("MCLOAD");
    assertThat(p.getValue().getValue("i1")).isEqualTo("M");
    assertThat(p.getValue().getValue("i2")).isEqualTo("M");
  }

  @Test
  @DisplayName("the limit caps the combined list, and a full first pass skips the second")
  @SuppressWarnings("unchecked")
  void limit() {
    wordsReturn(List.of(client("1", "A")));
    spellingReturns(List.of(client("2", "B"), client("3", "C")));
    assertThat(service.suggest("jon smyth", 2)).hasSize(2);

    NamedParameterJdbcTemplate full = mock(NamedParameterJdbcTemplate.class);
    when(full.query(any(String.class), any(MapSqlParameterSource.class), any(RowMapper.class)))
        .thenReturn((List) List.of(client("1", "A"), client("2", "B")));
    new ClientSearchService(full, null).suggest("jon smyth", 2);
    verify(full, never()).query(contains("UTL_MATCH"), any(MapSqlParameterSource.class),
        any(RowMapper.class));
  }

  @Test
  @DisplayName("a failing spelling pass (no UTL_MATCH) leaves the word matches")
  @SuppressWarnings("unchecked")
  void spellingFailure() {
    wordsReturn(List.of(client("1", "MCLEOD, MARGARET")));
    when(jdbc.query(contains("UTL_MATCH"), any(MapSqlParameterSource.class),
        any(RowMapper.class))).thenThrow(new DataAccessResourceFailureException("ORA-00904"));

    assertThat(service.suggest("margaret mcleod", 10)).extracting(ClientSearchDto::clientNumber)
        .containsExactly("1");
  }
}
