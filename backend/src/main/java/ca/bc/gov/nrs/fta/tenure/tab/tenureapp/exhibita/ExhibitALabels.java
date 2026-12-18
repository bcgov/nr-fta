package ca.bc.gov.nrs.fta.tenure.tab.tenureapp.exhibita;

import java.util.Set;

/** Legacy ExhibitALabeler: the "MAP OF" titles and the labels drawn on the map. */
public final class ExhibitALabels {

  private ExhibitALabels() {}

  /** FileTypeCodes.FSR: a forest service road file, titled "FSR …". */
  static final String FSR_FILE_TYPE = "B40";

  private static final Set<String> FILE_TITLED_APPS =
      Set.of("FIL", "TL", "FUP", "CS", "RL", "RPO", "ML", "RNG");

  private static final Set<String> FILE_TITLED_FEATURES = Set.of("RT", "TS", "TU", "TL", "CS",
      "FUP", "CFA", "CFB", "WLA", "WLB", "RPP", "RR", "SIT", "TBL", "IF", "RTR", "RTE", "IFT");

  /** The recreation feature types (FeatureTypeCodes); their features carry no map label. */
  static final Set<String> RECREATION_FEATURES =
      Set.of("RR", "SIT", "IF", "TBL", "RTR", "IFT", "RTE");

  /**
   * The application's "MAP OF" (getApplicationMapOfLabel). A real property project matched none
   * of legacy's branches, so its title is blank, as it was.
   */
  public static String applicationMapOf(
      String typeCode, String forestFileId, String cuttingPermitId, String fileTypeCode,
      String amendmentId) {
    String type = trim(typeCode);
    String file = trim(forestFileId);
    if ("CP".equals(type)) {
      return file + " CP " + trim(cuttingPermitId) + amendment(amendmentId);
    }
    if (FILE_TITLED_APPS.contains(type)) {
      return (FSR_FILE_TYPE.equals(trim(fileTypeCode)) ? "FSR " : "") + file
          + amendment(amendmentId);
    }
    if ("TLE".equals(type)) {
      return "Eliminated Area for " + file + amendment(amendmentId);
    }
    return "";
  }

  /** A feature page's "MAP OF" (getFeatureMapOfLabel). */
  public static String featureMapOf(
      String featureTypeCode, String forestFileId, String cuttingPermitId, String cutBlockId,
      String amendmentId) {
    String type = trim(featureTypeCode);
    String file = trim(forestFileId);
    if ("CP".equals(type)) {
      return file + " CP " + trim(cuttingPermitId) + amendment(amendmentId);
    }
    if ("CB".equals(type)) {
      String cp = trim(cuttingPermitId);
      return file + (cp.isEmpty() ? "" : " " + cp) + " CB " + trim(cutBlockId)
          + amendment(amendmentId);
    }
    if ("TLE".equals(type)) {
      return "Eliminated Area for " + file + amendment(amendmentId);
    }
    if (FILE_TITLED_FEATURES.contains(type)) {
      return file + amendment(amendmentId);
    }
    return "";
  }

  /**
   * The label drawn on the map (getMapFeatureLabel).
   *
   * @param name the communication site's name, or the real property project's "number - name"
   */
  public static String featureLabel(
      String featureTypeCode, String cutBlockId, String mapBlockId, String name) {
    String type = trim(featureTypeCode);
    return switch (type) {
      case "CB" -> trim(cutBlockId);
      case "RT", "TLE", "TL" -> trim(mapBlockId);
      case "CS", "RPP" -> trim(name);
      case "CFA", "WLA" -> "Schedule A - Block " + trim(mapBlockId);
      case "CFB", "WLB" -> "Schedule B - Block " + trim(mapBlockId);
      default -> "";
    };
  }

  /** " Amendment #n" unless blank or "0". */
  static String amendment(String amendmentId) {
    String a = trim(amendmentId);
    return a.isEmpty() || "0".equals(a) ? "" : " Amendment #" + a;
  }

  /**
   * An adjudication comment's feature identifier (RenderAgent): the file id and, by application
   * type, the feature's cutting permit, cut block, permit block or map block.
   */
  public static String businessIdentifier(
      String appTypeCode, String forestFileId, ExhibitAModel.Feature f) {
    String file = trim(forestFileId) + " ";
    return switch (trim(appTypeCode)) {
      case "CP", "TL" -> file + trim(f.cuttingPermitId());
      case "FIL" -> file + trim(f.cutBlockId());
      case "FUP" -> file + trim(f.permitBlockId());
      case "CS", "ML", "RPP", "MN", "RL", "RNG", "RPO", "TLE" -> file + trim(f.mapBlockId());
      default -> null;
    };
  }

  static String trim(String s) {
    return s == null ? "" : s.trim();
  }
}
