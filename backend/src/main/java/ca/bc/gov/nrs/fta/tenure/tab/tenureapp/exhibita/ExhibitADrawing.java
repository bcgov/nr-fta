package ca.bc.gov.nrs.fta.tenure.tab.tenureapp.exhibita;

import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.exhibita.MapGraphic.Symbols;
import java.util.ArrayList;
import java.util.List;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.Envelope;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.LineString;
import org.locationtech.jts.geom.MultiLineString;
import org.locationtech.jts.geom.MultiPolygon;
import org.locationtech.jts.geom.Polygon;
import org.locationtech.jts.linearref.LengthIndexedLine;
import org.locationtech.jts.simplify.TopologyPreservingSimplifier;

/**
 * One map's acetate layer, drawn as legacy FTASVC's ImageRenderer drew it: feature polygons and
 * lines, the numbered point-of-commencement (PofC) and point-of-termination (PofT) arrows turned
 * to the side free of the feature, and the labels. Marker and label sizes are legacy's, in ground
 * metres proportional to the map scale.
 */
public final class ExhibitADrawing {

  /** Legacy's {@code simplifierThreshold}: geometries with more points are weeded. */
  static final int SIMPLIFIER_THRESHOLD = 2000;

  /** Legacy's {@code labelOffset}: pixels between label lines. */
  static final int LABEL_OFFSET_PIXELS = 13;

  private static final double STARTING_POC_DEG = 0;
  private static final double OFFSET_POC_DEG = 160;
  private static final int MAX_LABEL_MOVES = 200;

  private static final GeometryFactory GEOMETRY = new GeometryFactory();

  private final ExhibitAPage.Fit fit;
  private final double scale;
  private final List<MapGraphic> graphics = new ArrayList<>();
  private int pocNumber = 1;
  private int potNumber = 1;

  public ExhibitADrawing(ExhibitAPage.Fit fit) {
    this.fit = fit;
    this.scale = fit.scale();
  }

  public List<MapGraphic> graphics() {
    return List.copyOf(graphics);
  }

  public ExhibitAPage.Fit fit() {
    return fit;
  }

  /** A polygonal feature: its outline (exterior rings), as legacy's getPolygonObj. */
  public ExhibitADrawing polygon(Geometry g) {
    List<List<Coordinate>> rings = new ArrayList<>();
    for (int i = 0; i < g.getNumGeometries(); i++) {
      if (g.getGeometryN(i) instanceof Polygon p) {
        rings.add(List.of(p.getExteriorRing().getCoordinates()));
      }
    }
    if (!rings.isEmpty()) {
      graphics.add(new MapGraphic.Polygon(rings, Symbols.FEATURE));
    }
    return this;
  }

  /** A linear feature: each path (legacy addLineObjects, not retired). */
  public ExhibitADrawing line(Geometry g) {
    for (int i = 0; i < g.getNumGeometries(); i++) {
      if (g.getGeometryN(i) instanceof LineString l) {
        graphics.add(new MapGraphic.Line(List.of(l.getCoordinates()), Symbols.LINE));
      }
    }
    return this;
  }

  /**
   * Labels stacked down from a point (legacy addTextObjects): blank lines are skipped, each line
   * {@link #LABEL_OFFSET_PIXELS} pixels (at the image's metres per pixel) below the last.
   */
  public ExhibitADrawing labels(List<String> labels, Coordinate at) {
    double offset = fit.metersPerPixel() * LABEL_OFFSET_PIXELS;
    double y = at.y;
    for (String label : labels) {
      if (label != null && !label.isEmpty()) {
        graphics.add(new MapGraphic.Text(label, at.x, y, Symbols.TEXT));
        y -= offset;
      }
    }
    return this;
  }

  /** The centre of a geometry's envelope, where legacy put a polygon's label. */
  public static Coordinate centre(Geometry g) {
    Envelope e = g.getEnvelopeInternal();
    return new Coordinate(e.centre().x, e.centre().y);
  }

  /**
   * The PofC (and, for a line, PofT) markers (legacy addPofC): a polygon's first vertex, plus
   * for a multipolygon the start of each further ring; a line's first and last vertex.
   *
   * @param numbered "PofC1", "PofC2"… (continuing across features), or plain "PofC"
   */
  public ExhibitADrawing pofc(Geometry geom, boolean numbered) {
    Coordinate[] coords = geom.getCoordinates();
    if (coords.length == 0) {
      return this;
    }
    List<Coordinate> pofcs = new ArrayList<>();
    List<Coordinate> pofts = new ArrayList<>();
    if (geom instanceof MultiPolygon) {
      pofcs.addAll(ringStarts(coords));
    } else if (geom instanceof Polygon) {
      pofcs.add(coords[0]);
    } else if (geom instanceof LineString || geom instanceof MultiLineString) {
      pofcs.add(coords[0]);
      pofts.add(coords[coords.length - 1]);
    }
    for (Coordinate p : pofcs) {
      double deg = Math.toRadians(bestAngle(geom, p, false));
      graphics.add(new MapGraphic.Polygon(List.of(pofcArrow(p, deg)), Symbols.POFC));
      graphics.add(markerText(numbered ? "PofC" + pocNumber : "PofC", p, deg));
      pocNumber++;
    }
    for (Coordinate p : pofts) {
      double deg = Math.toRadians(bestAngle(geom, p, true));
      graphics.add(new MapGraphic.Polygon(List.of(poftArrow(p, deg)), Symbols.POFT));
      graphics.add(markerText(numbered ? "PofT" + potNumber : "PofT", p, deg));
      potNumber++;
    }
    return this;
  }

  /**
   * The vertices that start a ring: the first, then the one after each repeat of the last start
   * (legacy's walk of {@code getCoordinates()}, holes included).
   */
  static List<Coordinate> ringStarts(Coordinate[] coords) {
    List<Coordinate> starts = new ArrayList<>();
    starts.add(coords[0]);
    for (int i = 1; i < coords.length; i++) {
      if (coords[i].equals2D(starts.get(starts.size() - 1)) && i + 1 != coords.length) {
        i++;
        starts.add(coords[i]);
      }
    }
    return starts;
  }

  /** Legacy createPofC: an arrow pointing at the vertex, opening out at {@code deg}. */
  List<Coordinate> pofcArrow(Coordinate p, double deg) {
    double rMid = 0.0040 * scale;
    double rLong = 0.0056 * scale;
    double rShort = .01;
    Coordinate tip = at(p, deg, rShort);
    return List.of(tip,
        at(p, deg + Math.toRadians(25), rLong),
        at(p, deg, rMid),
        at(p, deg - Math.toRadians(25), rLong),
        tip);
  }

  /** Legacy createPofT: a triangle pointing at the vertex. */
  List<Coordinate> poftArrow(Coordinate p, double deg) {
    double rLong = 0.0056 * scale;
    double rShort = .01;
    Coordinate tip = at(p, deg, rShort);
    return List.of(tip,
        at(p, deg + Math.toRadians(25), rLong),
        at(p, deg - Math.toRadians(25), rLong),
        tip);
  }

  private static Coordinate at(Coordinate p, double deg, double r) {
    return new Coordinate(p.x + Math.cos(deg) * r, p.y + Math.sin(deg) * r);
  }

  /**
   * Legacy getBestPofC: turned a degree at a time from 0 to 360, the middle of the first run of
   * angles at which the marker clears the feature (179 when it never touches it).
   */
  int bestAngle(Geometry geom, Coordinate p, boolean pot) {
    double start = Math.toRadians(STARTING_POC_DEG);
    boolean lastIntersect = geom.intersects(
        marker(pot ? poftArrow(p, start) : pofcArrow(p, start)));
    int count = 0;
    int startDeg = -1;
    boolean found = false;
    for (int i = 0; i <= 360; i++) {
      double deg = start + Math.toRadians(i);
      boolean intersects = geom.intersects(marker(pot ? poftArrow(p, deg) : pofcArrow(p, deg)));
      if (!intersects) {
        count++;
        if (lastIntersect && !found) {
          startDeg = i;
          found = true;
        }
        lastIntersect = false;
      } else {
        lastIntersect = true;
      }
    }
    return startDeg + count / 2;
  }

  private static Polygon marker(List<Coordinate> ring) {
    return GEOMETRY.createPolygon(ring.toArray(Coordinate[]::new));
  }

  /** Legacy setPofCText: beyond the arrow, nudged left or right by quadrant. */
  MapGraphic.Text markerText(String text, Coordinate p, double deg) {
    double xOffsetTextSize = 0.004 * scale;
    double x = p.x + Math.cos(deg) * 0.00590 * scale;
    double y = p.y + Math.sin(deg) * 0.00590 * scale;
    double d = Math.toDegrees(deg);
    while (d > 360) {
      d -= 360;
    }
    boolean left = d >= 90 && d <= 270;
    return new MapGraphic.Text(text, left ? x - xOffsetTextSize : x + xOffsetTextSize, y,
        Symbols.TEXT);
  }

  /**
   * A line's boxed label with a leader to the line's midpoint (legacy addTextLineObjects): tried
   * at the midpoint, then in each quadrant around it, further out each round, until the box
   * clears everything drawn so far. Nothing is drawn when every label line is blank (legacy drew
   * an empty, zero-width box).
   */
  public ExhibitADrawing lineLabel(Geometry geom, List<String> labels) {
    if (labels.stream().allMatch(l -> l == null || l.isBlank())) {
      return this;
    }
    double labelPosX = 0.018 * scale;
    double labelPosY = 0.012 * scale;
    double labelWidth = labelWidth(labels) * scale;
    double labelHeight = 0.0050 * scale;
    LengthIndexedLine index = new LengthIndexedLine(geom);
    Coordinate centre = index.extractPoint(geom.getLength() / 2);
    double x = centre.x;
    double y = centre.y;
    int lines = labels.size();
    Envelope box = new Envelope(x - labelWidth, x + labelWidth,
        y - labelHeight * (lines - 1) - 0.0006 * scale, y + labelHeight);
    double[] ys = new double[lines];
    for (int i = 0; i < lines; i++) {
      ys[i] = y;
    }
    int quadrant = 1;
    int moves = 0;
    while (moves < MAX_LABEL_MOVES && intersectsAny(box)) {
      moves++;
      quadrant++;
      switch (quadrant) {
        case 1 -> {
          x = centre.x + labelPosX;
          y = centre.y + labelPosY;
        }
        case 2 -> {
          x = centre.x - labelPosX;
          y = centre.y + labelPosY;
        }
        case 3 -> {
          x = centre.x + labelPosX;
          y = centre.y - labelPosY;
        }
        case 4 -> {
          x = centre.x - labelPosX;
          y = centre.y - labelPosY;
        }
        default -> {
          // Legacy's fifth try: further out, round again (its quadrant 0 kept the last place).
          labelPosX += 0.01 * scale;
          labelPosY += 0.01 * scale;
          quadrant = 0;
        }
      }
      box = new Envelope(x - labelWidth, x + labelWidth,
          y - labelHeight * lines - 0.0003 * scale, y);
      double ty = y;
      for (int i = 0; i < lines; i++) {
        ys[i] = ty;
        ty -= labelHeight;
      }
    }
    List<Coordinate> ring = List.of(
        new Coordinate(box.getMinX(), box.getMinY()),
        new Coordinate(box.getMaxX(), box.getMinY()),
        new Coordinate(box.getMaxX(), box.getMaxY()),
        new Coordinate(box.getMinX(), box.getMaxY()),
        new Coordinate(box.getMinX(), box.getMinY()));
    graphics.add(new MapGraphic.Polygon(List.of(ring), Symbols.LINE_LABEL_BOX));
    Coordinate closest = ring.get(0);
    for (Coordinate c : ring) {
      if (c.distance(centre) < closest.distance(centre)) {
        closest = c;
      }
    }
    graphics.add(new MapGraphic.Line(List.of(closest, centre), Symbols.LEADER));
    for (int i = 0; i < lines; i++) {
      graphics.add(new MapGraphic.Text(labels.get(i), x, ys[i], Symbols.TEXT));
    }
    return this;
  }

  /** Legacy getLabelWidth: 1.4 mm per character of the longest line. */
  static double labelWidth(List<String> labels) {
    int length = 0;
    for (String l : labels) {
      length = Math.max(length, l == null ? 0 : l.length());
    }
    return 0.0014 * length;
  }

  private boolean intersectsAny(Envelope box) {
    Geometry b = GEOMETRY.toGeometry(box);
    for (MapGraphic g : graphics) {
      boolean hit = switch (g) {
        case MapGraphic.Polygon p -> p.rings().stream().anyMatch(
            r -> r.size() >= 4 && marker(r).intersects(b));
        case MapGraphic.Line l -> l.path().size() >= 2
            && GEOMETRY.createLineString(l.path().toArray(Coordinate[]::new)).intersects(b);
        case MapGraphic.Text t -> box.contains(t.x(), t.y());
      };
      if (hit) {
        return true;
      }
    }
    return false;
  }

  /**
   * Legacy applySimplification: above {@link #SIMPLIFIER_THRESHOLD} points, weeded to about a
   * pixel (topology preserved).
   */
  public static Geometry simplify(Geometry g, int imageWidth, int imageHeight) {
    if (g == null || g.getNumPoints() <= SIMPLIFIER_THRESHOLD) {
      return g;
    }
    Envelope e = g.getEnvelopeInternal();
    double x = imageWidth == 0 ? 0 : e.getWidth() / imageWidth;
    double y = imageHeight == 0 ? 0 : e.getHeight() / imageHeight;
    Geometry result = TopologyPreservingSimplifier.simplify(g, Math.min(x, y));
    result.setSRID(g.getSRID());
    return result;
  }
}
