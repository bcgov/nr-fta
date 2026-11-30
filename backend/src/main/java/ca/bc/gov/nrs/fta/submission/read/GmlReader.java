package ca.bc.gov.nrs.fta.submission.read;

import ca.bc.gov.nrs.fta.submission.SubmissionIssue;
import ca.bc.gov.nrs.fta.submission.SubmissionIssue.Severity;
import ca.bc.gov.nrs.fta.submission.SubmissionIssue.Stage;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.CoordinateSequenceFilter;
import org.locationtech.jts.geom.CoordinateSequence;
import org.locationtech.jts.geom.Envelope;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.LinearRing;
import org.locationtech.jts.geom.Polygon;
import org.locationtech.jts.geom.PrecisionModel;
import org.locationtech.jts.operation.valid.IsValidOp;
import org.locationtech.jts.operation.valid.TopologyValidationError;
import org.locationtech.jts.precision.GeometryPrecisionReducer;
import org.locationtech.proj4j.CRSFactory;
import org.locationtech.proj4j.CoordinateTransform;
import org.locationtech.proj4j.CoordinateTransformFactory;
import org.locationtech.proj4j.ProjCoordinate;
import org.w3c.dom.Element;
import org.w3c.dom.Node;

/**
 * Reads an {@code extentOf} (a GML 2 {@code Polygon} or {@code MultiPolygon}) into JTS and runs
 * the checks legacy ran on every geometry: FTASVC's extractor (an EPSG coordinate system is
 * required, coordinates must parse, rings must close) and ESF's GeometryExtractor (topology,
 * reprojection to BC Albers with millimetre precision, inside British Columbia). Each problem is
 * a {@link Stage#GEOMETRY} error on the geometry's line; the geometry is then null.
 *
 * <p>Geometry comes back in BC Albers (EPSG:3005), the coordinate system FTA stores.
 */
final class GmlReader {

  static final String GML = "http://www.opengis.net/gml";

  /** BC Albers; 42102 is its retired ESRI/EPSG alias, which legacy accepted. */
  static final int BC_ALBERS = 3005;
  private static final int BC_ALBERS_OLD = 42102;

  /**
   * British Columbia's envelope in BC Albers. Legacy's constant was inside a binary-only ESF
   * library; these bounds enclose the province with a margin.
   */
  static final Envelope BC_ENVELOPE = new Envelope(199_000, 1_900_000, 300_000, 1_750_000);

  /** ESF's precision: 1000 per unit, i.e. millimetres. */
  private static final PrecisionModel PRECISION = new PrecisionModel(1000);

  private static final Map<Integer, CoordinateTransform> TRANSFORMS = new ConcurrentHashMap<>();

  private final GeometryFactory factory = new GeometryFactory(new PrecisionModel(), BC_ALBERS);
  private final List<SubmissionIssue> issues;
  private final Integer application;

  GmlReader(List<SubmissionIssue> issues, Integer application) {
    this.issues = issues;
    this.application = application;
  }

  /** The geometry inside an {@code extentOf} element, or null if absent or invalid. */
  Geometry read(Element extentOf, String feature) {
    if (extentOf == null) {
      return null;
    }
    Element geom = firstGmlChild(extentOf);
    if (geom == null) {
      return null;
    }
    Integer line = LocatedDom.line(geom);
    Integer srid = srid(geom, line, feature);
    if (srid == null) {
      return null;
    }
    try {
      Geometry g = switch (geom.getLocalName()) {
        case "Polygon" -> polygon(geom, line, feature);
        case "MultiPolygon" -> {
          List<Polygon> polys = new ArrayList<>();
          for (Element member : gmlChildren(geom, "polygonMember")) {
            Element p = firstGmlChild(member);
            if (p != null) {
              Polygon poly = polygon(p, LocatedDom.line(p), feature);
              if (poly == null) {
                yield null;
              }
              polys.add(poly);
            }
          }
          yield factory.createMultiPolygon(polys.toArray(Polygon[]::new));
        }
        default -> null;
      };
      return g == null ? null : validate(g, srid, line, feature);
    } catch (IllegalArgumentException e) {
      error("fta.submission.gml.error.polygon", "Line " + line + ": the polygon could not be built: "
          + e.getMessage(), line, feature);
      return null;
    }
  }

  private Integer srid(Element geom, Integer line, String feature) {
    String srs = geom.getAttribute("srsName").trim();
    if (srs.isEmpty()) {
      error("fta.submission.gml.no.coord.system",
          "Line " + line + ": the geometry has no coordinate system (srsName with an EPSG code).",
          line, feature);
      return null;
    }
    int cut = Math.max(srs.lastIndexOf(':'), srs.lastIndexOf('#'));
    try {
      int srid = Integer.parseInt(srs.substring(cut + 1).trim());
      return srid == BC_ALBERS_OLD ? BC_ALBERS : srid;
    } catch (NumberFormatException e) {
      error("fta.submission.gml.coord.system.invalid",
          "Line " + line + ": coordinate system '" + srs + "' is not an EPSG code.", line, feature);
      return null;
    }
  }

  private Polygon polygon(Element poly, Integer line, String feature) {
    LinearRing shell = null;
    List<LinearRing> holes = new ArrayList<>();
    for (Element b : gmlChildren(poly, "outerBoundaryIs")) {
      shell = ring(firstGmlChild(b), feature);
    }
    for (Element b : gmlChildren(poly, "innerBoundaryIs")) {
      LinearRing hole = ring(firstGmlChild(b), feature);
      if (hole == null) {
        return null;
      }
      holes.add(hole);
    }
    if (shell == null) {
      return null;
    }
    return factory.createPolygon(shell, holes.toArray(LinearRing[]::new));
  }

  private LinearRing ring(Element ring, String feature) {
    if (ring == null) {
      return null;
    }
    Integer line = LocatedDom.line(ring);
    Coordinate[] coords = coordinates(ring, line, feature);
    if (coords == null) {
      return null;
    }
    if (coords.length > 0 && coords.length < 4) {
      error("fta.submission.gml.error.lr", "Line " + line
          + ": Linear Ring or Polygon does not close. Number of points must be 0 or greater than 3.",
          line, feature);
      return null;
    }
    if (coords.length > 0 && !coords[0].equals2D(coords[coords.length - 1])) {
      error("fta.submission.gml.error.lr", "Line " + line
          + ": Linear ring or polygon does not close. Points must form a closed line-string.",
          line, feature);
      return null;
    }
    return factory.createLinearRing(coords);
  }

  /** A ring's points, from {@code gml:coordinates} (with its cs/ts/decimal) or {@code gml:coord}s. */
  private Coordinate[] coordinates(Element ring, Integer line, String feature) {
    List<Coordinate> out = new ArrayList<>();
    Element coordinates = firstGml(ring, "coordinates");
    if (coordinates != null) {
      String cs = attr(coordinates, "cs", ",");
      String ts = attr(coordinates, "ts", " ");
      String decimal = attr(coordinates, "decimal", ".");
      String text = coordinates.getTextContent().trim();
      String tuplePattern = ts.isBlank() ? "\\s+" : java.util.regex.Pattern.quote(ts) + "+|\\s+";
      for (String tuple : text.split(tuplePattern)) {
        if (tuple.isBlank()) {
          continue;
        }
        String[] parts = tuple.split(java.util.regex.Pattern.quote(cs));
        Coordinate c = coordinate(parts, decimal);
        if (c == null) {
          error("fta.submission.gml.coord.invalid", "Line " + line
              + ": Error reading GML coordinates. '" + tuple + "' is not a coordinate.", line,
              feature);
          return null;
        }
        out.add(c);
      }
    } else {
      for (Element coord : gmlChildren(ring, "coord")) {
        Element x = firstGml(coord, "X");
        Element y = firstGml(coord, "Y");
        Coordinate c = x == null || y == null ? null
            : coordinate(new String[] {x.getTextContent(), y.getTextContent()}, ".");
        if (c == null) {
          error("fta.submission.gml.coord.invalid",
              "Line " + LocatedDom.line(coord) + ": Error reading GML coordinates.",
              LocatedDom.line(coord), feature);
          return null;
        }
        out.add(c);
      }
    }
    return out.toArray(Coordinate[]::new);
  }

  private static Coordinate coordinate(String[] parts, String decimal) {
    if (parts.length < 2 || parts.length > 3) {
      return null;
    }
    try {
      double x = Double.parseDouble(parts[0].trim().replace(decimal, "."));
      double y = Double.parseDouble(parts[1].trim().replace(decimal, "."));
      return new Coordinate(x, y);
    } catch (NumberFormatException e) {
      return null;
    }
  }

  /** ESF's order: topology, reprojection with precision reduction, inside BC. */
  private Geometry validate(Geometry g, int srid, Integer line, String feature) {
    if (g.isEmpty()) {
      return g;
    }
    if (!topologyOk(g, line, feature)) {
      return null;
    }
    Geometry albers;
    try {
      albers = srid == BC_ALBERS ? g.copy() : reproject(g, srid);
    } catch (RuntimeException e) {
      error("fta.submission.gml.coord.system.invalid", "Line " + line + ": coordinate system EPSG:"
          + srid + " cannot be converted to BC Albers.", line, feature);
      return null;
    }
    albers = GeometryPrecisionReducer.reduce(albers, PRECISION);
    albers.setSRID(BC_ALBERS);
    if (!topologyOk(albers, line, feature)) {
      return null;
    }
    if (!BC_ENVELOPE.contains(albers.getEnvelopeInternal())) {
      error(null, "Line " + line + ": Geometry's envelope is not within British Columbia's envelope.",
          line, feature);
      return null;
    }
    return albers;
  }

  private boolean topologyOk(Geometry g, Integer line, String feature) {
    TopologyValidationError err = new IsValidOp(g).getValidationError();
    if (err == null) {
      return true;
    }
    Coordinate c = err.getCoordinate();
    String at = c == null ? "" : " at the following coordinates: '" + c.x + ", " + c.y + "'";
    String what = switch (err.getErrorType()) {
      case TopologyValidationError.SELF_INTERSECTION,
           TopologyValidationError.RING_SELF_INTERSECTION -> "Self intersecting Linear Ring or Polygon";
      case TopologyValidationError.HOLE_OUTSIDE_SHELL -> "Polygon's hole lies outside of its shell";
      case TopologyValidationError.DISCONNECTED_INTERIOR -> "Polygon has a disconnected interior";
      case TopologyValidationError.NESTED_HOLES -> "Polygon has nested holes";
      case TopologyValidationError.NESTED_SHELLS -> "Polygon has nested shells";
      default -> err.getMessage();
    };
    error(null, "Line " + line + ": " + what + at + ".", line, feature);
    return false;
  }

  private static Geometry reproject(Geometry g, int srid) {
    CoordinateTransform t = TRANSFORMS.computeIfAbsent(srid, s -> {
      CRSFactory crs = new CRSFactory();
      return new CoordinateTransformFactory().createTransform(
          crs.createFromName("EPSG:" + s), crs.createFromName("EPSG:" + BC_ALBERS));
    });
    Geometry out = g.copy();
    out.apply(new CoordinateSequenceFilter() {
      @Override
      public void filter(CoordinateSequence seq, int i) {
        ProjCoordinate p = t.transform(new ProjCoordinate(seq.getX(i), seq.getY(i)),
            new ProjCoordinate());
        seq.setOrdinate(i, 0, p.x);
        seq.setOrdinate(i, 1, p.y);
      }

      @Override
      public boolean isDone() {
        return false;
      }

      @Override
      public boolean isGeometryChanged() {
        return true;
      }
    });
    return out;
  }

  private void error(String code, String message, Integer line, String feature) {
    issues.add(new SubmissionIssue(Stage.GEOMETRY, Severity.ERROR, code, message, line, null,
        application, feature));
  }

  private static String attr(Element el, String name, String dflt) {
    String v = el.getAttribute(name);
    return v.isEmpty() ? dflt : v;
  }

  static Element firstGmlChild(Element parent) {
    for (Node n = parent.getFirstChild(); n != null; n = n.getNextSibling()) {
      if (n instanceof Element e && GML.equals(e.getNamespaceURI())) {
        return e;
      }
    }
    return null;
  }

  private static Element firstGml(Element parent, String local) {
    List<Element> found = gmlChildren(parent, local);
    return found.isEmpty() ? null : found.get(0);
  }

  private static List<Element> gmlChildren(Element parent, String local) {
    List<Element> out = new ArrayList<>();
    for (Node n = parent.getFirstChild(); n != null; n = n.getNextSibling()) {
      if (n instanceof Element e && GML.equals(e.getNamespaceURI())
          && local.equals(e.getLocalName())) {
        out.add(e);
      }
    }
    return out;
  }
}
