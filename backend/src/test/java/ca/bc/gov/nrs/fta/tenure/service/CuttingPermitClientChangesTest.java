package ca.bc.gov.nrs.fta.tenure.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ca.bc.gov.nrs.fta.security.RoleConstants;
import ca.bc.gov.nrs.fta.shared.dto.CodeOptionDto;
import ca.bc.gov.nrs.fta.shared.service.CodeListService;
import ca.bc.gov.nrs.fta.tenure.dto.CuttingPermitDetailDto;
import ca.bc.gov.nrs.fta.tenure.dto.CuttingPermitRules;
import ca.bc.gov.nrs.fta.tenure.dto.CuttingPermitWriteDtos.PermitPostponementRequest;
import ca.bc.gov.nrs.fta.tenure.dto.CuttingPermitWriteDtos.PermitPostponementRow;
import ca.bc.gov.nrs.fta.tenure.dto.CuttingPermitWriteDtos.PermitSaveRequest;
import ca.bc.gov.nrs.fta.tenure.dto.CuttingPermitWriteDtos.PermitWriteResult;
import java.lang.reflect.RecordComponent;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.web.server.ResponseStatusException;

/** Client changes #34 (cruise based → no waste assessment), #35 (district) and #39 (postponing). */
@DisplayName("Unit Test | CuttingPermitWriteService client changes #34 #35 #39")
class CuttingPermitClientChangesTest {

  private static final long HVA = 42L;
  private static final LocalDate ISSUED = LocalDate.of(2020, 1, 1);

  private final CuttingPermitDetailService read = mock(CuttingPermitDetailService.class);
  private final CuttingPermitDetailLegacy legacy = mock(CuttingPermitDetailLegacy.class);
  private final NamedParameterJdbcTemplate jdbc = mock(NamedParameterJdbcTemplate.class);
  private final CodeListService codeLists = mock(CodeListService.class);
  private final CuttingPermitWriteService service =
      new CuttingPermitWriteService(read, legacy, jdbc, codeLists);

  private static Authentication as(String role) {
    return new TestingAuthenticationToken("u", "p", role);
  }

  private static final Authentication ADMIN = as(RoleConstants.ADMIN_AUTHORITY);
  private static final Authentication SENIOR = as(RoleConstants.HARVEST_AUTH_SENIOR_AUTHORITY);

  /** A permit with the caller's rules, as the read service would serve it. */
  private static CuttingPermitDetailDto permit(
      String status, String cruiseBased, Authentication caller, boolean rescinded) {
    boolean admin = caller == ADMIN;
    CuttingPermitRules rules = CuttingPermitRules.of(new CuttingPermitRules.Facts(
        "A01", status, false, ISSUED, null, false, false, rescinded, true, true, admin));
    Map<String, Object> f = new HashMap<>();
    f.put("hvaSkey", HVA);
    f.put("forestFileId", "A12345");
    f.put("cuttingPermitId", "7");
    f.put("fileTypeCode", "A01");
    f.put("statusCode", status);
    f.put("issueDate", ISSUED);
    f.put("forestDistrict", "1");
    f.put("cruiseBasedInd", cruiseBased);
    f.put("revisionCount", 3L);
    f.put("rules", rules);
    return build(CuttingPermitDetailDto.class, f);
  }

  private static PermitSaveRequest save(Map<String, Object> fields) {
    Map<String, Object> f = new HashMap<>(Map.of("revisionCount", 3L, "statusCode", "HI"));
    f.putAll(fields);
    return build(PermitSaveRequest.class, f);
  }

  private static <T extends Record> T build(Class<T> type, Map<String, Object> fields) {
    try {
      RecordComponent[] parts = type.getRecordComponents();
      Object[] args = Arrays.stream(parts).map(p -> {
        Object v = fields.get(p.getName());
        return v == null && p.getType() == boolean.class ? Boolean.FALSE : v;
      }).toArray();
      return type.getDeclaredConstructor(
          Arrays.stream(parts).map(RecordComponent::getType).toArray(Class[]::new))
          .newInstance(args);
    } catch (ReflectiveOperationException e) {
      throw new IllegalStateException(e);
    }
  }

  private void given(CuttingPermitDetailDto p, Authentication caller) {
    when(read.findByHvaSkey(HVA, caller)).thenReturn(Optional.of(p));
    when(read.postponements(HVA)).thenReturn(List.of());
    when(legacy.mainline(any())).thenReturn(new HashMap<>());
    when(codeLists.districtOrgUnits()).thenReturn(List.of(
        new CodeOptionDto("1", "DCR - Campbell River"), new CodeOptionDto("2", "DCK - Chilliwack")));
  }

  @SuppressWarnings("unchecked")
  private List<Map<String, String>> mainlineCalls() {
    ArgumentCaptor<Map<String, String>> calls = ArgumentCaptor.forClass(Map.class);
    verify(legacy, org.mockito.Mockito.atLeastOnce()).mainline(calls.capture());
    return calls.getAllValues();
  }

  // #34 — Cruise Based

  @Test
  void turningCruiseBasedOnSetsOpenUnassessedBlocksToNoWasteAssessment() {
    given(permit("HI", "N", SENIOR, false), SENIOR);
    when(jdbc.update(eq(CuttingPermitWriteService.WASTE_NOT_REQUIRED_SQL),
        any(MapSqlParameterSource.class))).thenReturn(2);

    PermitWriteResult r = service.save(HVA, save(Map.of("cruiseBasedInd", "Y")), SENIOR, "IDIR\\U");

    ArgumentCaptor<MapSqlParameterSource> p = ArgumentCaptor.forClass(MapSqlParameterSource.class);
    verify(jdbc).update(eq(CuttingPermitWriteService.WASTE_NOT_REQUIRED_SQL), p.capture());
    assertThat(p.getValue().getValue("hvaSkey")).isEqualTo(HVA);
    assertThat(p.getValue().getValue("userId")).isEqualTo("IDIR\\U");
    assertThat(p.getValue().getValue("closed"))
        .isEqualTo(CuttingPermitWriteService.CLOSED_BLOCK_STATUSES);
    assertThat(r.warnings()).containsExactly(
        "Waste Assessment Required was set to No on 2 cut blocks of this cruise-based permit.");
  }

  @Test
  void cruiseBasedLeftOnOrTurnedOffTouchesNoBlock() {
    given(permit("HI", "Y", SENIOR, false), SENIOR);
    service.save(HVA, save(Map.of("cruiseBasedInd", "Y")), SENIOR, "U");
    service.save(HVA, save(Map.of("cruiseBasedInd", "N")), SENIOR, "U");
    verify(jdbc, never()).update(eq(CuttingPermitWriteService.WASTE_NOT_REQUIRED_SQL),
        any(MapSqlParameterSource.class));
    assertThat(CuttingPermitWriteService.cruiseBasedTurnedOn(null, "Y")).isTrue();
    assertThat(CuttingPermitWriteService.cruiseBasedTurnedOn("N", "Y")).isTrue();
    assertThat(CuttingPermitWriteService.cruiseBasedTurnedOn("Y", "Y")).isFalse();
    assertThat(CuttingPermitWriteService.cruiseBasedTurnedOn("Y", "N")).isFalse();
    assertThat(CuttingPermitWriteService.cruiseBasedTurnedOn("N", null)).isFalse();
  }

  @Test
  void noMessageWhenNoBlockChanged() {
    given(permit("HI", "N", SENIOR, false), SENIOR);
    PermitWriteResult r = service.save(HVA, save(Map.of("cruiseBasedInd", "Y")), SENIOR, "U");
    assertThat(r.warnings()).isEmpty();
    assertThat(CuttingPermitWriteService.wasteNotRequiredMessage(1))
        .isEqualTo("Waste Assessment Required was set to No on 1 cut block of this cruise-based"
            + " permit.");
  }

  @Test
  void wasteUpdateSkipsAssessedClosedAndAlreadyNoBlocks() {
    String sql = CuttingPermitWriteService.WASTE_NOT_REQUIRED_SQL;
    assertThat(sql).contains("cb.hva_skey = :hvaSkey")
        .contains("NVL(cb.is_waste_assessment_required, 'U') <> 'N'")
        .contains("cb.block_status_st NOT IN (:closed)")
        .contains("NOT EXISTS")
        .contains("the.waste_assessment_area")
        .contains("cb.update_userid = :userId");
    assertThat(CuttingPermitWriteService.CLOSED_BLOCK_STATUSES)
        .contains("LC", "S", "HX", "HRS", "EE")
        .doesNotContain("PP", "HB", "HS", "AP");
  }

  // #35 — District

  @Test
  void anAdministratorChangesTheDistrictAfterThePackageSaves() {
    given(permit("HI", "N", ADMIN, false), ADMIN);
    when(jdbc.update(eq(CuttingPermitWriteService.DISTRICT_SQL), any(MapSqlParameterSource.class)))
        .thenReturn(1);

    service.save(HVA, save(Map.of("forestDistrict", "2")), ADMIN, "IDIR\\ADMIN");

    ArgumentCaptor<MapSqlParameterSource> p = ArgumentCaptor.forClass(MapSqlParameterSource.class);
    verify(jdbc).update(eq(CuttingPermitWriteService.DISTRICT_SQL), p.capture());
    assertThat(p.getValue().getValue("district")).isEqualTo(2L);
    assertThat(p.getValue().getValue("userId")).isEqualTo("IDIR\\ADMIN");
    assertThat(p.getValue().getValue("hvaSkey")).isEqualTo(HVA);
    assertThat(mainlineCalls()).anySatisfy(call -> {
      assertThat(call.get("p_action")).isEqualTo("SAVE");
      assertThat(call.get("p_forest_district_no")).isEqualTo("2");
    });
    assertThat(CuttingPermitWriteService.DISTRICT_SQL)
        .contains("update_userid = :userId").contains("update_timestamp = SYSDATE");
  }

  @Test
  void theSameDistrictOrNoneIsNoChange() {
    given(permit("HI", "N", SENIOR, false), SENIOR);
    service.save(HVA, save(Map.of("forestDistrict", "1")), SENIOR, "U");
    service.save(HVA, save(Map.of()), SENIOR, "U");
    verify(jdbc, never()).update(eq(CuttingPermitWriteService.DISTRICT_SQL),
        any(MapSqlParameterSource.class));
  }

  @Test
  void onlyAnAdministratorChangesTheDistrict() {
    given(permit("HI", "N", SENIOR, false), SENIOR);
    assertThatThrownBy(() -> service.save(HVA, save(Map.of("forestDistrict", "2")), SENIOR, "U"))
        .isInstanceOf(ResponseStatusException.class)
        .hasMessageContaining("may not change the district");
    verify(legacy, never()).mainline(org.mockito.ArgumentMatchers.argThat(
        m -> "SAVE".equals(m.get("p_action"))));
  }

  @Test
  void theDistrictMustBeOneFta902Lists() {
    given(permit("HI", "N", ADMIN, false), ADMIN);
    assertThatThrownBy(() -> service.save(HVA, save(Map.of("forestDistrict", "99")), ADMIN, "U"))
        .hasMessageContaining(CuttingPermitWriteService.MSG_DISTRICT_INVALID);
    verify(jdbc, never()).update(anyString(), any(MapSqlParameterSource.class));
  }

  @Test
  void aLostDistrictUpdateIsAConflict() {
    given(permit("HI", "N", ADMIN, false), ADMIN);
    when(jdbc.update(eq(CuttingPermitWriteService.DISTRICT_SQL), any(MapSqlParameterSource.class)))
        .thenReturn(0);
    assertThatThrownBy(() -> service.save(HVA, save(Map.of("forestDistrict", "2")), ADMIN, "U"))
        .hasMessageContaining("changed by someone else");
  }

  // #39 — postponements and HI to HP

  @Test
  void anAdministratorMaySaveHiToHp() {
    given(permit("HI", "N", ADMIN, true), ADMIN);
    service.save(HVA, save(Map.of("statusCode", "HP")), ADMIN, "U");
    assertThat(mainlineCalls()).anySatisfy(
        call -> assertThat(call.get("p_mark_status_st")).isEqualTo("HP"));
  }

  @Test
  void aSeniorUserStillMayNotSaveHiToHp() {
    given(permit("HI", "N", SENIOR, false), SENIOR);
    assertThatThrownBy(() -> service.save(HVA, save(Map.of("statusCode", "HP")), SENIOR, "U"))
        .hasMessageContaining(CuttingPermitRules.MSG_HP_NOT_CREATED);
  }

  @Test
  void anAdministratorPostponesAgainAfterARescind() {
    given(permit("HI", "N", ADMIN, true), ADMIN);
    service.addPostponement(HVA, new PermitPostponementRequest(
        3L, "2026-01-01", "2026-12-31", null, null, "N"), ADMIN, "U");
    assertThat(mainlineCalls()).anySatisfy(
        call -> assertThat(call.get("p_action")).isEqualTo("POSTPONE"));
  }

  @Test
  void aSeniorUserMayNotPostponeAfterARescind() {
    given(permit("HI", "N", SENIOR, true), SENIOR);
    when(read.postponements(HVA)).thenReturn(List.of(new PermitPostponementRow(
        9L, ISSUED, ISSUED.plusYears(1), "Y", null, 0, 1)));
    assertThatThrownBy(() -> service.addPostponement(HVA, new PermitPostponementRequest(
        3L, "2026-01-01", "2026-12-31", null, null, "N"), SENIOR, "U"))
        .hasMessageContaining(CuttingPermitRules.MSG_HP_RESCINDED);
  }

  @Test
  void anAdministratorsUpdateOfARescindedPostponementIsSentAsHp() {
    given(permit("HI", "N", ADMIN, true), ADMIN);
    when(read.postponements(HVA)).thenReturn(List.of(new PermitPostponementRow(
        9L, ISSUED, ISSUED.plusYears(1), "Y", null, 0, 1)));

    service.updatePostponement(HVA, 9L, new PermitPostponementRequest(
        3L, "2020-01-01", "2021-06-30", null, null, "N"), ADMIN, "U");

    assertThat(mainlineCalls()).anySatisfy(call -> {
      assertThat(call.get("p_action")).isEqualTo("POSTPONE_UPDATE");
      assertThat(call.get("p_mark_status_st")).isEqualTo("HP");
      assertThat(call.get("p_cpp_rescinded")).isEqualTo("N");
      assertThat(call.get("p_cpp_postponement_id")).isEqualTo("9");
    });
  }

  @Test
  void postponeUpdateStatusIsHpOnlyForAnAdministratorOnAnHiPermit() {
    assertThat(CuttingPermitWriteService.postponeUpdateStatus("HI", true)).isEqualTo("HP");
    assertThat(CuttingPermitWriteService.postponeUpdateStatus("HP", true)).isNull();
    assertThat(CuttingPermitWriteService.postponeUpdateStatus("HC", true)).isNull();
    assertThat(CuttingPermitWriteService.postponeUpdateStatus("HI", false)).isNull();
  }

  @Test
  void aSeniorUserCannotUpdatePostponementsOfAnHiPermit() {
    given(permit("HI", "N", SENIOR, true), SENIOR);
    assertThatThrownBy(() -> service.updatePostponement(HVA, 9L, new PermitPostponementRequest(
        3L, "2020-01-01", "2021-06-30", null, null, "N"), SENIOR, "U"))
        .isInstanceOf(ResponseStatusException.class);
    verify(legacy, never()).mainline(any());
    verify(jdbc, never()).update(anyString(), any(MapSqlParameterSource.class));
    verify(read, never()).postponements(anyLong());
  }
}
