package ca.bc.gov.nrs.fta.shared.service;

import ca.bc.gov.nrs.fta.security.LoggedUserHelper;
import ca.bc.gov.nrs.fta.shared.dto.CodeOptionDto;
import ca.bc.gov.nrs.fta.shared.dto.UserOrgUnitDefaultDto;
import java.util.List;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The district the search and admin screens start their District field at.
 *
 * <p>Decided by the user's FAM grants alone: the first (by code) current district their FTA roles
 * are scoped to, or none — "all districts" — when any FTA role is unscoped. Legacy read a saved
 * per-user default ({@code SIL_99_USER_ORG_DEFAULT}, set on its Org Unit Maintenance screen);
 * that table and screen are deliberately not used.
 */
@Service
public class OrgUnitDefaultService {

  private static final String ORG_UNIT_SQL =
      """
      SELECT org_unit_code, org_level_code, TO_CHAR(rollup_region_no) AS rollup_region_no
        FROM the.org_unit
       WHERE org_unit_no = TO_NUMBER(:orgUnitNo)
      """;

  private final CodeListService codeLists;
  private final LoggedUserHelper auth;
  private final NamedParameterJdbcTemplate jdbc;

  public OrgUnitDefaultService(
      CodeListService codeLists, LoggedUserHelper auth, NamedParameterJdbcTemplate jdbc) {
    this.codeLists = codeLists;
    this.auth = auth;
    this.jdbc = jdbc;
  }

  /** The signed-in user's default district, or {@link UserOrgUnitDefaultDto#NONE}. */
  @Transactional(readOnly = true)
  public UserOrgUnitDefaultDto userDefault() {
    String orgUnitNo = firstScopedDistrict(
        codeLists.districts(), auth.scopedDistricts().orElse(List.of()));
    if (orgUnitNo == null || !orgUnitNo.matches("\\d{1,10}")) {
      return UserOrgUnitDefaultDto.NONE;
    }
    List<UserOrgUnitDefaultDto> rows = jdbc.query(ORG_UNIT_SQL,
        new MapSqlParameterSource("orgUnitNo", orgUnitNo),
        (rs, n) -> new UserOrgUnitDefaultDto(orgUnitNo, rs.getString("org_unit_code"),
            rs.getString("org_level_code"), rs.getString("rollup_region_no")));
    return rows.isEmpty() ? UserOrgUnitDefaultDto.NONE : rows.get(0);
  }

  /**
   * The ORG_UNIT_NO of the first of {@code districts} (in their code order) whose code is one of
   * {@code scoped}; null when none is.
   *
   * @param districts every current district, as {@code CodeListService.districts()}: code is the
   *                  ORG_UNIT_NO, description "ORG_UNIT_CODE - name"
   * @param scoped    the district ORG_UNIT_CODEs the user's FAM grants are scoped to
   */
  static String firstScopedDistrict(List<CodeOptionDto> districts, List<String> scoped) {
    for (CodeOptionDto d : districts) {
      if (scoped.contains(codeOf(d))) {
        return d.code();
      }
    }
    return null;
  }

  /** The ORG_UNIT_CODE of a district option, from its "CODE - name" description. */
  private static String codeOf(CodeOptionDto o) {
    String d = o.description() == null ? "" : o.description();
    int i = d.indexOf(" - ");
    return i < 0 ? d.trim() : d.substring(0, i).trim();
  }
}
