package ca.bc.gov.nrs.fta.tenure.tab.tenureapp.exhibita;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.exhibita.ExhibitAComposer.Composition;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.exhibita.ExhibitAComposer.MapPage;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.exhibita.ExhibitAComposer.NotDrawableException;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.exhibita.ExhibitAModel.Application;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.exhibita.ExhibitAModel.Comment;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.exhibita.ExhibitAModel.Feature;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.exhibita.ExhibitAModel.Header;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.exhibita.ExhibitAModel.Kind;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.List;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.locationtech.jts.geom.Envelope;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.io.WKTReader;

/** The drawing side of Regenerate Exhibit A: page fitting, web map, composition and the PDF. */
class ExhibitARenderingTest {

  private static final WKTReader WKT = new WKTReader();
  private static final ObjectMapper JSON = new ObjectMapper();

  /** A range-like block near Kamloops (BC Albers). */
  private static final String BLOCK_1 =
      "POLYGON((1399200 643600, 1399300 644700, 1400200 645000, 1400900 644500,"
          + " 1400700 643700, 1399900 643300, 1399200 643600))";

  private static final String BLOCK_2 =
      "MULTIPOLYGON(((1401100 643900, 1401200 644600, 1401700 644400, 1401600 643800,"
          + " 1401100 643900)),((1401300 643200, 1401350 643500, 1401700 643450,"
          + " 1401650 643150, 1401300 643200)))";

  private static Geometry geom(String wkt) {
    try {
      return WKT.read(wkt);
    } catch (Exception e) {
      throw new IllegalStateException(e);
    }
  }

  private static Header header(String utm, double area) {
    return new Header("TEST", "TEST", "TEST", "TEST", "TEST", "TEST", "TEST", "TEST", "TEST",
        utm, "NAD83", "FTA", "Dec 16, 2026", area);
  }

  private static Feature feature(long id, String type, String block, String wkt) {
    return new Feature(id, type, "TEST", null, null, null, block, "0", block,
        wkt == null ? null : geom(wkt), header("10", 10));
  }

  private static Application range(Feature... fs) {
    return new Application(1, "RNG", "TEST", "E01", 999, Kind.RANGE, header("10", 20),
        List.of(fs));
  }

  // ── page sizes and scales ────────────────────────────────────────────────

  @Test
  void legacyDefaultsAreAnsiAPortraitAndPixelsAreTwiceThe72DpiImage() {
    ExhibitAPage p = ExhibitAPage.of("A", "P");
    assertThat(p).isEqualTo(ExhibitAPage.A_PORTRAIT);
    assertThat(p.sizeCode()).isEqualTo("A");
    assertThat(p.orientationCode()).isEqualTo("P");
    // (int)(72 / 2.54 × cm × 2)
    assertThat(p.imagePixelWidth()).isEqualTo((int) (72 / 2.54 * 14.5 * 2));
    ExhibitAPage.Fit fit = new ExhibitAPage.Fit(p, 20000);
    assertThat(fit.imageScale()).isEqualTo(10000);
    assertThat(fit.metersPerPixel()).isEqualTo(3.403);
    assertThatThrownBy(() -> ExhibitAPage.of("F", "P"))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void aFeaturePageTakesTheSmallestSizeAndRecommendedScaleThatFit() {
    ExhibitAPage.Fit small = ExhibitAPage.forFeature(1500, 1000);
    assertThat(small.page()).isEqualTo(ExhibitAPage.A_LANDSCAPE);
    assertThat(ExhibitAPage.RECOMMENDED_SCALES).contains(small.scale());
    assertThat(small.scale()).isEqualTo(10000);

    ExhibitAPage.Fit tall = ExhibitAPage.forFeature(500, 2500);
    assertThat(tall.page().landscape()).isFalse();

    // Bigger than every size: E, at the largest recommended scale.
    ExhibitAPage.Fit huge = ExhibitAPage.forFeature(500_000, 100_000);
    assertThat(huge.page()).isEqualTo(ExhibitAPage.E_LANDSCAPE);
    assertThat(huge.scale()).isEqualTo(100000);
  }

  // ── the web map ──────────────────────────────────────────────────────────

  @Test
  void theWebMapCarriesTheBaseMapExtentScaleAndGraphics() throws Exception {
    Composition c = ExhibitAComposer.compose(
        range(feature(1, "RT", "1", BLOCK_1)), new ExhibitAPage.Fit(ExhibitAPage.A_PORTRAIT,
            20000));
    MapPage page = c.exhibitA();
    String json = WebMapJson.build("https://basemap.example/20000/MapServer", page.graphics(),
        page.extent(), 20000, 822, 1172);
    JsonNode root = JSON.readTree(json);

    assertThat(root.at("/baseMap/baseMapLayers/0/url").asText())
        .isEqualTo("https://basemap.example/20000/MapServer");
    assertThat(root.at("/mapOptions/scale").asInt()).isEqualTo(20000);
    assertThat(root.at("/mapOptions/extent/spatialReference/wkid").asInt()).isEqualTo(3005);
    Envelope e = page.extent();
    assertThat(root.at("/mapOptions/extent/xmin").asDouble()).isEqualTo(e.getMinX());
    assertThat(root.at("/exportOptions/dpi").asInt()).isEqualTo(WebMapJson.DPI);
    assertThat(root.at("/exportOptions/outputSize/0").asInt()).isEqualTo(822);
    assertThat(root.at("/exportOptions/outputSize/1").asInt()).isEqualTo(1172);

    JsonNode layers = root.at("/operationalLayers/0/featureCollection/layers");
    assertThat(layers.size()).isEqualTo(page.graphics().size());
    // The block's outline: legacy's black, width 3, no fill.
    JsonNode polygon = layers.get(0);
    assertThat(polygon.at("/layerDefinition/geometryType").asText())
        .isEqualTo("esriGeometryPolygon");
    assertThat(polygon.at("/featureSet/features/0/geometry/rings/0/0/0").asDouble())
        .isEqualTo(1399200);
    JsonNode symbol = polygon.at("/layerDefinition/drawingInfo/renderer/symbol");
    assertThat(symbol.at("/outline/width").asDouble()).isEqualTo(3);
    assertThat(symbol.at("/color/3").asInt()).isZero();
  }

  @Test
  void anEmptyAcetateStillMakesAMap() throws Exception {
    JsonNode root = JSON.readTree(WebMapJson.build("https://b.example/MapServer", List.of(),
        new Envelope(0, 10, 0, 10), 5000, 100, 100));
    assertThat(root.path("operationalLayers").size()).isZero();
  }

  // ── composition ──────────────────────────────────────────────────────────

  @Test
  void aRangeApplicationListsEachBlockAndItsPointsOfCommencement() {
    Composition c = ExhibitAComposer.compose(
        range(feature(1, "RT", "1", BLOCK_1), feature(2, "RT", "2", BLOCK_2)),
        new ExhibitAPage.Fit(ExhibitAPage.A_PORTRAIT, 20000));

    List<String> toc = c.exhibitA().coordinates();
    assertThat(toc.get(0)).isEqualTo("1 (10.0 Ha)");
    assertThat(toc.get(1)).startsWith("PofC1 UTM10 ");
    assertThat(toc).anyMatch(l -> l.startsWith("PofC3 UTM10 "));
    assertThat(c.exhibitA().mapFeatureId()).isNull();
    assertThat(c.exhibitA().fit().scale()).isEqualTo(20000);
    // One page per feature, each at its own fit.
    assertThat(c.features()).extracting(MapPage::mapFeatureId).containsExactly(1L, 2L);
    assertThat(ExhibitAPage.RECOMMENDED_SCALES).contains(c.features().get(0).fit().scale());
    // Every block's outline is drawn.
    assertThat(c.exhibitA().graphics()).filteredOn(g -> g instanceof MapGraphic.Polygon)
        .hasSizeGreaterThanOrEqualTo(3);
    assertThat(c.exhibitA().extent().contains(geom(BLOCK_2).getEnvelopeInternal())).isTrue();
  }

  @Test
  void aBlockWithoutAShapeIsLegacysMissingSpatialInformation() {
    assertThatThrownBy(() -> ExhibitAComposer.check(
            range(feature(1, "RT", "1", BLOCK_1), feature(2, "RT", "2", null))))
        .isInstanceOf(NotDrawableException.class)
        .hasMessage(ExhibitAComposer.MISSING_GEOMETRY);
  }

  @Test
  void mapNotationsAndUnknownTypesAreRefused() {
    assertThatThrownBy(() -> ExhibitAComposer.kind("MN", null))
        .isInstanceOf(NotDrawableException.class);
    assertThatThrownBy(() -> ExhibitAComposer.kind("ZZ", null))
        .isInstanceOf(NotDrawableException.class);
    assertThat(ExhibitAComposer.kind("RNG", null)).isEqualTo(Kind.RANGE);
    assertThat(ExhibitAComposer.kind("CP", null)).isEqualTo(Kind.CUTTING_PERMIT);
  }

  @Test
  void aBlankUtmZoneIsWorkedOutFromTheShape() {
    Feature f = new Feature(1, "RT", "TEST", null, null, null, "1", "0", "1", geom(BLOCK_1),
        header("0", 1));
    ExhibitAComposer.Utm utm = ExhibitAComposer.Utm.forFeature(f);
    // Kamloops is in UTM zone 10.
    assertThat(utm.zone()).isEqualTo(10);
  }

  // ── the PDF ──────────────────────────────────────────────────────────────

  @Test
  void thePdfHasLegacysHeaderTableOfCoordinatesAndCommentsPage() throws Exception {
    Composition c = ExhibitAComposer.compose(
        range(feature(1, "RT", "1", BLOCK_1)), new ExhibitAPage.Fit(ExhibitAPage.A_PORTRAIT,
            20000));
    byte[] pdf = ExhibitAPdf.build(c.exhibitA(), jpeg(822, 1172), 999,
        List.of(new Comment("TEST overlap", "TEST 1", "EXC", "TEST comment")));

    PdfReader reader = new PdfReader(pdf);
    assertThat(reader.getNumberOfPages()).isEqualTo(2);
    assertThat(reader.getPageSize(1).getWidth()).isCloseTo(612f, within());
    PdfTextExtractor text = new PdfTextExtractor(reader);
    String first = text.getTextFromPage(1);
    assertThat(first).contains("Province of British Columbia", "EXHIBIT A",
        "MAP OF : TEST", "ESF SUBMISSION ID : 999", "SCALE : 1:20000 at ANSI A Size",
        "Area (Ha): 20.0", "Legend", "PofC1 UTM10");
    String second = text.getTextFromPage(2);
    assertThat(second).contains("ADJUDICATION COMMENTS", "Excluding Thereout", "TEST comment");
    reader.close();

    byte[] featurePdf = ExhibitAPdf.build(c.features().get(0), jpeg(400, 300), 999, List.of());
    PdfReader single = new PdfReader(featurePdf);
    assertThat(single.getNumberOfPages()).isEqualTo(1);
    single.close();
  }

  @Test
  void commentTypesAreTheXslsWording() {
    assertThat(ExhibitAPdf.commentType("EXC")).isEqualTo("Excluding Thereout");
    assertThat(ExhibitAPdf.commentType("EXCVER")).isEqualTo("Excluding Thereout (by Notation)");
    assertThat(ExhibitAPdf.commentType("SAV")).isEqualTo("Save and Excepting Prior Rights of");
    assertThat(ExhibitAPdf.commentType(null)).isEmpty();
  }

  private static org.assertj.core.data.Offset<Float> within() {
    return org.assertj.core.data.Offset.offset(1f);
  }

  private static byte[] jpeg(int w, int h) throws Exception {
    BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    ImageIO.write(img, "jpg", out);
    return out.toByteArray();
  }
}
