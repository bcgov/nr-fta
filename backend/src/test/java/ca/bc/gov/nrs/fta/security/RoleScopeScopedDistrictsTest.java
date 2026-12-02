package ca.bc.gov.nrs.fta.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

/** Which districts a user's FTA grants are scoped to, for the searches' default district. */
class RoleScopeScopedDistrictsTest {

  @Test
  void anUnscopedFtaRoleMeansEveryDistrict() {
    assertThat(RoleScope.scopedDistricts(List.of("FTA_ADMIN"))).isEmpty();
    assertThat(RoleScope.scopedDistricts(
        List.of("FTA_RANGE_DISTRICT_ADMIN_DISTRICT-DKM", "FTA_VIEWER"))).isEmpty();
  }

  @Test
  void scopedRolesGiveTheirDistrictsInCodeOrder() {
    assertThat(RoleScope.scopedDistricts(List.of(
        "FTA_ADMIN_DISTRICT-DQC", "FTA_RANGE_DISTRICT_ADMIN_DISTRICT-DCC")))
        .contains(List.of("DCC", "DQC"));
  }

  @Test
  void otherApplicationsAndFamBookkeepingRolesAreIgnored() {
    assertThat(RoleScope.scopedDistricts(List.of(
        "FTA_ADMIN_DISTRICT-DKM", "FOM_REVIEWER", "FAM:EXPIRES:2027-01-01:FTA_ADMIN")))
        .contains(List.of("DKM"));
  }

  @Test
  void noFtaRoleOrOnlyNonDistrictScopesGiveNoDistrict() {
    assertThat(RoleScope.scopedDistricts(List.of())).contains(List.of());
    assertThat(RoleScope.scopedDistricts(List.of("FTA_ADMIN_REGION-KOOTENAY_BOUNDARY")))
        .contains(List.of());
  }
}
