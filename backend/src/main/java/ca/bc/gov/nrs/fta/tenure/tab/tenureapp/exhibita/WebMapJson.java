package ca.bc.gov.nrs.fta.tenure.tab.tenureapp.exhibita;

import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.exhibita.MapGraphic.LineSymbol;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.exhibita.MapGraphic.PolygonSymbol;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.exhibita.MapGraphic.Rgba;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.exhibita.MapGraphic.TextSymbol;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.List;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.Envelope;

/**
 * The ArcGIS web map legacy FTASVC posted (JsonMap.getJson): the FTA base map for the scale, one
 * acetate operational layer holding each graphic as its own feature-collection layer, the map
 * extent and scale, and the export size.
 *
 * <p>Two departures from legacy, both in what the service is asked to draw:
 *
 * <ul>
 *   <li>Legacy also listed the base map as an operational layer whose {@code visibleLayers} were
 *       every layer but id 10 ("retired tenure roads" when written). In today's FTA base maps id
 *       10 is <em>Range</em>, so that list would hide range tenures; the base map is sent once,
 *       with its own layer visibility.
 *   <li>{@code dpi} is {@value #DPI}, not 72: the image is {@code scaleFactor} (2) times the
 *       printed size in pixels and placed at 50% (as legacy did), so at 144 dpi the printed map is
 *       at the scale the header states. At 72 dpi it printed at half that scale.
 * </ul>
 */
public final class WebMapJson {

  /** Pixels per inch of the exported image: legacy's 72 × its scaleFactor of 2. */
  public static final int DPI = 144;

  private static final ObjectMapper JSON = new ObjectMapper();
  private static final int WKID = 3005;

  private WebMapJson() {}

  /**
   * @param baseMapUrl the FTA base map for this scale
   * @param graphics the acetate layer, drawn in order
   * @param extent the area to centre on (legacy's zoomToExtent)
   * @param scale the map scale (legacy's imageScale × scaleFactor)
   * @param width the image width in pixels
   * @param height the image height in pixels
   */
  public static String build(
      String baseMapUrl,
      List<MapGraphic> graphics,
      Envelope extent,
      int scale,
      int width,
      int height) {
    ObjectNode map = JSON.createObjectNode();

    ArrayNode operational = map.putArray("operationalLayers");
    if (!graphics.isEmpty()) {
      ArrayNode layers = operational.addObject().putObject("featureCollection").putArray("layers");
      for (MapGraphic g : graphics) {
        layers.add(layer(g));
      }
    }

    ObjectNode baseMap = map.putObject("baseMap");
    baseMap.put("title", "Shared Imagery Basemap");
    baseMap.putArray("baseMapLayers").addObject().put("url", baseMapUrl);

    ObjectNode mapOptions = map.putObject("mapOptions");
    ObjectNode e = mapOptions.putObject("extent");
    e.put("xmin", extent.getMinX());
    e.put("ymin", extent.getMinY());
    e.put("xmax", extent.getMaxX());
    e.put("ymax", extent.getMaxY());
    e.putObject("spatialReference").put("wkid", WKID);
    mapOptions.put("scale", scale);

    ObjectNode export = map.putObject("exportOptions");
    export.put("dpi", DPI);
    export.putArray("outputSize").add(width).add(height);

    ObjectNode layout = map.putObject("layoutOptions");
    layout.put("authorText", "FTA Application");
    layout.put("copyrightText", "Copyright BC Gov");
    ObjectNode scaleBar = layout.putObject("scaleBarOptions");
    scaleBar.put("metricUnit", "kilometers");
    scaleBar.put("metricLabel", "km");

    return map.toString();
  }

  private static ObjectNode layer(MapGraphic graphic) {
    ObjectNode layer = JSON.createObjectNode();
    ObjectNode definition = layer.putObject("layerDefinition");
    definition.put("name", "TEST");
    ObjectNode featureSet = JSON.createObjectNode();
    ObjectNode feature = JSON.createObjectNode();
    switch (graphic) {
      case MapGraphic.Polygon p -> {
        definition.put("geometryType", "esriGeometryPolygon");
        renderer(definition, polygonSymbol(p.symbol()));
        featureSet.put("geometryType", "esriGeometryPolygon");
        ObjectNode geometry = feature.putObject("geometry");
        ArrayNode rings = geometry.putArray("rings");
        for (List<Coordinate> ring : p.rings()) {
          rings.add(points(ring));
        }
        geometry.putObject("spatialReference").put("wkid", WKID);
      }
      case MapGraphic.Line l -> {
        definition.put("geometryType", "esriGeometryPolyline");
        renderer(definition, lineSymbol(l.symbol()));
        featureSet.put("geometryType", "esriGeometryPolyline");
        ObjectNode geometry = feature.putObject("geometry");
        geometry.putArray("paths").add(points(l.path()));
        geometry.putObject("spatialReference").put("wkid", WKID);
      }
      case MapGraphic.Text t -> {
        definition.put("geometryType", "esriGeometryPoint");
        featureSet.put("geometryType", "esriGeometryPoint");
        feature.set("symbol", textSymbol(t.symbol(), t.text()));
        ObjectNode geometry = feature.putObject("geometry");
        geometry.put("x", t.x());
        geometry.put("y", t.y());
        geometry.putObject("spatialReference").put("wkid", WKID);
      }
    }
    featureSet.putArray("features").add(feature);
    layer.set("featureSet", featureSet);
    return layer;
  }

  private static void renderer(ObjectNode definition, ObjectNode symbol) {
    ObjectNode renderer = definition.putObject("drawingInfo").putObject("renderer");
    renderer.put("type", "simple");
    renderer.set("symbol", symbol);
  }

  private static ArrayNode points(List<Coordinate> coordinates) {
    ArrayNode points = JSON.createArrayNode();
    for (Coordinate c : coordinates) {
      points.addArray().add(c.x).add(c.y);
    }
    return points;
  }

  static ObjectNode polygonSymbol(PolygonSymbol s) {
    ObjectNode symbol = JSON.createObjectNode();
    symbol.put("type", "esriSFS");
    symbol.put("style", "esriSFSSolid");
    symbol.set("color", color(s.fill()));
    ObjectNode outline = symbol.putObject("outline");
    outline.put("type", "esriSLS");
    outline.put("style", "esriSLSSolid");
    outline.set("color", color(s.outline()));
    outline.put("width", s.outlineWidth());
    return symbol;
  }

  static ObjectNode lineSymbol(LineSymbol s) {
    ObjectNode symbol = JSON.createObjectNode();
    symbol.put("type", "esriSLS");
    symbol.put("style", "esriSLSSolid");
    symbol.set("color", color(s.color()));
    symbol.put("width", s.width());
    return symbol;
  }

  static ObjectNode textSymbol(TextSymbol s, String text) {
    ObjectNode symbol = JSON.createObjectNode();
    symbol.put("type", "esriTS");
    symbol.set("color", color(s.color()));
    symbol.put("verticalAlignment", s.verticalAlignment());
    symbol.put("horizontalAlignment", s.horizontalAlignment());
    symbol.put("rightToLeft", false);
    symbol.put("angle", 0);
    symbol.put("xoffset", 0);
    symbol.put("yoffset", 0);
    symbol.put("kerning", true);
    ObjectNode font = symbol.putObject("font");
    font.put("family", s.fontFamily());
    font.put("size", s.fontSize());
    font.put("style", "normal");
    font.put("weight", s.fontWeight());
    font.put("decoration", "none");
    symbol.put("text", text);
    return symbol;
  }

  private static ArrayNode color(Rgba c) {
    return JSON.createArrayNode().add(c.r()).add(c.g()).add(c.b()).add(c.a());
  }
}
