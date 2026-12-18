package ca.bc.gov.nrs.fta.tenure.tab.tenureapp.exhibita;

import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.exhibita.ExhibitAComposer.MapPage;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.exhibita.ExhibitAModel.Comment;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.exhibita.ExhibitAModel.Header;
import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.Image;
import com.lowagie.text.Phrase;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.BaseFont;
import com.lowagie.text.pdf.ColumnText;
import com.lowagie.text.pdf.PdfContentByte;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.List;

/**
 * The Exhibit A PDF, laid out as legacy FTASVC's {@code fop-exhibita.xsl} with its OpenPDF
 * overlay (PDFRenderer.addImageToPDF), for each ANSI size and orientation ({@link ExhibitAPage}):
 *
 * <ul>
 *   <li>the header: the BC logo, "Province of British Columbia" and "EXHIBIT A", then the
 *       four-column table — MAP OF; forest region and district; TSA and land district; pulpwood
 *       agreement; management unit type and number; ESF submission id and BCGS mapsheet; scale,
 *       ANSI size and area (or length); UTM zone and NAD; drawn by and date;
 *   <li>the map image in the lower left, inside the page margin, at 50% (it is rendered at twice
 *       the printed size), framed by a 1 pt line, the north arrow in its top right corner;
 *   <li>the side column: "Legend", the legend image, and the table of coordinates;
 *   <li>when the application has adjudication comments, a second page listing them.
 * </ul>
 *
 * <p>One addition: a metric scale bar in the map's lower left. Legacy asked the map service for
 * one (its {@code includeScaleBar} and {@code scaleBarOptions}), but the MAP_ONLY export it used
 * never draws one.
 */
public final class ExhibitAPdf {

  private static final float CM = 72f / 2.54f;
  private static final float BORDER = 0.75f;

  private static final byte[] BC_LOGO = resource("/exhibita/bclogo.png");
  private static final byte[] LEGEND = resource("/exhibita/legend.png");
  private static final byte[] NORTH_ARROW = resource("/exhibita/north_arrow4.png");

  private ExhibitAPdf() {}

  /**
   * @param page what to print: its page, header and table of coordinates
   * @param mapImage the rendered map (any image OpenPDF reads; the service returns JPEG)
   * @param esfSubmissionId the header's ESF SUBMISSION ID
   * @param comments the adjudication comments page; empty for none (and for feature pages)
   */
  public static byte[] build(
      MapPage page, byte[] mapImage, long esfSubmissionId, List<Comment> comments) {
    ExhibitAPage p = page.fit().page();
    Rectangle size = new Rectangle(p.pageWidth * CM, p.pageHeight * CM);
    Document doc = new Document(size, 0, 0, 0, 0);
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    try {
      PdfWriter writer = PdfWriter.getInstance(doc, out);
      doc.open();
      PdfContentByte cb = writer.getDirectContent();
      header(cb, page, esfSubmissionId);
      side(cb, p, page.coordinates());
      map(cb, page, mapImage);
      if (comments != null && !comments.isEmpty()) {
        doc.newPage();
        comments(cb, p, comments);
      }
      doc.close();
    } catch (DocumentException | IOException e) {
      throw new IllegalStateException("The Exhibit A PDF could not be built: " + e.getMessage(),
          e);
    }
    return out.toByteArray();
  }

  // ---- the map --------------------------------------------------------------------------

  private static void map(PdfContentByte cb, MapPage page, byte[] mapImage)
      throws DocumentException, IOException {
    ExhibitAPage p = page.fit().page();
    float x = p.margin * CM;
    float y = p.margin * CM;
    float w = p.imagePixelWidth() / 2f;
    float h = p.imagePixelHeight() / 2f;
    Image map = Image.getInstance(mapImage);
    map.scaleAbsolute(w, h);
    map.setAbsolutePosition(x, y);
    cb.addImage(map);

    scaleBar(cb, x, y, w, page.fit().scale());

    Image arrow = Image.getInstance(NORTH_ARROW);
    arrow.scalePercent(100f / ExhibitAPage.SCALE_FACTOR);
    arrow.setAbsolutePosition(x + w - arrow.getScaledWidth(), y + h - arrow.getScaledHeight());
    cb.addImage(arrow);

    cb.setColorStroke(Color.BLACK);
    cb.setLineWidth(1);
    cb.rectangle(x, y, w, h);
    cb.stroke();
  }

  /**
   * A kilometre scale bar of about a fifth of the map's width, rounded down to 1, 2 or 5 times a
   * power of ten, on a white ground.
   */
  static void scaleBar(PdfContentByte cb, float mapX, float mapY, float mapWidth, int scale)
      throws DocumentException, IOException {
    double km = niceKilometres(mapWidth / 5 / CM / 100 * scale / 1000);
    float length = (float) (km * 1000 * 100 / scale * CM);
    float pad = 0.25f * CM;
    float x = mapX + 0.5f * CM;
    float y = mapY + 0.5f * CM;
    BaseFont font = BaseFont.createFont(BaseFont.HELVETICA, BaseFont.WINANSI, false);
    String label = formatKm(km) + " km";
    float fontSize = 7;
    float labelWidth = font.getWidthPoint(label, fontSize);
    float barHeight = 0.15f * CM;

    cb.saveState();
    cb.setColorFill(Color.WHITE);
    cb.rectangle(x - pad, y - pad, length + labelWidth / 2 + 2 * pad,
        barHeight + fontSize + 2 * pad + 2);
    cb.fill();
    cb.setColorStroke(Color.BLACK);
    cb.setLineWidth(0.5f);
    float half = length / 2;
    cb.setColorFill(Color.BLACK);
    cb.rectangle(x, y, half, barHeight);
    cb.fillStroke();
    cb.setColorFill(Color.WHITE);
    cb.rectangle(x + half, y, half, barHeight);
    cb.fillStroke();
    cb.beginText();
    cb.setColorFill(Color.BLACK);
    cb.setFontAndSize(font, fontSize);
    float textY = y + barHeight + 2;
    cb.showTextAligned(Element.ALIGN_CENTER, "0", x, textY, 0);
    cb.showTextAligned(Element.ALIGN_CENTER, label, x + length, textY, 0);
    cb.endText();
    cb.restoreState();
  }

  static double niceKilometres(double km) {
    if (km <= 0) {
      return 0;
    }
    double power = Math.pow(10, Math.floor(Math.log10(km)));
    double f = km / power;
    double nice = f >= 5 ? 5 : f >= 2 ? 2 : 1;
    return nice * power;
  }

  static String formatKm(double km) {
    return km == Math.rint(km)
        ? Long.toString((long) km)
        : java.math.BigDecimal.valueOf(km).stripTrailingZeros().toPlainString();
  }

  // ---- the header -----------------------------------------------------------------------

  private static void header(PdfContentByte cb, MapPage page, long esfSubmissionId)
      throws DocumentException, IOException {
    ExhibitAPage p = page.fit().page();
    Header h = page.header();
    float left = p.margin * CM;
    float top = (p.pageHeight - p.margin) * CM;
    float width = (p.pageWidth - 2 * p.margin - p.sideExtent) * CM;

    Font title = new Font(Font.HELVETICA, p.titleFont, Font.BOLD);
    Font exa = new Font(Font.HELVETICA, p.titleFont, Font.NORMAL);
    Image logo = Image.getInstance(BC_LOGO);
    float logoWidth = p.logoWidth * CM;
    float exaWidth = p.exaWidth * CM;
    PdfPTable banner = new PdfPTable(new float[] {logoWidth, width - logoWidth - exaWidth,
        exaWidth});
    banner.setTotalWidth(width);
    banner.setLockedWidth(true);
    PdfPCell logoCell = new PdfPCell(logo, true);
    logoCell.setFixedHeight(logoWidth * logo.getHeight() / logo.getWidth());
    plain(logoCell);
    banner.addCell(logoCell);
    PdfPCell titleCell = new PdfPCell(new Phrase("Province of British Columbia", title));
    plain(titleCell);
    titleCell.setHorizontalAlignment(Element.ALIGN_CENTER);
    banner.addCell(titleCell);
    PdfPCell exaCell = new PdfPCell(new Phrase("EXHIBIT A", exa));
    plain(exaCell);
    exaCell.setHorizontalAlignment(Element.ALIGN_LEFT);
    banner.addCell(exaCell);
    float y = banner.writeSelectedRows(0, -1, left, top, cb);

    Font f = new Font(Font.HELVETICA, p.headerFont, Font.NORMAL);
    Font bold = new Font(Font.HELVETICA, p.headerFont, Font.BOLD);
    float tableWidth = p.imageWidth * CM;
    PdfPTable info = new PdfPTable(4);
    info.setTotalWidth(tableWidth);
    info.setLockedWidth(true);
    PdfPCell mapOf = new PdfPCell(new Phrase(
        "MAP OF : " + text(h.mapOf()) + " (shown in bold black)", bold));
    mapOf.setColspan(4);
    mapOf.setBorder(Rectangle.NO_BORDER);
    mapOf.setPadding(0.1f * CM);
    info.addCell(mapOf);
    info.addCell(cell(f, "FOREST REGION : " + text(h.forestRegion()),
        "FOREST DISTRICT : " + text(h.forestDistrict())));
    info.addCell(cell(f, "TSA : " + text(h.tsa()), "LAND DISTRICT : " + text(h.landDistrict())));
    info.addCell(cell(f, "PULPWOOD AGREEMENT : " + text(h.pulpwoodAgreement())));
    info.addCell(cell(f, "MGT UNIT TYPE : " + text(h.mgmtUnitType()),
        "MGT UNIT NO : " + text(h.mgmtUnitNo())));
    info.addCell(cell(f, "ESF SUBMISSION ID : " + esfSubmissionId,
        "BCGS MAPSHEET NO : " + text(h.bcgsMapsheetNo())));
    info.addCell(cell(f,
        "SCALE : 1:" + page.fit().scale() + " at ANSI " + p.sizeCode() + " Size",
        (page.linear() ? "Length (Km): " : "Area (Ha): ") + h.areaOrLength()));
    info.addCell(cell(f, "UTM : " + text(h.utmZone()), "NAD : " + text(h.nad())));
    info.addCell(cell(f, "DRAWN BY : " + text(h.drawnBy()), "DATE : " + text(h.date())));
    info.writeSelectedRows(0, -1, left, y, cb);
  }

  private static PdfPCell cell(Font f, String... lines) {
    PdfPCell c = new PdfPCell(new Phrase(String.join("\n", lines), f));
    c.setBorderWidth(BORDER);
    c.setPadding(0.1f * CM);
    return c;
  }

  private static void plain(PdfPCell c) {
    c.setBorder(Rectangle.NO_BORDER);
    c.setVerticalAlignment(Element.ALIGN_MIDDLE);
    c.setPadding(0);
  }

  // ---- the side column ------------------------------------------------------------------

  private static void side(PdfContentByte cb, ExhibitAPage p, List<String> coordinates)
      throws DocumentException, IOException {
    float x = (p.pageWidth - p.margin - p.sideExtent + p.sideSpacer) * CM;
    float width = Math.min(p.sideWidth, p.sideExtent - p.sideSpacer) * CM;
    float top = (p.pageHeight - p.margin - p.sideMarginTop) * CM;
    float bottom = p.margin * CM;

    PdfPTable column = new PdfPTable(1);
    column.setTotalWidth(width);
    column.setLockedWidth(true);

    PdfPCell legendTitle = new PdfPCell(
        new Phrase("Legend", new Font(Font.HELVETICA, p.sideTitleFont, Font.NORMAL)));
    legendTitle.setBorderWidth(BORDER);
    legendTitle.setPadding(0.1f * CM);
    legendTitle.setHorizontalAlignment(Element.ALIGN_CENTER);
    column.addCell(legendTitle);

    Image legend = Image.getInstance(LEGEND);
    float legendWidth = Math.min(p.legendWidth * CM, width - p.legendPad * CM - 0.2f * CM);
    legend.scaleAbsolute(legendWidth, legendWidth * legend.getHeight() / legend.getWidth());
    PdfPCell legendCell = new PdfPCell(legend, false);
    legendCell.setBorderWidth(BORDER);
    legendCell.setPaddingLeft(p.legendPad * CM);
    legendCell.setPaddingTop(0.1f * CM);
    legendCell.setPaddingBottom(0.1f * CM);
    legendCell.setHorizontalAlignment(Element.ALIGN_LEFT);
    column.addCell(legendCell);

    float above = top - column.getTotalHeight();
    column.writeSelectedRows(0, -1, x, top, cb);

    // The table of coordinates: what fits above the bottom margin, as the XSL's fixed-height
    // side region showed.
    Font tocFont = new Font(Font.HELVETICA, p.tocFont, Font.NORMAL);
    float leading = p.tocFont * 1.2f;
    float padLeft = 0.5f * CM;
    float padOther = 0.1f * CM;
    int fits = (int) Math.floor((above - bottom - 2 * padOther) / leading);
    int shown = Math.max(0, Math.min(coordinates.size(), fits));
    float boxHeight = shown * leading + 2 * padOther;
    if (shown > 0) {
      cb.setColorStroke(Color.BLACK);
      cb.setLineWidth(BORDER);
      cb.rectangle(x, above - boxHeight, width, boxHeight);
      cb.stroke();
      ColumnText text = new ColumnText(cb);
      text.setSimpleColumn(x + padLeft, above - boxHeight, x + width - padOther,
          above - padOther, leading, Element.ALIGN_LEFT);
      for (int i = 0; i < shown; i++) {
        String line = coordinates.get(i);
        text.addText(new Phrase(line.isEmpty() ? " " : line, tocFont));
        text.addText(new Phrase("\n", tocFont));
      }
      text.go();
    }
  }

  // ---- the comments page ----------------------------------------------------------------

  private static void comments(PdfContentByte cb, ExhibitAPage p, List<Comment> comments)
      throws DocumentException {
    // The XSL's body region: below the header extent (its body-margin-top).
    float left = p.margin * CM;
    float top = (p.pageHeight - p.margin - p.headerExtent) * CM;
    Font title = new Font(Font.HELVETICA, p.titleFont, Font.NORMAL);
    ColumnText.showTextAligned(cb, Element.ALIGN_LEFT,
        new Phrase("ADJUDICATION COMMENTS", title), left, top - p.titleFont, 0);
    Font f = new Font(Font.HELVETICA, p.headerFont, Font.NORMAL);
    PdfPTable table = new PdfPTable(4);
    table.setTotalWidth(p.imageWidth * CM);
    table.setLockedWidth(true);
    for (Comment c : comments) {
      table.addCell(commentCell(f, c.overlapDescription()));
      table.addCell(commentCell(f, c.featureBusinessIdentifier()));
      table.addCell(commentCell(f, commentType(c.featureCommentTypeCode())));
      table.addCell(commentCell(f, c.additionalActionShortCmt()));
    }
    table.writeSelectedRows(0, -1, left, top - p.titleFont * 1.6f, cb);
  }

  /** The XSL's wording for FEATURE_COMMENT_TYPE_CODE. */
  static String commentType(String code) {
    return switch (code == null ? "" : code.trim()) {
      case "EXC" -> "Excluding Thereout";
      case "EXCVER" -> "Excluding Thereout (by Notation)";
      case "SAV" -> "Save and Excepting Prior Rights of";
      default -> "";
    };
  }

  private static PdfPCell commentCell(Font f, String s) {
    PdfPCell c = new PdfPCell(new Phrase(text(s), f));
    c.setBorder(Rectangle.NO_BORDER);
    c.setPadding(0.1f * CM);
    return c;
  }

  private static String text(String s) {
    return s == null ? "" : s;
  }

  private static byte[] resource(String path) {
    try (InputStream in = ExhibitAPdf.class.getResourceAsStream(path)) {
      if (in == null) {
        throw new IllegalStateException("Missing resource " + path);
      }
      return in.readAllBytes();
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }
}
