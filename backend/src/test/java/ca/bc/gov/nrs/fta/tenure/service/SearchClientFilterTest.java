package ca.bc.gov.nrs.fta.tenure.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;

/**
 * A given client is filtered on outright, not through {@code (:x IS NULL OR …)}: that form makes
 * Oracle plan for a missing client and scan every row (seconds per search on TEST). These fail
 * if the SQL text the swap looks for is reworded.
 */
@DisplayName("Unit Test | search client filters")
class SearchClientFilterTest {

  private static MapSqlParameterSource client(String number, String locn, String name) {
    return new MapSqlParameterSource()
        .addValue("clientNumber", number)
        .addValue("clientLocnCode", locn)
        .addValue("clientName", name);
  }

  @Test
  void cutBlockSearchAppliesAGivenClientOutright() {
    String sql = CutblockSearchService.fromWhere(client("00012345", "00", "SAMPLE"));
    assertThat(sql).doesNotContain(":clientNumber IS NULL")
        .doesNotContain(":clientLocnCode IS NULL")
        .doesNotContain(":clientName IS NULL")
        .contains("ffc.client_number = :clientNumber");
  }

  @Test
  void cutBlockSearchKeepsTheOptionalFormWithoutAClient() {
    String sql = CutblockSearchService.fromWhere(client(null, null, null));
    assertThat(sql).contains("(:clientNumber IS NULL OR cb.forest_file_id IN (")
        .contains("(:clientLocnCode IS NULL OR cb.forest_file_id IN (")
        .contains("(:clientName IS NULL OR cb.forest_file_id IN (");
  }

  @Test
  void harvestingSearchAppliesAGivenClientOutright() {
    assertThat(HarvestingSearchService.fromAndWhere(client("00012345", null, null)))
        .doesNotContain(HarvestingSearchService.CLIENT_NUMBER_FILTER)
        .contains("AND hac_ffc_client.client_number = :clientNumber");
    assertThat(HarvestingSearchService.fromAndWhere(client(null, null, null)))
        .contains(HarvestingSearchService.CLIENT_NUMBER_FILTER);
  }
}
