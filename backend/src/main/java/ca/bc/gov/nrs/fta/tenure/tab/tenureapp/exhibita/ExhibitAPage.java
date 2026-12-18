package ca.bc.gov.nrs.fta.tenure.tab.tenureapp.exhibita;

import java.util.List;
import java.util.Locale;

/**
 * The ten Exhibit A page layouts: ANSI A to E, landscape or portrait. Map image sizes are legacy
 * FTASVC's render properties (Services.xml {@code ALX}/{@code ALY}…); everything else is
 * {@code fop-exhibita.xsl}'s variables for that size and orientation. Lengths in centimetres,
 * fonts in points.
 */
public enum ExhibitAPage {
  A_LANDSCAPE("A", 'L', 27.94, 21.59, 1, 4, 5.5, 3, 15.7, 6, 1.05, 0.5, 5.5, 0.5, 4, 5,
      20, 15.59, 14, 7, 10, 7, 4000),
  A_PORTRAIT("A", 'P', 21.59, 27.94, 1, 4, 4.5, 3, 11, 4, 1.05, 0.5, 4.5, 0.2, 4, 4,
      14.5, 21.94, 14, 6, 10, 6, 2900),
  B_LANDSCAPE("B", 'L', 43.18, 27.94, 1.5, 5, 6, 4, 25.7, 8.5, 1.35, 0.5, 5.5, 0.5, 4.5, 5,
      33.7, 19.94, 16, 9, 12, 8, 6800),
  B_PORTRAIT("B", 'P', 27.94, 43.18, 1.5, 4.5, 4.5, 4, 14, 5, 1.35, 0.5, 4.5, 0.2, 4, 4,
      20, 35.68, 16, 7, 11, 7, 4100),
  C_LANDSCAPE("C", 'L', 55.88, 43.18, 1.5, 7, 6.5, 5, 35, 11, 1.65, 0.75, 6.5, 0.5, 5, 5,
      45.5, 33.18, 26, 12, 13, 9, 9000),
  C_PORTRAIT("C", 'P', 43.18, 55.88, 1.5, 7, 6.5, 5, 24, 9, 1.65, 0.75, 6.5, 0.2, 5, 5,
      33, 45.88, 26, 12, 13, 9, 6600),
  D_LANDSCAPE("D", 'L', 86.36, 55.88, 1.5, 8, 7.5, 6, 55, 19, 1.9, 0.75, 7.5, 0.5, 6, 6,
      75, 44.88, 30, 12, 13, 10, 15000),
  D_PORTRAIT("D", 'P', 55.88, 86.36, 1.5, 8, 7.5, 6, 34, 10.5, 1.9, 0.75, 7.5, 0.5, 6, 6,
      44.75, 75.36, 30, 12, 13, 10, 8950),
  E_LANDSCAPE("E", 'L', 111.76, 86.36, 2, 9, 8.5, 7, 75, 22, 1.95, 0.75, 8.5, 0.5, 7, 7,
      98.5, 73.36, 36, 14, 16, 10, Double.MAX_VALUE),
  E_PORTRAIT("E", 'P', 86.36, 111.76, 2, 9, 8.5, 7, 54, 18.5, 1.95, 0.75, 8.5, 0.5, 6, 6,
      73, 98.76, 36, 14, 16, 10, Double.MAX_VALUE);

  /** Legacy's {@code featureMargin}: what a fitted feature leaves around itself, cm. */
  static final double FEATURE_MARGIN_CM = 1.0;

  /** Legacy's {@code recommendedScales}, ascending. */
  static final List<Integer> RECOMMENDED_SCALES =
      List.of(5000, 10000, 15000, 20000, 30000, 50000, 75000, 100000);

  /** Legacy's {@code scaleFactor}: the image is this many times its printed size in pixels. */
  static final int SCALE_FACTOR = 2;

  /** Legacy's {@code dpi}. */
  static final int DPI = 72;

  /** Legacy's {@code metersPerInch} (sic, .0245): metres per pixel = imageScale × this ÷ dpi. */
  static final double METERS_PER_INCH = 0.0245;

  final String size;
  final char orientation;
  final float pageWidth;
  final float pageHeight;
  final float margin;
  final float headerExtent;
  final float sideExtent;
  final float logoWidth;
  final float titleWidth;
  final float exaWidth;
  final float sideMarginTop;
  final float sideSpacer;
  final float sideWidth;
  final float legendPad;
  final float legendWidth;
  final float tocWidth;
  final float imageWidth;
  final float imageHeight;
  final float titleFont;
  final float headerFont;
  final float sideTitleFont;
  final float tocFont;
  /** Legacy's {@code <size><orientation>Max}: a feature wider than this, in metres, goes up. */
  final double maxGroundWidth;

  ExhibitAPage(String size, char orientation, double pageWidth, double pageHeight,
      double margin, double headerExtent, double sideExtent, double logoWidth, double titleWidth,
      double exaWidth, double sideMarginTop, double sideSpacer, double sideWidth,
      double legendPad, double legendWidth, double tocWidth, double imageWidth,
      double imageHeight, float titleFont, float headerFont, float sideTitleFont, float tocFont,
      double maxGroundWidth) {
    this.size = size;
    this.orientation = orientation;
    this.pageWidth = (float) pageWidth;
    this.pageHeight = (float) pageHeight;
    this.margin = (float) margin;
    this.headerExtent = (float) headerExtent;
    this.sideExtent = (float) sideExtent;
    this.logoWidth = (float) logoWidth;
    this.titleWidth = (float) titleWidth;
    this.exaWidth = (float) exaWidth;
    this.sideMarginTop = (float) sideMarginTop;
    this.sideSpacer = (float) sideSpacer;
    this.sideWidth = (float) sideWidth;
    this.legendPad = (float) legendPad;
    this.legendWidth = (float) legendWidth;
    this.tocWidth = (float) tocWidth;
    this.imageWidth = (float) imageWidth;
    this.imageHeight = (float) imageHeight;
    this.titleFont = titleFont;
    this.headerFont = headerFont;
    this.sideTitleFont = sideTitleFont;
    this.tocFont = tocFont;
    this.maxGroundWidth = maxGroundWidth;
  }

  /** IMAGE_MAP_SIZE_CODE: A to E. */
  public String sizeCode() {
    return size;
  }

  /** IMAGE_ORIENTATION_CODE: L or P. */
  public String orientationCode() {
    return String.valueOf(orientation);
  }

  public boolean landscape() {
    return orientation == 'L';
  }

  /** The map image's width in pixels: legacy's {@code dpi/2.54 × cm × scaleFactor}. */
  public int imagePixelWidth() {
    return pixels(imageWidth);
  }

  /** The map image's height in pixels. */
  public int imagePixelHeight() {
    return pixels(imageHeight);
  }

  private static int pixels(double cm) {
    return (int) (DPI / 2.54 * cm * SCALE_FACTOR);
  }

  /**
   * The page for a size code and orientation code.
   *
   * @throws IllegalArgumentException for anything but A–E and L/P
   */
  public static ExhibitAPage of(String size, String orientation) {
    String s = size == null ? "" : size.trim().toUpperCase(Locale.ROOT);
    String o = orientation == null ? "" : orientation.trim().toUpperCase(Locale.ROOT);
    for (ExhibitAPage p : values()) {
      if (p.size.equals(s) && o.equals(String.valueOf(p.orientation))) {
        return p;
      }
    }
    throw new IllegalArgumentException("Not an Exhibit A page: " + size + " " + orientation);
  }

  /** A page and the map scale to draw at. */
  public record Fit(ExhibitAPage page, int scale) {

    /** Legacy's {@code imageScale}: the scale ÷ scaleFactor, stored as IMAGE_SCALE. */
    public int imageScale() {
      return scale / SCALE_FACTOR;
    }

    /** METERS_PER_PIXEL as legacy stored it: imageScale × .0245 ÷ 72, to three decimals. */
    public double metersPerPixel() {
      return Math.round(imageScale() * METERS_PER_INCH / DPI * 1000d) / 1000d;
    }
  }

  /**
   * A feature page (legacy PDFRenderer.getBestScaleNoSize, without the preferred scale): wider
   * than tall is landscape; the size goes by the width against each size's maximum; the scale is
   * what fits the larger side less the feature margin, rounded up to a recommended scale (the
   * largest when none is big enough).
   */
  public static Fit forFeature(double width, double height) {
    boolean landscape = width > height;
    ExhibitAPage page = null;
    for (ExhibitAPage p : values()) {
      if (p.landscape() == landscape && width < p.maxGroundWidth) {
        page = p;
        break;
      }
    }
    if (page == null) {
      page = landscape ? E_LANDSCAPE : E_PORTRAIT;
    }
    double scale = width / page.imageWidth > height / page.imageHeight
        ? width / ((page.imageWidth - FEATURE_MARGIN_CM) / 100)
        : height / ((page.imageHeight - FEATURE_MARGIN_CM) / 100);
    int chosen = RECOMMENDED_SCALES.get(RECOMMENDED_SCALES.size() - 1);
    for (int s : RECOMMENDED_SCALES) {
      if (scale <= s) {
        chosen = s;
        break;
      }
    }
    return new Fit(page, chosen);
  }
}
