package ca.bc.gov.nrs.fta.shared.controller;

import ca.bc.gov.nrs.fta.shared.dto.CodeOptionDto;
import ca.bc.gov.nrs.fta.shared.dto.ManagementUnitDto;
import ca.bc.gov.nrs.fta.shared.service.CodeListService;
import java.util.List;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Code lists for the search-screen dropdowns — {@code GET /api/fta/code-lists/*}.
 *
 * <p>One endpoint per list rather than a single parameterised one, so a caller
 * cannot name an arbitrary table and each list can diverge later (org units
 * already do) without changing the contract.
 */
@RestController
@RequestMapping("/api/fta/code-lists")
public class CodeListController {

  private final CodeListService codeListService;

  public CodeListController(CodeListService codeListService) {
    this.codeListService = codeListService;
  }

  /**
   * Management units for the autocompletes — the list legacy SIL004 showed in its own popup
   * screen. Current units only, unless {@code all=true} (the private mark forms, which
   * legacy let pick any unit).
   */
  @GetMapping("/management-units")
  public ResponseEntity<List<ManagementUnitDto>> managementUnits(
      @RequestParam(defaultValue = "false") boolean all) {
    return ResponseEntity.ok(codeListService.managementUnits(all));
  }

  @GetMapping("/org-units")
  public ResponseEntity<List<CodeOptionDto>> orgUnits(
      @RequestParam(defaultValue = "false") boolean all) {
    return ResponseEntity.ok(all ? codeListService.allOrgUnits() : codeListService.orgUnits());
  }

  @GetMapping("/tenure-search-org-units")
  public ResponseEntity<List<CodeOptionDto>> tenureSearchOrgUnits() {
    return ResponseEntity.ok(codeListService.tenureSearchOrgUnits());
  }

  @GetMapping("/districts")
  public ResponseEntity<List<CodeOptionDto>> districts() {
    return ResponseEntity.ok(codeListService.districts());
  }

  @GetMapping("/district-org-units")
  public ResponseEntity<List<CodeOptionDto>> districtOrgUnits() {
    return ResponseEntity.ok(codeListService.districtOrgUnits());
  }

  @GetMapping("/billing-report-districts")
  public ResponseEntity<List<CodeOptionDto>> billingReportDistricts() {
    return ResponseEntity.ok(codeListService.billingReportDistricts());
  }

  @GetMapping("/tenure-admin-org-units")
  public ResponseEntity<List<CodeOptionDto>> tenureAdminOrgUnits() {
    return ResponseEntity.ok(codeListService.tenureAdminOrgUnits());
  }

  @GetMapping("/regions")
  public ResponseEntity<List<CodeOptionDto>> regions() {
    return ResponseEntity.ok(codeListService.regions());
  }

  /** District number to its default cascade split code. */
  @GetMapping("/district-default-cascades")
  public ResponseEntity<List<CodeOptionDto>> districtDefaultCascades() {
    return ResponseEntity.ok(codeListService.districtDefaultCascades());
  }

  @GetMapping("/marking-methods")
  public ResponseEntity<List<CodeOptionDto>> markingMethods() {
    return ResponseEntity.ok(codeListService.markingMethods());
  }

  @GetMapping("/marking-instruments")
  public ResponseEntity<List<CodeOptionDto>> markingInstruments() {
    return ResponseEntity.ok(codeListService.markingInstruments());
  }

  @GetMapping("/cascade-splits")
  public ResponseEntity<List<CodeOptionDto>> cascadeSplits() {
    return ResponseEntity.ok(codeListService.cascadeSplits());
  }

  @GetMapping("/private-mark-types")
  public ResponseEntity<List<CodeOptionDto>> privateMarkTypes() {
    return ResponseEntity.ok(codeListService.privateMarkTypes());
  }

  @GetMapping("/private-mark-amend-statuses")
  public ResponseEntity<List<CodeOptionDto>> privateMarkAmendStatuses() {
    return ResponseEntity.ok(codeListService.privateMarkAmendStatuses());
  }

  @GetMapping("/range-file-types")
  public ResponseEntity<List<CodeOptionDto>> rangeFileTypes() {
    return ResponseEntity.ok(codeListService.rangeFileTypes());
  }

  /** Range tenure statuses (FTA001R's Status). */
  @GetMapping("/range-tenure-statuses")
  public ResponseEntity<List<CodeOptionDto>> rangeTenureStatuses() {
    return ResponseEntity.ok(codeListService.rangeTenureStatuses());
  }

  @GetMapping("/billing-instructions")
  public ResponseEntity<List<CodeOptionDto>> billingInstructions() {
    return ResponseEntity.ok(codeListService.billingInstructions());
  }

  @GetMapping("/file-types")
  public ResponseEntity<List<CodeOptionDto>> fileTypes() {
    return ResponseEntity.ok(codeListService.fileTypes());
  }

  /** The file types Add New Tenure offers. */
  @GetMapping("/add-new-file-types")
  public ResponseEntity<List<CodeOptionDto>> addNewFileTypes() {
    return ResponseEntity.ok(codeListService.addNewFileTypes());
  }

  @GetMapping("/file-statuses")
  public ResponseEntity<List<CodeOptionDto>> fileStatuses() {
    return ResponseEntity.ok(codeListService.fileStatuses());
  }

  @GetMapping("/file-client-types")
  public ResponseEntity<List<CodeOptionDto>> fileClientTypes() {
    return ResponseEntity.ok(codeListService.fileClientTypes());
  }

  @GetMapping("/file-sources")
  public ResponseEntity<List<CodeOptionDto>> fileSources() {
    return ResponseEntity.ok(codeListService.fileSources());
  }

  @GetMapping("/map-notation-types")
  public ResponseEntity<List<CodeOptionDto>> mapNotationTypes() {
    return ResponseEntity.ok(codeListService.mapNotationTypes());
  }

  @GetMapping("/range-unit-statuses")
  public ResponseEntity<List<CodeOptionDto>> rangeUnitStatuses() {
    return ResponseEntity.ok(codeListService.rangeUnitStatuses());
  }

  /**
   * Range zones, optionally narrowed to one district. The only code list that
   * takes a filter — the range tenure screen reloads it when the org unit
   * changes.
   */
  @GetMapping("/range-zones")
  public ResponseEntity<List<CodeOptionDto>> rangeZones(
      @RequestParam(required = false) String adminDistrictNo) {
    return ResponseEntity.ok(codeListService.rangeZones(adminDistrictNo));
  }

  @GetMapping("/land-districts")
  public ResponseEntity<List<CodeOptionDto>> landDistricts() {
    return ResponseEntity.ok(codeListService.landDistricts());
  }

  @GetMapping("/primary-ids")
  public ResponseEntity<List<CodeOptionDto>> primaryIds() {
    return ResponseEntity.ok(codeListService.primaryIds());
  }

  @GetMapping("/salvage-types")
  public ResponseEntity<List<CodeOptionDto>> salvageTypes() {
    return ResponseEntity.ok(codeListService.salvageTypes());
  }

  @GetMapping("/quota-types")
  public ResponseEntity<List<CodeOptionDto>> quotaTypes() {
    return ResponseEntity.ok(codeListService.quotaTypes());
  }

  @GetMapping("/crown-lands-regions")
  public ResponseEntity<List<CodeOptionDto>> crownLandsRegions() {
    return ResponseEntity.ok(codeListService.crownLandsRegions());
  }

  @GetMapping("/harvest-auth-statuses")
  public ResponseEntity<List<CodeOptionDto>> harvestAuthStatuses() {
    return ResponseEntity.ok(codeListService.harvestAuthStatuses());
  }

  @GetMapping("/block-statuses")
  public ResponseEntity<List<CodeOptionDto>> blockStatuses() {
    return ResponseEntity.ok(codeListService.blockStatuses());
  }

  @GetMapping("/private-mark-statuses")
  public ResponseEntity<List<CodeOptionDto>> privateMarkStatuses() {
    return ResponseEntity.ok(codeListService.privateMarkStatuses());
  }

  @GetMapping("/licence-to-cut-codes")
  public ResponseEntity<List<CodeOptionDto>> licenceToCutCodes() {
    return ResponseEntity.ok(codeListService.licenceToCutCodes());
  }

  /** Each district's region (district ORG_UNIT_NO to region ORG_UNIT_NO). */
  @GetMapping("/district-regions")
  public ResponseEntity<Map<String, String>> districtRegions() {
    return ResponseEntity.ok(codeListService.districtRegions());
  }

  @GetMapping("/harvest-auth-client-types")
  public ResponseEntity<List<CodeOptionDto>> harvestAuthClientTypes() {
    return ResponseEntity.ok(codeListService.harvestAuthClientTypes());
  }


}
