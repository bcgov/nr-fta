package ca.bc.gov.nrs.fta.tenure.tab.tenureapp.exhibita;

import java.util.List;
import org.locationtech.jts.geom.Geometry;

/** What an Exhibit A is drawn from: the application, its map features, their header blocks. */
public final class ExhibitAModel {

  private ExhibitAModel() {}

  /**
   * The header block (legacy ExhibitAHeaderInfo, ExhibitAHeaderGenerator).
   *
   * @param areaOrLength hectares, or kilometres for a linear feature; printed as Java prints a
   *     double, as legacy did
   */
  public record Header(
      String mapOf,
      String forestRegion,
      String forestDistrict,
      String tsa,
      String landDistrict,
      String pulpwoodAgreement,
      String mgmtUnitType,
      String mgmtUnitNo,
      String bcgsMapsheetNo,
      String utmZone,
      String nad,
      String drawnBy,
      String date,
      double areaOrLength) {}

  /** A TENURE_APPLICATION_MAP_FEATURE row and its geometry (EPSG:3005), labelled. */
  public record Feature(
      long mapFeatureId,
      String featureTypeCode,
      String forestFileId,
      String cuttingPermitId,
      String cutBlockId,
      String permitBlockId,
      String mapBlockId,
      String amendmentId,
      String label,
      Geometry geometry,
      Header header) {

    /** Legacy renderers drew a feature only when its geometry was present and valid. */
    public boolean drawable() {
      return geometry != null && !geometry.isEmpty() && geometry.isValid();
    }

    public Feature withGeometry(Geometry g) {
      return new Feature(mapFeatureId, featureTypeCode, forestFileId, cuttingPermitId,
          cutBlockId, permitBlockId, mapBlockId, amendmentId, label, g, header);
    }
  }

  /** How legacy's TenureApplicationFactory grouped an application's features. */
  public enum Kind {
    CUTTING_PERMIT,
    TIMBER_SALE,
    TIMBER_USE,
    RANGE,
    COMMUNICATION_SITE,
    FREE_USE_PERMIT,
    REAL_PROPERTY_PROJECT,
    MANAGED_LICENCE,
    RECREATION_LINEAR,
    RECREATION_POLYGONAL
  }

  /** The application with its header and features (in MAP_FEATURE_ID order). */
  public record Application(
      long tenureAppId,
      String typeCode,
      String forestFileId,
      String fileTypeCode,
      long submissionId,
      Kind kind,
      Header header,
      List<Feature> features) {}

  /**
   * An adjudication comment (FEATURE_ACTION_COMMENT) for the Exhibit A's second page.
   *
   * @param featureBusinessIdentifier the file id and the feature's id, per application type
   */
  public record Comment(
      String overlapDescription,
      String featureBusinessIdentifier,
      String featureCommentTypeCode,
      String additionalActionShortCmt) {}
}
