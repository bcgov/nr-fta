package ca.bc.gov.nrs.fta.range.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Types;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;

@DisplayName("Unit Test | RangeTenureSearchService SQL built from the criteria entered")
class RangeTenureSearchSqlTest {

  private static MapSqlParameterSource none() {
    return new MapSqlParameterSource()
        .addValue("fileClientType", "A")
        .addValue("regionNo", null, Types.NUMERIC)
        .addValue("districtNo", null, Types.NUMERIC)
        .addValue("provisionCriteria", "N");
  }

  @Test
  @DisplayName("no criteria: range file types and the main licensee only, nothing else")
  void noCriteria() {
    String sql = RangeTenureSearchService.fromWhere(none(), false);
    assertThat(sql)
        .contains("(pfu.file_type_code LIKE 'E%' OR pfu.file_type_code LIKE 'H%')")
        .contains("fcl.forest_file_client_type_code = :fileClientType")
        .doesNotContain("\n   AND ")
        .doesNotContain("range_provision")
        .doesNotContain(":clientName");
  }

  @Test
  @DisplayName("the count leaves out the lookups that cannot change it")
  void leanCount() {
    String sql = RangeTenureSearchService.fromWhere(none(), true);
    assertThat(sql)
        .contains("the.tenure_term tt")
        .contains("JOIN the.forest_file_client fcl")
        .doesNotContain("tenure_file_status_code")
        .doesNotContain("org_unit")
        .doesNotContain("file_client_type_code fclt")
        .doesNotContain("v_client_public")
        .doesNotContain("range_tenure");
  }

  @Test
  @DisplayName("only the entered filters are written, with the joins they need")
  void enteredFilters() {
    MapSqlParameterSource p = none()
        .addValue("districtNo", 1814L, Types.NUMERIC)
        .addValue("clientName", "SMITH%")
        .addValue("fileTypeCode", "E01")
        .addValue("provisionYear", "2026")
        .addValue("provisionCriteria", "Y");
    String count = RangeTenureSearchService.fromWhere(p, true);
    assertThat(count)
        .contains("LEFT OUTER JOIN the.range_tenure rt")
        .contains("JOIN the.v_client_public fc")
        .contains("JOIN the.range_provision rp")
        .contains("pfu.file_type_code = :fileTypeCode")
        .contains("rt.admin_forest_district_no = :districtNo")
        .contains("LIKE :clientName")
        .contains("rp.calendar_year = :provisionYear")
        .doesNotContain("LIKE 'E%'")
        .doesNotContain(":zone");
  }
}
