package ca.bc.gov.nrs.fta.tenure.tab.tenureapp;

/**
 * Shapes of the tenure "Tenure application" tab's document actions (legacy FTA950's Exhibit A
 * link, FTA304, FTA307 Upload Exhibit A, Download Final Permit and Adjudication Report).
 */
public final class TenureAppDocumentDtos {

  private TenureAppDocumentDtos() {}

  /**
   * {@code GET .../tenure-applications/{tenureAppId}/exhibit-a} — legacy FTA304 "Exhibit A -
   * Tenure Map"'s header ({@code FTA_304_TENUREMAP.GET}), with the labels it showed.
   *
   * @param fileType               "FILE Type": code - description
   * @param clientName             "Submitted By": the applicant client's name
   * @param submissionDate         "Submission Date", as the package formats it (YYYY-MM-DD)
   * @param submissionArea         "Submission Area", as the package formats it
   * @param submittedTo            "Submitted To": org unit code - name
   * @param imageScale             "Scale" ("1:…")
   * @param revisedBy              "Revised By" (the package always returns none)
   * @param revisedDate            "Revision Date" (likewise)
   * @param datum                  "DATUM" (the package's constant "NAD 83")
   * @param utmZone                "UTM Zone" (the package's constant "NOT AVAILABLE")
   * @param cascadeSplitCode       "Cascades"
   * @param bcgsMapSheetReferences "BCGS Reference Maps", comma separated
   * @param mimeType               TENURE_APPLICATION.IMAGE_MIME_TYPE_CODE: PDF or JPG
   * @param hasImage               whether an image is stored (legacy showed "image missing")
   */
  public record TenureAppExhibitADto(
      Long tenureAppId,
      String forestFileId,
      String fileType,
      String description,
      String clientName,
      String submissionDate,
      String submissionArea,
      String submittedTo,
      String imageScale,
      String revisedBy,
      String revisedDate,
      String datum,
      String utmZone,
      String cascadeSplitCode,
      String bcgsMapSheetReferences,
      String mimeType,
      boolean hasImage) {}

  /**
   * {@code GET /api/fta/tenures/{forestFileId}/map-features/{mapFeatureId}/exhibit-a} — legacy
   * FTA305 "Feature Image"'s header ({@code FTA_305_FEATUREMAP.GET}), for one map feature's
   * image, linked from FTA952's Submission Details and FTA905's block amendments. The fields are
   * FTA304's, plus the feature's identification, which FTA305 showed by feature type: Chart Area
   * and Chart Block (CH), CP (CP), CP unless {@code hideCuttingPermit} and Cut Block (CB), TL
   * Block (TL, TLE), Permit Block (RT).
   *
   * @param submissionArea    the feature's own area, as the package formats it
   * @param hideCuttingPermit the package's {@code p_hide_cp_ind}
   * @param hasImage          whether an image is stored (legacy showed "image missing")
   */
  public record MapFeatureImageDto(
      Long mapFeatureId,
      String featureTypeCode,
      String forestFileId,
      String cuttingPermitId,
      String cutBlockId,
      String chartAreaId,
      String mapBlockId,
      boolean hideCuttingPermit,
      String fileType,
      String description,
      String clientName,
      String submissionDate,
      String submissionArea,
      String submittedTo,
      String imageScale,
      String revisedBy,
      String revisedDate,
      String datum,
      String utmZone,
      String cascadeSplitCode,
      String bcgsMapSheetReferences,
      String mimeType,
      boolean hasImage) {}

  /**
   * A file the tab serves: the Exhibit A image, the issued permit, the adjudication report.
   *
   * @param inline whether the browser may show it in place (legacy showed a JPG Exhibit A in
   *     FTA304 and sent every PDF as an attachment)
   */
  public record TenureAppFile(String fileName, String contentType, byte[] content,
      boolean inline) {}

  /** {@code POST .../exhibit-a}'s outcome: legacy's confirmation. */
  public record TenureAppExhibitAUploadResult(Long tenureAppId, String message) {}
}
