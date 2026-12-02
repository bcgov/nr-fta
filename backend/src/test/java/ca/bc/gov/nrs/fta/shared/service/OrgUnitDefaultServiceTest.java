package ca.bc.gov.nrs.fta.shared.service;

import static org.assertj.core.api.Assertions.assertThat;

import ca.bc.gov.nrs.fta.shared.dto.CodeOptionDto;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The default district: the first current district the user's FAM grants are scoped to. */
class OrgUnitDefaultServiceTest {

  private static final CodeOptionDto DCC = new CodeOptionDto("1642", "DCC - Cariboo-Chilcotin");
  private static final CodeOptionDto DKM = new CodeOptionDto("1817", "DKM - Coast Mountains");
  private static final CodeOptionDto DQC = new CodeOptionDto("1906", "DQC - Haida Gwaii");
  private static final List<CodeOptionDto> DISTRICTS = List.of(DCC, DKM, DQC);

  @Test
  void theFirstScopedDistrictByCode() {
    assertThat(OrgUnitDefaultService.firstScopedDistrict(DISTRICTS, List.of("DQC", "DKM")))
        .isEqualTo("1817");
  }

  @Test
  void noScopedDistrictMeansNoDefault() {
    assertThat(OrgUnitDefaultService.firstScopedDistrict(DISTRICTS, List.of())).isNull();
    assertThat(OrgUnitDefaultService.firstScopedDistrict(DISTRICTS, List.of("DXX"))).isNull();
  }
}
