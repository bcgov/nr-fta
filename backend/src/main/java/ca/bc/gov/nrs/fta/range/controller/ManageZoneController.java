package ca.bc.gov.nrs.fta.range.controller;

import ca.bc.gov.nrs.fta.range.dto.ManageZoneDto;
import ca.bc.gov.nrs.fta.range.service.ManageZoneService;
import ca.bc.gov.nrs.fta.user.UserDirectoryService;
import ca.bc.gov.nrs.fta.user.UserDirectoryService.UserSearchResult;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Manage Range Zone API — {@code GET /api/fta/admin/range-zones}. Parameters
 * mirror the legacy {@code THE.FTA_631_RANGE_ZONE.mainline} GET inputs. Also the zone contact
 * picker's IDIR search, {@code GET /api/fta/admin/range-zones/contacts}: legacy listed the
 * district's range technicians from WebADE; here any IDIR user may be found by id or name.
 */
@RestController
@RequestMapping("/api/fta/admin/range-zones")
public class ManageZoneController {

  private final ManageZoneService manageZoneService;
  private final UserDirectoryService directory;

  public ManageZoneController(
      ManageZoneService manageZoneService, UserDirectoryService directory) {
    this.manageZoneService = manageZoneService;
    this.directory = directory;
  }

  @GetMapping
  public ResponseEntity<List<ManageZoneDto>> search(
      @RequestParam(required = false) String adminForestDistrictNo,
      @RequestParam(required = false) String rangeZoneCode) {
    return ResponseEntity.ok(manageZoneService.search(adminForestDistrictNo, rangeZoneCode));
  }

  @GetMapping("/contacts")
  public UserSearchResult contacts(
      @RequestParam(required = false) String userId,
      @RequestParam(required = false) String firstName,
      @RequestParam(required = false) String lastName) {
    return directory.search(userId, firstName, lastName);
  }
}
