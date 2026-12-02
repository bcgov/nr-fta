package ca.bc.gov.nrs.fta.shared.controller;

import ca.bc.gov.nrs.fta.shared.csv.CsvExport;
import ca.bc.gov.nrs.fta.shared.dto.CodeOptionDto;
import ca.bc.gov.nrs.fta.shared.dto.MgmtUnitSearchDto;
import ca.bc.gov.nrs.fta.shared.dto.PagedResponse;
import ca.bc.gov.nrs.fta.shared.service.MgmtUnitSearchService;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

/**
 * Management Unit Search API (legacy SIL004) — {@code GET /api/fta/management-units}: the
 * management units of one type, or of every type; see {@link MgmtUnitSearchService}.
 */
@RestController
@RequestMapping("/api/fta/management-units")
public class MgmtUnitSearchController {

  /** Rows per page when the caller does not say; matches the frontend default. */
  private static final int DEFAULT_PAGE_SIZE = 10;

  /** Upper bound on page size so a hand-built request cannot ask for the world. */
  private static final int MAX_PAGE_SIZE = 100;

  private final MgmtUnitSearchService mgmtUnitSearchService;

  public MgmtUnitSearchController(MgmtUnitSearchService mgmtUnitSearchService) {
    this.mgmtUnitSearchService = mgmtUnitSearchService;
  }

  @GetMapping
  public ResponseEntity<PagedResponse<MgmtUnitSearchDto>> search(
      @RequestParam(required = false) String mgmtUnitTypeCode,
      @RequestParam(required = false) String sort,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "" + DEFAULT_PAGE_SIZE) int size) {
    int safePage = Math.max(page, 0);
    int safeSize = size <= 0 ? DEFAULT_PAGE_SIZE : Math.min(size, MAX_PAGE_SIZE);
    return ResponseEntity.ok(
        mgmtUnitSearchService.search(mgmtUnitTypeCode, safePage, safeSize, sort));
  }

  /** {@code GET /api/fta/management-units/types} — the Management Unit Type list. */
  @GetMapping("/types")
  public ResponseEntity<List<CodeOptionDto>> types() {
    return ResponseEntity.ok(mgmtUnitSearchService.types());
  }

  /**
   * Every matching unit as a CSV download — the same criterion as the search, with no paging,
   * streamed as the rows arrive.
   */
  @GetMapping("/export")
  public ResponseEntity<StreamingResponseBody> exportCsv(
      @RequestParam(required = false) String mgmtUnitTypeCode,
      @RequestParam(required = false) String sort) {
    return CsvExport.response(
        "management-units",
        csv -> mgmtUnitSearchService.exportCsv(mgmtUnitTypeCode, sort, csv));
  }
}
