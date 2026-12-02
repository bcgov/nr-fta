package ca.bc.gov.nrs.fta.shared.controller;

import ca.bc.gov.nrs.fta.shared.dto.UserOrgUnitDefaultDto;
import ca.bc.gov.nrs.fta.shared.service.OrgUnitDefaultService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * {@code GET /api/fta/org-unit-default} — the district the signed-in user's search and admin
 * screens start at; see {@link OrgUnitDefaultService}. Open to every role that reads FTA.
 */
@RestController
public class OrgUnitDefaultController {

  private final OrgUnitDefaultService service;

  public OrgUnitDefaultController(OrgUnitDefaultService service) {
    this.service = service;
  }

  @GetMapping("/api/fta/org-unit-default")
  public ResponseEntity<UserOrgUnitDefaultDto> userDefault() {
    return ResponseEntity.ok(service.userDefault());
  }
}
