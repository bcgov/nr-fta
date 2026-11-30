package ca.bc.gov.nrs.fta.submission.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.locationtech.jts.geom.Geometry;

/**
 * An FTA electronic submission as read from its XML: legacy FTASVC's XML model
 * ({@code model/xml/*}), for schema {@code fta} versions 9 and 10.
 *
 * <p>The file is an {@code esf:ESFSubmission} envelope (e-mail and telephone) around one
 * {@code fta:FTASubmission}: the submitter's district and client, and its applications.
 *
 * @param schemaVersion  the {@code fta} schema version (9 or 10)
 * @param emailAddress   the envelope's e-mail, where legacy sent status messages
 * @param telephone      the envelope's 10-digit telephone number
 * @param districtCode   the submitter's district (SubmissionMetadata)
 * @param clientNumber   the submitting client (8 digits)
 * @param clientLocation the client's location code
 * @param applications   the submission items, in file order
 */
public record Submission(
    int schemaVersion,
    String emailAddress,
    String telephone,
    String districtCode,
    String clientNumber,
    String clientLocation,
    List<Application> applications) {

  /** Legacy's application types (ApplicationTypeConstants), as the screen names them. */
  public enum ApplicationType {
    HARVEST_WITH_CP("Harvest application with cutting permit"),
    HARVEST_NO_CP("Harvest application without cutting permit"),
    RANGE("Range tenure application"),
    TIMBER_LICENCE("Timber licence"),
    TIMBER_LICENCE_ELIMINATION("Timber licence elimination");

    private final String label;

    ApplicationType(String label) {
      this.label = label;
    }

    public String label() {
      return label;
    }
  }

  /** What the application does: A (amend), N (new) or R (retire). */
  public static final String PURPOSE_AMEND = "A";
  public static final String PURPOSE_NEW = "N";

  /** A submission item. Fields a type lacks are null. */
  public sealed interface Application
      permits HarvestWithCp, HarvestNoCp, RangeApplication, TimberLicence,
          TimberLicenceElimination {
    /** 1-based position in the file. */
    int index();

    ApplicationType type();

    String forestFileId();

    String fileType();

    String description();

    String districtCode();

    /** A, N or R; null for an elimination, which has none. */
    String purpose();

    /** The line the item starts on. */
    Integer line();

    /** The blocks it submits, for the summary. */
    int featureCount();
  }

  /** Spatial metadata on a cutting permit or block (mof:spatialMetaData). */
  public record SpatialMetadata(
      String dataSourceCode, String captureMethodCode, LocalDate observationDate,
      String dataQualityComment) {}

  /** A cut block (BaseCutBlockType, with the WithCP / NoCP extras). */
  public record CutBlock(
      String cutBlockId,
      String purpose,
      String blockDescription,
      String regulationCode,
      String amendmentReason,
      BigDecimal plannedGrossArea,
      BigDecimal plannedNetArea,
      BigDecimal cruiseVolume,
      LocalDate plannedHarvestDate,
      String adjudicationComment,
      String ownedByFile,
      String ownedByCuttingPermit,
      String reforestationDeclarationCode,
      SpatialMetadata spatialMetadata,
      Geometry geometry,
      Integer line) {

    /** Legacy ValidationLabelUtils: "Cut Block ID 12" or "Cut Block ID Not Supplied". */
    public String label() {
      return idLabel("Cut Block", cutBlockId);
    }
  }

  /** A range, timber licence or elimination map block. */
  public record MapBlock(
      String mapBlockId,
      String purpose,
      String adjudicationComment,
      SpatialMetadata spatialMetadata,
      Geometry geometry,
      Integer line) {

    /** Legacy labelled these "Mab Block ID …" (sic); corrected here. */
    public String label() {
      return idLabel("Map Block", mapBlockId);
    }
  }

  static String idLabel(String what, String id) {
    return id == null || id.isBlank() ? what + " ID Not Supplied" : what + " ID " + id;
  }

  /** HarvestApplicationWithCP: a cutting permit and its cut blocks. */
  public record HarvestWithCp(
      int index,
      String forestFileId,
      String fileType,
      String description,
      String districtCode,
      String purpose,
      String associatedSubmission,
      Integer tenureTerm,
      String cuttingPermitId,
      String location,
      String markingInstrumentCode,
      String markingMethodCode,
      Boolean deciduousIndicator,
      Boolean catastrophicIndicator,
      Boolean cruiseBasedIndicator,
      Boolean crownGrantedIndicator,
      String higherLevelPlanReference,
      String bctsOffice,
      SpatialMetadata spatialMetadata,
      String salvageTypeCode,
      Geometry geometry,
      List<CutBlock> cutBlocks,
      Integer line) implements Application {

    @Override
    public ApplicationType type() {
      return ApplicationType.HARVEST_WITH_CP;
    }

    @Override
    public int featureCount() {
      return cutBlocks.size();
    }

    /** Small scale salvage (SSS). */
    public boolean isSalvage() {
      return "SSS".equals(salvageTypeCode);
    }

    public String cpLabel() {
      return "CP: " + (cuttingPermitId == null ? "" : cuttingPermitId);
    }
  }

  /** HarvestApplicationNoCP: a timber sale or timber use file and its cut blocks. */
  public record HarvestNoCp(
      int index,
      String forestFileId,
      String fileType,
      String description,
      String districtCode,
      String managementUnitType,
      String managementUnitId,
      String purpose,
      String associatedSubmission,
      String location,
      Integer tenureTerm,
      String referToFileNumber,
      String blockId,
      String adjudicationComment,
      String purposeCode,
      String higherLevelPlanReference,
      String licenseeHarvestAuthorityId,
      String licenceRegulationCode,
      String bctsOffice,
      SpatialMetadata spatialMetadata,
      Geometry geometry,
      List<CutBlock> cutBlocks,
      Integer line) implements Application {

    @Override
    public ApplicationType type() {
      return ApplicationType.HARVEST_NO_CP;
    }

    @Override
    public int featureCount() {
      return cutBlocks.size();
    }

    /** B20–B23, legacy ModelUtils.isTimberSaleApplication. */
    public boolean isTimberSale() {
      return fileType != null && List.of("B20", "B21", "B22", "B23").contains(fileType);
    }
  }

  /** RangeTenureApplication and its range map blocks. */
  public record RangeApplication(
      int index,
      String forestFileId,
      String fileType,
      String description,
      String districtCode,
      String purpose,
      String associatedSubmission,
      Integer authorizedHarvestableForage,
      String hayCuttingAreaNumber,
      Integer tenureTerm,
      List<MapBlock> mapBlocks,
      Integer line) implements Application {

    @Override
    public ApplicationType type() {
      return ApplicationType.RANGE;
    }

    @Override
    public int featureCount() {
      return mapBlocks.size();
    }
  }

  /** TimberLicence and its map blocks. */
  public record TimberLicence(
      int index,
      String forestFileId,
      String description,
      String districtCode,
      String purpose,
      String associatedSubmission,
      List<MapBlock> mapBlocks,
      Integer line) implements Application {

    @Override
    public ApplicationType type() {
      return ApplicationType.TIMBER_LICENCE;
    }

    @Override
    public String fileType() {
      return null;
    }

    @Override
    public int featureCount() {
      return mapBlocks.size();
    }
  }

  /** TimberLicenceElimination and the map blocks it eliminates. */
  public record TimberLicenceElimination(
      int index,
      String forestFileId,
      String description,
      String districtCode,
      List<MapBlock> mapBlocks,
      Integer line) implements Application {

    @Override
    public ApplicationType type() {
      return ApplicationType.TIMBER_LICENCE_ELIMINATION;
    }

    @Override
    public String fileType() {
      return null;
    }

    @Override
    public String purpose() {
      return null;
    }

    @Override
    public int featureCount() {
      return mapBlocks.size();
    }
  }
}
