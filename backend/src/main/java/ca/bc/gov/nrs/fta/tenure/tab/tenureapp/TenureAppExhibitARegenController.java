package ca.bc.gov.nrs.fta.tenure.tab.tenureapp;

import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.TenureAppDocumentDtos.TenureAppExhibitAUploadResult;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.TenureAppExhibitARegenDtos.TenureAppExhibitARegenOptions;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.TenureAppExhibitARegenDtos.TenureAppExhibitARegenRequest;
import ca.bc.gov.nrs.fta.util.JwtPrincipalUtil;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Regenerate Exhibit A (legacy FTA306), on the tenure "Tenure application" tab's rows:
 *
 * <ul>
 *   <li>{@code GET .../tenure-applications/{tenureAppId}/exhibit-a/regenerate} — the popup's
 *       Map Size, Orientation and Scale lists and their defaults;
 *   <li>{@code POST .../exhibit-a/regenerate} — the request (FTA_ADMIN and
 *       FTA_HARVEST_AUTH_SENIOR_ADMIN, as Upload; see ApiAuthorizationCustomizer).
 * </ul>
 */
@RestController
@RequestMapping("/api/fta/tenures/{forestFileId}/tenure-applications/{tenureAppId}")
public class TenureAppExhibitARegenController {

  private final TenureAppExhibitARegenService service;

  public TenureAppExhibitARegenController(TenureAppExhibitARegenService service) {
    this.service = service;
  }

  @GetMapping("/exhibit-a/regenerate")
  public TenureAppExhibitARegenOptions options(
      @PathVariable String forestFileId, @PathVariable long tenureAppId) {
    return service.options(forestFileId, tenureAppId);
  }

  @PostMapping("/exhibit-a/regenerate")
  public TenureAppExhibitAUploadResult regenerate(
      @PathVariable String forestFileId,
      @PathVariable long tenureAppId,
      @RequestBody(required = false) TenureAppExhibitARegenRequest request,
      JwtAuthenticationToken principal) {
    return service.regenerate(
        forestFileId, tenureAppId, request, JwtPrincipalUtil.getAuditUserId(principal));
  }
}
