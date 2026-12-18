package ca.bc.gov.nrs.fta.tenure.tab.tenureapp.exhibita;

import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.exhibita.ExhibitAModel.Application;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.exhibita.ExhibitAModel.Feature;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.exhibita.ExhibitAModel.Header;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.exhibita.ExhibitAModel.Kind;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.Envelope;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.LineString;
import org.locationtech.jts.geom.MultiLineString;
import org.locationtech.proj4j.CRSFactory;
import org.locationtech.proj4j.CoordinateReferenceSystem;
import org.locationtech.proj4j.CoordinateTransform;
import org.locationtech.proj4j.CoordinateTransformFactory;
import org.locationtech.proj4j.ProjCoordinate;

/**
 * What legacy FTASVC drew for each application type: the Exhibit A (all features on one map,
 * with the table of coordinates) and one page per map feature, each with its map graphics, the
 * area to centre on, its scale and page, and its header. The application's features are grouped
 * and checked as legacy FTA's TenureApplicationFactory and GeometryChecker did before the request
 * was queued.
 */
public final class ExhibitAComposer {

  /** GeometryChecker's MissingRequiredGeometryException (fta.web.error.missingGeometry). */
  public static final String MISSING_GEOMETRY = "Record is missing required spatial information.";

  /** A map notation's request was never built by legacy FTA (its factory matched CS twice). */
  public static final String MAP_NOTATION_UNSUPPORTED =
      "An Exhibit A cannot be regenerated for a map notation application.";

  private static final Set<String> TIMBER_SALE_FILE_TYPES = Set.of("B20", "B21", "B22", "B23");
  private static final Set<String> TIMBER_USE_FEATURES = Set.of("TU", "TL", "TLE");
  private static final Set<String> MANAGED_LICENCE_FEATURES = Set.of("CFA", "CFB", "WLA", "WLB");

  private ExhibitAComposer() {}

  /** An application that cannot be drawn; the message is for the user. */
  public static class NotDrawableException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public NotDrawableException(String message) {
      super(message);
    }
  }

  /**
   * One page to render.
   *
   * @param mapFeatureId null for the Exhibit A itself
   * @param extent what the map centres on
   * @param coordinates the side column's table of coordinates
   * @param linear the header shows "Length (Km)" rather than "Area (Ha)"
   */
  public record MapPage(
      Long mapFeatureId,
      ExhibitAPage.Fit fit,
      Envelope extent,
      List<MapGraphic> graphics,
      List<String> coordinates,
      Header header,
      boolean linear) {}

  /** The Exhibit A and the feature pages. */
  public record Composition(MapPage exhibitA, List<MapPage> features) {}

  /**
   * Legacy TenureApplicationFactory's choice by TENURE_APPLICATION_TYPE_CODE (and, for a harvest
   * application without a cutting permit, the file type).
   *
   * @throws NotDrawableException for a map notation, and any type legacy did not draw
   */
  public static Kind kind(String typeCode, String fileTypeCode) {
    String type = ExhibitALabels.trim(typeCode);
    return switch (type) {
      case "CP" -> Kind.CUTTING_PERMIT;
      case "FIL" -> TIMBER_SALE_FILE_TYPES.contains(ExhibitALabels.trim(fileTypeCode))
          ? Kind.TIMBER_SALE
          : Kind.TIMBER_USE;
      case "RNG" -> Kind.RANGE;
      case "TL", "TLE" -> Kind.TIMBER_USE;
      case "CS" -> Kind.COMMUNICATION_SITE;
      case "FUP" -> Kind.FREE_USE_PERMIT;
      case "RPP" -> Kind.REAL_PROPERTY_PROJECT;
      case "ML" -> Kind.MANAGED_LICENCE;
      case "RL" -> Kind.RECREATION_LINEAR;
      case "RPO" -> Kind.RECREATION_POLYGONAL;
      case "MN" -> throw new NotDrawableException(MAP_NOTATION_UNSUPPORTED);
      default -> throw new NotDrawableException(
          "An Exhibit A cannot be regenerated for a " + type + " application.");
    };
  }

  /**
   * The factory's grouping checks and GeometryChecker's: the features an application of its kind
   * may hold, and the ones that must have a shape.
   *
   * @throws NotDrawableException with legacy's message
   */
  public static void check(Application app) {
    List<Feature> fs = app.features();
    switch (app.kind()) {
      case CUTTING_PERMIT -> {
        onlyOf(fs, Set.of("CP", "CB"), "cutting permit application");
        long cps = count(fs, f -> "CP".equals(type(f)));
        if (cps > 1) {
          throw new NotDrawableException(
              "Error creating cutting permit application, there can only be one Cut Permit.");
        }
        if (cps == 0) {
          throw new NotDrawableException(
              "There are cutblocks and no cutting permit to assign them to.");
        }
        requireGeometry(fs);
      }
      case TIMBER_SALE -> {
        onlyOf(fs, Set.of("TS", "CB"), "timber sale application");
        if (count(fs, f -> "TS".equals(type(f))) != 1) {
          throw new NotDrawableException(
              "Error creating timber sale application, there can only be one timber sale.");
        }
        requireGeometry(cutBlocks(fs));
      }
      case TIMBER_USE -> {
        if ("A06".equals(ExhibitALabels.trim(app.fileTypeCode()))) {
          onlyOf(fs, TIMBER_USE_FEATURES,
              "timber licence or timber licence elimination application");
        } else {
          onlyOf(fs, union(TIMBER_USE_FEATURES, Set.of("CB")), "harvest app no cp application");
          if (count(fs, f -> TIMBER_USE_FEATURES.contains(type(f))) != 1) {
            throw new NotDrawableException("Error creating timber use application, there can"
                + " only be one timber use for harvest app with no cp applications.");
          }
        }
        requireGeometry(cutBlocks(fs));
      }
      case RANGE -> {
        onlyOf(fs, Set.of("RT"), "range application");
        requireGeometry(fs);
      }
      case MANAGED_LICENCE -> {
        onlyOf(fs, MANAGED_LICENCE_FEATURES, "Managed Licence application");
        requireGeometry(fs);
      }
      case RECREATION_LINEAR -> {
        onlyOf(fs, ExhibitALabels.RECREATION_FEATURES, "Recreation Linear application");
        requireGeometry(fs);
        if (fs.stream().anyMatch(f -> !linear(f.geometry()))) {
          throw new NotDrawableException(
              "Invalid map feature type for Recreation Linear application.");
        }
      }
      case COMMUNICATION_SITE -> single(fs, Set.of("CS"), "Communication Site");
      case FREE_USE_PERMIT -> single(fs, Set.of("FUP"), "Free Use Permit");
      case REAL_PROPERTY_PROJECT -> single(fs, Set.of("RPP"), "Real Property Project");
      case RECREATION_POLYGONAL -> {
        single(fs, ExhibitALabels.RECREATION_FEATURES, "Recreation Polygonal");
        if (linear(fs.get(0).geometry())) {
          throw new NotDrawableException(
              "Invalid map feature type for Recreation Polygonal application.");
        }
      }
      default -> throw new IllegalStateException(app.kind().name());
    }
  }

  /**
   * Draws the application at the user's page and scale (the Exhibit A) and each feature at its
   * own best fit. Geometries over the simplifier threshold are weeded first, to the Exhibit A
   * image's resolution, as legacy's Exhibit A pass did before the feature pages reused them.
   */
  public static Composition compose(Application source, ExhibitAPage.Fit exhibitFit) {
    check(source);
    int w = exhibitFit.page().imagePixelWidth();
    int h = exhibitFit.page().imagePixelHeight();
    List<Feature> simplified = source.features().stream()
        .map(f -> f.geometry() == null
            ? f
            : f.withGeometry(ExhibitADrawing.simplify(f.geometry(), w, h)))
        .toList();
    Application app = new Application(source.tenureAppId(), source.typeCode(),
        source.forestFileId(), source.fileTypeCode(), source.submissionId(), source.kind(),
        source.header(), simplified);
    Envelope bbox = boundingBox(app.features());
    List<Feature> fs = app.features();
    return switch (app.kind()) {
      case CUTTING_PERMIT -> cuttingPermit(app, exhibitFit, bbox);
      case TIMBER_SALE -> timberSale(app, exhibitFit, bbox);
      case TIMBER_USE -> timberUse(app, exhibitFit, bbox);
      case RANGE, MANAGED_LICENCE -> blocks(app, exhibitFit, bbox, fs);
      case COMMUNICATION_SITE, REAL_PROPERTY_PROJECT, RECREATION_POLYGONAL ->
          single(app, exhibitFit, fs.get(0), fs.get(0).label());
      case FREE_USE_PERMIT -> single(app, exhibitFit, fs.get(0), "Free Use Permit");
      case RECREATION_LINEAR -> recreationLinear(app, exhibitFit, bbox);
    };
  }

  // ---- the application types -------------------------------------------------------------

  /** CP: the permit outlined and labelled (no PofC), then each block with PofC and label. */
  private static Composition cuttingPermit(Application app, ExhibitAPage.Fit fit, Envelope bbox) {
    Feature cp = first(app.features(), "CP");
    List<Feature> cbs = cutBlocks(app.features());
    ExhibitADrawing d = new ExhibitADrawing(fit);
    if (cp.drawable()) {
      d.polygon(cp.geometry()).labels(List.of(cp.label()), ExhibitADrawing.centre(cp.geometry()));
    }
    collection(d, cbs);
    Toc toc = new Toc();
    toc.block(cp.label(), cp, cp.header());
    cbs.forEach(cb -> toc.block(cb.label(), cb, cb.header()));
    MapPage exhibit = new MapPage(null, fit, bbox, d.graphics(), toc.lines, app.header(), false);

    List<MapPage> pages = new ArrayList<>();
    if (cp.geometry() != null) {
      ExhibitAPage.Fit f = ExhibitAPage.forFeature(bbox.getWidth(), bbox.getHeight());
      ExhibitADrawing cd = new ExhibitADrawing(f);
      if (cp.drawable()) {
        cd.polygon(cp.geometry()).labels(List.of(cp.label()), ExhibitADrawing.centre(cp.geometry()))
            .pofc(cp.geometry(), true);
      }
      pages.add(page(cp, f, bbox, cd, new Toc().block(cp.label(), cp, cp.header()).lines));
    }
    cbs.forEach(cb -> pages.add(featurePage(cb, List.of(cb.label()))));
    return new Composition(exhibit, pages);
  }

  /** TS: the sale with label and PofC, then its blocks. */
  private static Composition timberSale(Application app, ExhibitAPage.Fit fit, Envelope bbox) {
    Feature ts = first(app.features(), "TS");
    List<Feature> cbs = cutBlocks(app.features());
    ExhibitADrawing d = new ExhibitADrawing(fit);
    if (ts.drawable()) {
      labelledWithPofc(d, ts, List.of(ts.label()));
    }
    collection(d, cbs);
    Toc toc = new Toc();
    toc.block(ts.label(), ts, ts.header());
    cbs.forEach(cb -> toc.block(cb.label(), cb, cb.header()));
    MapPage exhibit = new MapPage(null, fit, bbox, d.graphics(), toc.lines, app.header(), false);

    List<MapPage> pages = new ArrayList<>();
    if (ts.drawable()) {
      Envelope e = ts.geometry().getEnvelopeInternal();
      ExhibitAPage.Fit f = ExhibitAPage.forFeature(e.getWidth(), e.getHeight());
      ExhibitADrawing td = labelledWithPofc(new ExhibitADrawing(f), ts, List.of(ts.label()));
      pages.add(page(ts, f, e, td, new Toc().block(ts.label(), ts, ts.header()).lines));
    }
    cbs.forEach(cb -> pages.add(featurePage(cb, List.of(cb.cutBlockId() == null
        ? "" : cb.cutBlockId().trim()))));
    return new Composition(exhibit, pages);
  }

  /** TU / TL / TLE: each timber use with label and PofC, then its blocks. */
  private static Composition timberUse(Application app, ExhibitAPage.Fit fit, Envelope bbox) {
    List<Feature> tus = app.features().stream()
        .filter(f -> TIMBER_USE_FEATURES.contains(type(f))).toList();
    List<Feature> cbs = cutBlocks(app.features());
    ExhibitADrawing d = new ExhibitADrawing(fit);
    Toc toc = new Toc();
    for (Feature tu : tus) {
      if (tu.drawable()) {
        labelledWithPofc(d, tu, List.of(tu.label()));
      }
      collection(d, cbs);
      toc.block(tu.label(), tu, tu.header());
      cbs.forEach(cb -> toc.block(cb.label(), cb, cb.header()));
    }
    MapPage exhibit = new MapPage(null, fit, bbox, d.graphics(), toc.lines, app.header(), false);

    List<MapPage> pages = new ArrayList<>();
    for (Feature tu : tus) {
      if (tu.drawable()) {
        Envelope e = tu.geometry().getEnvelopeInternal();
        ExhibitAPage.Fit f = ExhibitAPage.forFeature(e.getWidth(), e.getHeight());
        ExhibitADrawing td = labelledWithPofc(new ExhibitADrawing(f), tu, List.of(tu.label()));
        pages.add(page(tu, f, e, td, new Toc().block(tu.label(), tu, tu.header()).lines));
      }
      cbs.forEach(cb -> pages.add(featurePage(cb, List.of(cb.label()))));
    }
    return new Composition(exhibit, pages);
  }

  /** Range and managed licence: every block with PofC and label; a page per block. */
  private static Composition blocks(
      Application app, ExhibitAPage.Fit fit, Envelope bbox, List<Feature> fs) {
    ExhibitADrawing d = new ExhibitADrawing(fit);
    collection(d, fs);
    Toc toc = new Toc();
    fs.forEach(f -> toc.block(f.label(), f, f.header()));
    MapPage exhibit = new MapPage(null, fit, bbox, d.graphics(), toc.lines, app.header(), false);
    List<MapPage> pages = fs.stream().map(f -> featurePage(f, List.of(f.label()))).toList();
    return new Composition(exhibit, pages);
  }

  /**
   * One feature (communication site, free use permit, real property project, recreation
   * polygon): legacy getFeatureImage, centred on the feature. Its page carries the application's
   * header, as legacy's feature retrievers for these types did not override it.
   */
  private static Composition single(
      Application app, ExhibitAPage.Fit fit, Feature f, String tocTitle) {
    List<String> mapLabels =
        app.kind() == Kind.FREE_USE_PERMIT ? List.of() : List.of(f.label());
    ExhibitADrawing d = new ExhibitADrawing(fit);
    Envelope e = f.geometry().getEnvelopeInternal();
    if (f.drawable()) {
      d.polygon(f.geometry()).pofc(f.geometry(), true)
          .labels(mapLabels, ExhibitADrawing.centre(f.geometry()));
    }
    List<String> toc = new Toc().block(tocTitle, f, f.header()).lines;
    MapPage exhibit = new MapPage(null, fit, e, d.graphics(), toc, app.header(), false);

    ExhibitAPage.Fit ff = ExhibitAPage.forFeature(e.getWidth(), e.getHeight());
    ExhibitADrawing fd = new ExhibitADrawing(ff);
    if (f.drawable()) {
      fd.polygon(f.geometry()).pofc(f.geometry(), true)
          .labels(mapLabels, ExhibitADrawing.centre(f.geometry()));
    }
    List<String> ftoc = new Toc().block(tocTitle, f, app.header()).lines;
    MapPage page = new MapPage(f.mapFeatureId(), ff, e, fd.graphics(), ftoc, app.header(), false);
    return new Composition(exhibit, List.of(page));
  }

  /** Recreation lines: lines, plain PofC / PofT, boxed labels; lengths in km. */
  private static Composition recreationLinear(
      Application app, ExhibitAPage.Fit fit, Envelope bbox) {
    List<Feature> fs = app.features();
    ExhibitADrawing d = new ExhibitADrawing(fit);
    fs.stream().filter(Feature::drawable).forEach(f -> d.line(f.geometry()).pofc(f.geometry(),
        false));
    fs.stream().filter(Feature::drawable).forEach(f -> d.lineLabel(f.geometry(),
        List.of(f.label())));
    Toc toc = new Toc();
    fs.forEach(f -> toc.line(f));
    MapPage exhibit = new MapPage(null, fit, bbox, d.graphics(), toc.lines, app.header(), true);

    List<MapPage> pages = new ArrayList<>();
    for (Feature f : fs) {
      if (!f.drawable()) {
        continue;
      }
      Envelope e = f.geometry().getEnvelopeInternal();
      ExhibitAPage.Fit ff = ExhibitAPage.forFeature(e.getWidth(), e.getHeight());
      ExhibitADrawing fd = new ExhibitADrawing(ff).line(f.geometry()).pofc(f.geometry(), false)
          .lineLabel(f.geometry(), List.of(f.label()));
      pages.add(new MapPage(f.mapFeatureId(), ff, e, fd.graphics(), new Toc().line(f).lines,
          f.header(), true));
    }
    return new Composition(exhibit, pages);
  }

  // ---- helpers ----------------------------------------------------------------------------

  /** Legacy addLayerFeaturesFromCollection: each drawable feature, PofC, then its label. */
  private static void collection(ExhibitADrawing d, List<Feature> fs) {
    for (Feature f : fs) {
      if (f.drawable()) {
        d.polygon(f.geometry()).pofc(f.geometry(), true)
            .labels(List.of(f.label()), ExhibitADrawing.centre(f.geometry()));
      }
    }
  }

  /** Legacy addLayerFeature(…, true) / addLayerFeatureWithPofC: polygon, label, PofC. */
  private static ExhibitADrawing labelledWithPofc(
      ExhibitADrawing d, Feature f, List<String> labels) {
    return d.polygon(f.geometry()).labels(labels, ExhibitADrawing.centre(f.geometry()))
        .pofc(f.geometry(), true);
  }

  /** Legacy getFeatureImage on a best-fit page: polygon, PofC, labels, centred on it. */
  private static MapPage featurePage(Feature f, List<String> labels) {
    Envelope e = f.geometry() == null ? new Envelope() : f.geometry().getEnvelopeInternal();
    ExhibitAPage.Fit fit = ExhibitAPage.forFeature(e.getWidth(), e.getHeight());
    ExhibitADrawing d = new ExhibitADrawing(fit);
    if (f.drawable()) {
      d.polygon(f.geometry()).pofc(f.geometry(), true)
          .labels(labels, ExhibitADrawing.centre(f.geometry()));
    }
    return page(f, fit, e, d, new Toc().block(f.label(), f, f.header()).lines);
  }

  private static MapPage page(
      Feature f, ExhibitAPage.Fit fit, Envelope e, ExhibitADrawing d, List<String> toc) {
    return new MapPage(f.mapFeatureId(), fit, e, d.graphics(), toc, f.header(), false);
  }

  /** Legacy BoundingBoxCalculator: the envelope of every feature that has a shape. */
  static Envelope boundingBox(List<Feature> fs) {
    Envelope e = new Envelope();
    fs.stream().filter(f -> f.geometry() != null)
        .forEach(f -> e.expandToInclude(f.geometry().getEnvelopeInternal()));
    return e;
  }

  private static Feature first(List<Feature> fs, String type) {
    return fs.stream().filter(f -> type.equals(type(f))).findFirst().orElseThrow();
  }

  private static List<Feature> cutBlocks(List<Feature> fs) {
    return fs.stream().filter(f -> "CB".equals(type(f))).toList();
  }

  private static String type(Feature f) {
    return ExhibitALabels.trim(f.featureTypeCode());
  }

  private static long count(List<Feature> fs, Predicate<Feature> p) {
    return fs.stream().filter(p).count();
  }

  private static Set<String> union(Set<String> a, Set<String> b) {
    java.util.HashSet<String> u = new java.util.HashSet<>(a);
    u.addAll(b);
    return u;
  }

  private static void onlyOf(List<Feature> fs, Set<String> types, String what) {
    if (fs.stream().anyMatch(f -> !types.contains(type(f)))) {
      throw new NotDrawableException("Invalid map feature type for " + what + ".");
    }
  }

  private static void single(List<Feature> fs, Set<String> types, String what) {
    if (fs.size() != 1) {
      throw new NotDrawableException(what + "s can only have one map feature. Number of"
          + " features: " + fs.size());
    }
    onlyOf(fs, types, what + " application");
    requireGeometry(fs);
  }

  private static void requireGeometry(List<Feature> fs) {
    if (fs.stream().anyMatch(f -> f.geometry() == null || f.geometry().isEmpty())) {
      throw new NotDrawableException(MISSING_GEOMETRY);
    }
  }

  static boolean linear(Geometry g) {
    return g instanceof LineString || g instanceof MultiLineString;
  }

  // ---- table of coordinates ---------------------------------------------------------------

  /**
   * The side column's table of coordinates (legacy's *DataRetriever.getPofCList): per feature
   * "label (area Ha)", then each PofC's NAD83 UTM easting and northing rounded to the metre,
   * numbered on through the page, then a blank line.
   */
  static final class Toc {
    final List<String> lines = new ArrayList<>();
    private int number = 1;

    Toc block(String title, Feature f, Header areaFrom) {
      if (!f.drawable() || areaFrom == null) {
        return this;
      }
      Utm utm = Utm.forFeature(f);
      Coordinate[] coords = f.geometry().getCoordinates();
      Coordinate[] projected = utm.project(coords);
      lines.add(ExhibitALabels.trim(title) + " (" + areaFrom.areaOrLength() + " Ha)");
      lines.add("PofC" + (number++) + utm.format(projected[0]));
      Coordinate last = coords[0];
      for (int i = 1; i < coords.length; i++) {
        if (coords[i].equals2D(last) && i + 1 != coords.length) {
          i++;
          last = coords[i];
          lines.add("PofC" + (number++) + utm.format(projected[i]));
        }
      }
      lines.add("");
      return this;
    }

    /** A recreation line: "label (length Km)", its PofC and PofT, no blank line. */
    Toc line(Feature f) {
      if (!f.drawable() || f.header() == null) {
        return this;
      }
      Utm utm = Utm.forFeature(f);
      Coordinate[] projected = utm.project(f.geometry().getCoordinates());
      lines.add(ExhibitALabels.trim(f.label()) + " (" + f.header().areaOrLength() + " Km)");
      lines.add("PofC" + utm.format(projected[0]));
      lines.add("PofT" + utm.format(projected[projected.length - 1]));
      return this;
    }
  }

  /**
   * NAD83 UTM zones 7 to 11 (legacy ExhibitADataRetriever.toUTM). A feature without a zone gets
   * the one its centre falls in (legacy's UtmZoneCalculator); legacy read a missing UTM_ZONE as 0
   * and so stopped with "Invalid UTM Zone", which is kept for any zone outside 7–11.
   */
  record Utm(int zone, CoordinateTransform transform) {

    private static final CRSFactory CRS = new CRSFactory();
    private static final CoordinateTransformFactory TRANSFORMS = new CoordinateTransformFactory();
    private static final CoordinateReferenceSystem ALBERS = CRS.createFromName("EPSG:3005");
    private static final CoordinateReferenceSystem WGS84 = CRS.createFromName("EPSG:4326");

    static Utm forFeature(Feature f) {
      String z = f.header() == null ? "" : ExhibitALabels.trim(f.header().utmZone())
          .toUpperCase(java.util.Locale.ROOT).replace("N", "");
      int zone;
      if (z.isEmpty() || "0".equals(z)) {
        zone = zoneOf(f.geometry());
      } else {
        try {
          zone = Integer.parseInt(z);
        } catch (NumberFormatException e) {
          throw new NotDrawableException("Invalid UTM Zone");
        }
      }
      return of(zone);
    }

    static Utm of(int zone) {
      if (zone < 7 || zone > 11) {
        throw new NotDrawableException("Invalid UTM Zone");
      }
      CoordinateReferenceSystem utm = CRS.createFromName("EPSG:269" + String.format("%02d", zone));
      return new Utm(zone, TRANSFORMS.createTransform(ALBERS, utm));
    }

    /** The UTM zone of a geometry's centre. */
    static int zoneOf(Geometry g) {
      Coordinate c = g.getEnvelopeInternal().centre();
      ProjCoordinate ll = new ProjCoordinate();
      TRANSFORMS.createTransform(ALBERS, WGS84).transform(new ProjCoordinate(c.x, c.y), ll);
      return (int) Math.floor((ll.x + 180) / 6) + 1;
    }

    Coordinate[] project(Coordinate[] coords) {
      Coordinate[] out = new Coordinate[coords.length];
      ProjCoordinate p = new ProjCoordinate();
      for (int i = 0; i < coords.length; i++) {
        transform.transform(new ProjCoordinate(coords[i].x, coords[i].y), p);
        out[i] = new Coordinate(p.x, p.y);
      }
      return out;
    }

    /** Legacy formatCoordinate: " UTM10 685432, 5612345". */
    String format(Coordinate c) {
      return " UTM" + zone + " " + Math.round(c.x) + ", " + Math.round(c.y);
    }
  }
}
