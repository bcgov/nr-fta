package ca.bc.gov.nrs.fta.shared.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

@DisplayName("Unit Test | MgmtUnitSearchService column sort")
class MgmtUnitSearchServiceSortTest {

  @Test
  @DisplayName("a column sort orders the wrapped rows, with the tie-breaker after it")
  void columnSort() {
    assertThat(pageSql("description,desc"))
        .contains("SELECT * FROM (")
        .contains("ORDER BY description DESC NULLS LAST, mgmt_unit_type_code, mgmt_unit_id");
  }

  @Test
  @DisplayName("no or unknown sort keeps the default order")
  void defaultOrder() {
    assertThat(pageSql(null)).contains("ORDER BY mgmt_unit_type_code, mgmt_unit_id");
    assertThat(pageSql("nope,asc")).contains("ORDER BY mgmt_unit_type_code, mgmt_unit_id");
  }

  @Test
  @DisplayName("lists the management units themselves, of one type or every type (SIL004)")
  void searchesUnits() {
    assertThat(pageSql(null))
        .contains("FROM the.forest_mgmt_unit fmu")
        .contains("fmu.mgmt_unit_type_code = :mgmtUnitTypeCode")
        .contains("fmu.expiry_date")
        .doesNotContain("effective_date");
  }

  @SuppressWarnings("unchecked")
  private static String pageSql(String sort) {
    NamedParameterJdbcTemplate jdbc = mock(NamedParameterJdbcTemplate.class);
    when(jdbc.queryForObject(anyString(), any(MapSqlParameterSource.class), eq(Long.class)))
        .thenReturn(0L);
    new MgmtUnitSearchService(jdbc, null).search(null, 0, 10, sort);
    ArgumentCaptor<String> sql = ArgumentCaptor.forClass(String.class);
    verify(jdbc).query(sql.capture(), any(MapSqlParameterSource.class), any(RowMapper.class));
    return sql.getValue();
  }
}
