package ca.bc.gov.nrs.fta.tenure.tab.tenureapp;

import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.TenureAppDocumentDtos.MapFeatureImageDto;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * A map feature's image — legacy FTA305 "Feature Image", the "Y" link of a feature on FTA952
 * (Tenure Application Detail's Submission Details) and FTA905 (a cut block's amendments):
 *
 * <ul>
 *   <li>{@code GET /api/fta/tenures/{forestFileId}/map-features/{mapFeatureId}/exhibit-a} —
 *       FTA305's header;
 *   <li>{@code GET .../exhibit-a/image} — the image: a JPG inline, a PDF as a download.
 * </ul>
 *
 * <p>Read by the roles that read the application's Exhibit A (FTA304's and FTA305's legacy rows
 * are the same; see ApiAuthorizationCustomizer).
 */
@RestController
@RequestMapping("/api/fta/tenures/{forestFileId}/map-features/{mapFeatureId}")
public class MapFeatureImageController {

  private final TenureAppDocumentsService service;

  public MapFeatureImageController(TenureAppDocumentsService service) {
    this.service = service;
  }

  @GetMapping("/exhibit-a")
  public MapFeatureImageDto featureImage(
      @PathVariable String forestFileId, @PathVariable long mapFeatureId) {
    return service.featureImage(forestFileId, mapFeatureId);
  }

  @GetMapping("/exhibit-a/image")
  public ResponseEntity<byte[]> featureImageFile(
      @PathVariable String forestFileId, @PathVariable long mapFeatureId) {
    return TenureAppDocumentsController.file(service.featureImageFile(forestFileId, mapFeatureId));
  }
}
