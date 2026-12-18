package ca.bc.gov.nrs.fta.tenure.tab.tenureapp;

import ca.bc.gov.nrs.fta.tenure.metrics.ApplicationMetricsService;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.TenureAppMetricsDtos.TenureAppHoldRequest;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.TenureAppMetricsDtos.TenureAppMetricsDto;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.TenureAppMetricsDtos.TenureAppMetricsSaveRequest;
import ca.bc.gov.nrs.fta.util.JwtPrincipalUtil;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * A tenure application's details and metrics (legacy FTA952 Tenure Application Detail) and its
 * holds (FTA953 Application Hold), under
 * {@code /api/fta/tenures/{forestFileId}/tenure-applications/{tenureAppId}/metrics}:
 *
 * <ul>
 *   <li>{@code GET} — the application's dates, metrics, latest hold, day counts, map features and
 *       which buttons the record allows;
 *   <li>{@code PUT} — Save (the metrics, and the decision and issued dates once set);
 *   <li>{@code POST .../holds} — Place on Hold;
 *   <li>{@code PUT .../holds/{holdId}} — Edit Current Hold's Save;
 *   <li>{@code POST .../holds/{holdId}/end} — End Hold;
 *   <li>{@code DELETE .../holds/{holdId}?revisionCount=} — Delete Hold;
 *   <li>{@code GET .../export} — Export, the metrics workbook of this application.
 * </ul>
 *
 * <p>Reads follow the tenure application tab's read rule; writes are FTA_ADMIN's and the two
 * harvest roles' (ApiAuthorizationCustomizer). Each write answers with the screen read again.
 * The audit user id comes from the JWT.
 */
@RestController
@RequestMapping("/api/fta/tenures/{forestFileId}/tenure-applications/{tenureAppId}/metrics")
public class TenureAppMetricsController {

  private final TenureAppMetricsService service;

  public TenureAppMetricsController(TenureAppMetricsService service) {
    this.service = service;
  }

  @GetMapping
  public TenureAppMetricsDto get(
      @PathVariable String forestFileId, @PathVariable long tenureAppId) {
    return service.get(forestFileId, tenureAppId);
  }

  @PutMapping
  public TenureAppMetricsDto save(
      @PathVariable String forestFileId,
      @PathVariable long tenureAppId,
      @RequestBody TenureAppMetricsSaveRequest request,
      JwtAuthenticationToken principal) {
    return service.save(
        forestFileId, tenureAppId, request, JwtPrincipalUtil.getAuditUserId(principal));
  }

  @PostMapping("/holds")
  public TenureAppMetricsDto placeOnHold(
      @PathVariable String forestFileId,
      @PathVariable long tenureAppId,
      @RequestBody TenureAppHoldRequest request,
      JwtAuthenticationToken principal) {
    return service.placeOnHold(
        forestFileId, tenureAppId, request, JwtPrincipalUtil.getAuditUserId(principal));
  }

  @PutMapping("/holds/{holdId}")
  public TenureAppMetricsDto updateHold(
      @PathVariable String forestFileId,
      @PathVariable long tenureAppId,
      @PathVariable long holdId,
      @RequestBody TenureAppHoldRequest request,
      JwtAuthenticationToken principal) {
    return service.updateHold(
        forestFileId, tenureAppId, holdId, request, JwtPrincipalUtil.getAuditUserId(principal));
  }

  @PostMapping("/holds/{holdId}/end")
  public TenureAppMetricsDto endHold(
      @PathVariable String forestFileId,
      @PathVariable long tenureAppId,
      @PathVariable long holdId,
      @RequestBody TenureAppHoldRequest request,
      JwtAuthenticationToken principal) {
    return service.endHold(
        forestFileId, tenureAppId, holdId, request, JwtPrincipalUtil.getAuditUserId(principal));
  }

  @DeleteMapping("/holds/{holdId}")
  public TenureAppMetricsDto deleteHold(
      @PathVariable String forestFileId,
      @PathVariable long tenureAppId,
      @PathVariable long holdId,
      @RequestParam(required = false) Integer revisionCount) {
    return service.deleteHold(forestFileId, tenureAppId, holdId, revisionCount);
  }

  @GetMapping("/export")
  public ResponseEntity<byte[]> export(
      @PathVariable String forestFileId, @PathVariable long tenureAppId) {
    ApplicationMetricsService.Workbook workbook = service.export(forestFileId, tenureAppId);
    HttpHeaders headers = new HttpHeaders();
    headers.setContentType(MediaType.parseMediaType(ApplicationMetricsService.contentType()));
    headers.setContentDisposition(
        ContentDisposition.attachment().filename(workbook.filename()).build());
    return ResponseEntity.ok().headers(headers).body(workbook.content());
  }
}
