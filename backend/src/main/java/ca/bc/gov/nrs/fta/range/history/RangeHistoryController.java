package ca.bc.gov.nrs.fta.range.history;

import ca.bc.gov.nrs.fta.range.history.RangeHistoryDtos.HistoryDto;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Range tenure History tab — {@code GET /api/fta/range-tenures/{forestFileId}/history}. Open to
 * whoever reads range tenures (ApiAuthorizationCustomizer's range read rule).
 */
@RestController
@RequestMapping("/api/fta/range-tenures")
public class RangeHistoryController {

  private final RangeHistoryService service;

  public RangeHistoryController(RangeHistoryService service) {
    this.service = service;
  }

  @GetMapping("/{forestFileId}/history")
  public HistoryDto history(@PathVariable String forestFileId) {
    return service.history(forestFileId);
  }
}
