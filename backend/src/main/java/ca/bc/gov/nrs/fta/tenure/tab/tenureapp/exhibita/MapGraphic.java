package ca.bc.gov.nrs.fta.tenure.tab.tenureapp.exhibita;

import java.util.List;
import org.locationtech.jts.geom.Coordinate;

/**
 * One object on the map's acetate layer (legacy FTASVC's {@code JsonAcetateObject}s): a polygon,
 * a line or a text label, in BC Albers (EPSG:3005) metres, with its symbol.
 */
public sealed interface MapGraphic {

  /** An RGB colour and its alpha (legacy JsonColor: alpha = 255 × "transparency"). */
  record Rgba(int r, int g, int b, int a) {
    static Rgba of(int r, int g, int b) {
      return new Rgba(r, g, b, 255);
    }
  }

  /** esriSFS: fill and outline. */
  record PolygonSymbol(Rgba fill, Rgba outline, int outlineWidth) {}

  /** esriSLS. */
  record LineSymbol(Rgba color, int width) {}

  /** esriTS. */
  record TextSymbol(
      Rgba color,
      String horizontalAlignment,
      String verticalAlignment,
      String fontFamily,
      int fontSize,
      String fontWeight) {}

  /** A polygon: its exterior rings only, as legacy's JsonPolygon sent them. */
  record Polygon(List<List<Coordinate>> rings, PolygonSymbol symbol) implements MapGraphic {}

  /** A line: one path. */
  record Line(List<Coordinate> path, LineSymbol symbol) implements MapGraphic {}

  /** A text label at a point. */
  record Text(String text, double x, double y, TextSymbol symbol) implements MapGraphic {}

  /** Legacy FTASVC's render symbols (Services.xml render agent properties). */
  final class Symbols {

    private Symbols() {}

    /** fillColor 255,0,0 at fillTransparency 0.0; boundColor 0,0,0, width 3, solid. */
    static final PolygonSymbol FEATURE =
        new PolygonSymbol(new Rgba(255, 0, 0, 0), Rgba.of(0, 0, 0), 3);

    /** linearColor 0,0,0, width 2, solid. */
    static final LineSymbol LINE = new LineSymbol(Rgba.of(0, 0, 0), 2);

    /** The PofC marker: fill 124,209,129, black outline width 1. */
    static final PolygonSymbol POFC =
        new PolygonSymbol(Rgba.of(124, 209, 129), Rgba.of(0, 0, 0), 1);

    /** The PofT marker: fill 219,115,115, black outline width 1. */
    static final PolygonSymbol POFT =
        new PolygonSymbol(Rgba.of(219, 115, 115), Rgba.of(0, 0, 0), 1);

    /** A line label's box: fill 245,245,245, JsonSimplePolygonSymbol's default grey outline. */
    static final PolygonSymbol LINE_LABEL_BOX =
        new PolygonSymbol(Rgba.of(245, 245, 245), Rgba.of(110, 110, 110), 1);

    /** A line label's leader: black, width 1. */
    static final LineSymbol LEADER = new LineSymbol(Rgba.of(0, 0, 0), 1);

    /** txtColor 0,0,0; centre / top; Arial 12 bold. */
    static final TextSymbol TEXT =
        new TextSymbol(Rgba.of(0, 0, 0), "center", "top", "Arial", 12, "bold");
  }
}
