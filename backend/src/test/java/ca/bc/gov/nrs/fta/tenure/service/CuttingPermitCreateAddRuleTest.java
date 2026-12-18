package ca.bc.gov.nrs.fta.tenure.service;

import static ca.bc.gov.nrs.fta.tenure.service.CuttingPermitCreateService.ADD_ONLY_A11_OR_SSS;
import static ca.bc.gov.nrs.fta.tenure.service.CuttingPermitCreateService.HAS_SPATIAL;
import static ca.bc.gov.nrs.fta.tenure.service.CuttingPermitCreateService.addProblems;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * Which cutting permits may be added by hand: an A11's, or small scale salvage (SSS) with no
 * spatial data.
 */
class CuttingPermitCreateAddRuleTest {

  @Test
  void a11NeedsNoSalvageTypeOrSpatialCheck() {
    assertThat(addProblems("A11", null, true)).isEmpty();
    assertThat(addProblems("A11", "SSS", false)).isEmpty();
  }

  @Test
  void sssWithNoSpatialMayBeAdded() {
    assertThat(addProblems("A01", "SSS", false)).isEmpty();
    assertThat(addProblems("A31", "SSS", false)).isEmpty();
  }

  @Test
  void otherSalvageTypesAreRefused() {
    assertThat(addProblems("A01", null, false)).containsExactly(ADD_ONLY_A11_OR_SSS);
    assertThat(addProblems("A41", "NSS", false)).containsExactly(ADD_ONLY_A11_OR_SSS);
  }

  @Test
  void sssWithSpatialIsRefused() {
    assertThat(addProblems("A01", "SSS", true)).containsExactly(HAS_SPATIAL);
  }
}
