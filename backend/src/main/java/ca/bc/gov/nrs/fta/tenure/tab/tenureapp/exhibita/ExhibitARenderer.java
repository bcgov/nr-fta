package ca.bc.gov.nrs.fta.tenure.tab.tenureapp.exhibita;

import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.exhibita.ExhibitAComposer.Composition;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.exhibita.ExhibitAComposer.MapPage;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.exhibita.ExhibitADao.ImageInfo;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.exhibita.ExhibitAModel.Comment;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Renders each page of a composition: the web map to the map service, the returned image into
 * the PDF. The Exhibit A carries the adjudication comments; the feature pages do not (legacy
 * cleared them before its features pass).
 */
@Component
public class ExhibitARenderer {

  /** A rendered page and what is stored with it. */
  public record RenderedPage(Long mapFeatureId, byte[] pdf, ImageInfo info) {}

  private final ExhibitAMapClient map;

  public ExhibitARenderer(ExhibitAMapClient map) {
    this.map = map;
  }

  /** The Exhibit A first, then the feature pages. */
  public List<RenderedPage> render(
      Composition composition, long esfSubmissionId, List<Comment> comments) {
    List<RenderedPage> pages = new ArrayList<>();
    pages.add(render(composition.exhibitA(), esfSubmissionId, comments));
    for (MapPage p : composition.features()) {
      pages.add(render(p, esfSubmissionId, List.of()));
    }
    return pages;
  }

  RenderedPage render(MapPage page, long esfSubmissionId, List<Comment> comments) {
    ExhibitAPage.Fit fit = page.fit();
    ExhibitAPage p = fit.page();
    String json = WebMapJson.build(map.baseMapUrl(fit.scale()), page.graphics(), page.extent(),
        fit.scale(), p.imagePixelWidth(), p.imagePixelHeight());
    byte[] image = map.export(json);
    byte[] pdf = ExhibitAPdf.build(page, image, esfSubmissionId, comments);
    return new RenderedPage(page.mapFeatureId(), pdf, new ImageInfo(p.sizeCode(),
        p.orientationCode(), fit.metersPerPixel(), fit.imageScale(), p.imagePixelHeight(),
        p.imagePixelWidth()));
  }
}
