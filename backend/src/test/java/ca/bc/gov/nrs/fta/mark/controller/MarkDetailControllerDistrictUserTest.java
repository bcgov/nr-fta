package ca.bc.gov.nrs.fta.mark.controller;

import static org.assertj.core.api.Assertions.assertThat;

import ca.bc.gov.nrs.fta.security.RoleConstants;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.TestingAuthenticationToken;

/**
 * Who gets the district rules for private marks: the district timber mark role, unless the
 * user also holds a Headquarters-level role, which then wins (the screen shows them as that).
 */
class MarkDetailControllerDistrictUserTest {

  private static boolean district(String... roles) {
    return MarkDetailController.isDistrictUser(new TestingAuthenticationToken("u", "p", roles));
  }

  @Test
  void districtRoleAloneIsDistrict() {
    assertThat(district(RoleConstants.TIMBER_MARK_DISTRICT_AUTHORITY)).isTrue();
  }

  @Test
  void districtWithAHarvestOrViewerRoleIsStillDistrict() {
    assertThat(district(
        RoleConstants.TIMBER_MARK_DISTRICT_AUTHORITY,
        RoleConstants.HARVEST_AUTH_SENIOR_AUTHORITY,
        RoleConstants.VIEWER_AUTHORITY)).isTrue();
  }

  @Test
  void headquartersRoleWinsOverDistrict() {
    assertThat(district(
        RoleConstants.TIMBER_MARK_DISTRICT_AUTHORITY,
        RoleConstants.TIMBER_MARK_HEADQUARTERS_AUTHORITY)).isFalse();
    assertThat(district(
        RoleConstants.TIMBER_MARK_HEADQUARTERS_AUTHORITY,
        RoleConstants.TIMBER_MARK_DISTRICT_AUTHORITY)).isFalse();
  }

  @Test
  void adminWinsOverDistrict() {
    assertThat(district(
        RoleConstants.TIMBER_MARK_DISTRICT_AUTHORITY, RoleConstants.ADMIN_AUTHORITY)).isFalse();
  }

  @Test
  void noDistrictRoleOrNoUserIsNotDistrict() {
    assertThat(district(RoleConstants.TIMBER_MARK_HEADQUARTERS_AUTHORITY)).isFalse();
    assertThat(MarkDetailController.isDistrictUser(null)).isFalse();
  }
}
