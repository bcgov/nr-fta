package ca.bc.gov.nrs.fta.tenure.tab.tenureapp;

import ca.bc.gov.nrs.fta.shared.dto.CodeOptionDto;
import java.time.LocalDate;
import java.util.List;

/**
 * Request and response shapes of a tenure application's details and metrics — legacy FTA952
 * (Tenure Application Detail, opened by Details/Metrics on FTA950's rows) and its FTA953
 * (Application Hold) popup.
 */
public final class TenureAppMetricsDtos {

  private TenureAppMetricsDtos() {}

  /**
   * {@code GET /api/fta/tenures/{forestFileId}/tenure-applications/{tenureAppId}/metrics} —
   * what {@code FTA_952X_TAMF_DET.mainline('GET')} returns for one application.
   *
   * @param harvAuthMetricsId  the application's metrics record (HARVEST_AUTH_APPL_METRICS), null
   *     until the first Save
   * @param submissionDate     Spatial Submission Date (TENURE_APPLICATION.SUBMISSION_DATE)
   * @param decisionDate       TENURE_APPLICATION.DECISION_DATE
   * @param issuanceDate       Issued Date (TENURE_APPLICATION.ISSUANCE_DATE)
   * @param wildfireSalvage    Wildfire Salvage CP: the authority's salvage type is WFC
   * @param latestHold         the most recent hold (the only one legacy let anyone change)
   * @param onHold             the latest hold has no end date ("ON HOLD")
   * @param daysOnLatestHold   # of Days on Latest Hold
   * @param numberOfHolds      Number of Holds for this Application
   * @param totalDaysOnHold    Total # of Days on Hold (FN consultation days included)
   * @param daysInProcess      Total # of Days in Processing
   * @param netDays            Total # Net Days
   * @param actions            which of legacy's buttons the record allows (role aside)
   * @param columns            which Submission Details columns legacy shows
   * @param features           Submission Details: the application's map features
   * @param holdReasons        the Hold Reason drop-down
   * @param warning            the package's note (FTC submissions), else null
   */
  public record TenureAppMetricsDto(
      long tenureAppId,
      String forestFileId,
      String applicationTypeCode,
      String stateCode,
      Long harvAuthMetricsId,
      LocalDate submissionDate,
      LocalDate emailRecdDate,
      LocalDate acceptanceDate,
      LocalDate fnConsultStartDate,
      LocalDate fnConsultEndDate,
      LocalDate decisionDate,
      LocalDate issuanceDate,
      boolean wildfireSalvage,
      TenureAppHoldDto latestHold,
      boolean onHold,
      Integer daysOnLatestHold,
      Integer numberOfHolds,
      Integer totalDaysOnHold,
      Integer daysInProcess,
      Integer netDays,
      TenureAppMetricsActions actions,
      TenureAppFeatureColumns columns,
      List<TenureAppFeatureDto> features,
      List<CodeOptionDto> holdReasons,
      String warning) {}

  /**
   * One hold (APPLICATION_HOLD_METRICS), as FTA_953_APPLICATION_HOLD's GET reads it.
   *
   * @param reasonDesc    the reason's description, for display
   * @param revisionCount sent back with a change, to detect another user's edit
   */
  public record TenureAppHoldDto(
      long holdId,
      LocalDate startDate,
      LocalDate endDate,
      String reasonCode,
      String reasonDesc,
      String notes,
      Integer revisionCount) {}

  /**
   * Which of FTA952's buttons the record allows; the user's role is checked separately.
   *
   * @param placeOnHold          a metrics record with an e-mail received date and no hold
   *     running
   * @param editHold             there is a latest hold (Edit Current Hold, with Delete Hold)
   * @param endHold              the latest hold is running
   * @param export               the metrics record exists
   * @param decisionDateEditable the decision date is set (legacy showed a blank one read-only)
   * @param issuanceDateEditable the issued date is set (likewise)
   */
  public record TenureAppMetricsActions(
      boolean placeOnHold,
      boolean editHold,
      boolean endHold,
      boolean export,
      boolean decisionDateEditable,
      boolean issuanceDateEditable) {}

  /**
   * The Submission Details columns the package shows for the file type ({@code p_show_*_ind}).
   *
   * @param blockHeaderName the heading of the block column (Map Block, TL Block, Chart Block)
   * @param lengthKm        legacy's extra Length (km) column for F05 files
   */
  public record TenureAppFeatureColumns(
      boolean amendmentId,
      boolean location,
      boolean cuttingPermit,
      boolean mark,
      boolean cutBlock,
      boolean chartArea,
      boolean mapBlock,
      String blockHeaderName,
      boolean pointOfCommencement,
      boolean chartVolume,
      boolean lengthKm,
      boolean area,
      boolean volume,
      boolean length) {}

  /**
   * One Submission Details row: a map feature of the application (the package's cursor).
   *
   * @param exhibitAMimeType the feature image's type (IMAGE_MIME_TYPE_CODE): legacy linked a PDF
   *     (download) or a JPG (FTA305) when {@code exhibitAImage}
   * @param minX             the feature's extent (BC Albers), for its Map View button; legacy
   *     added {@code &extent=minX,minY,maxX,maxY} to the MapView URL when it had one
   */
  public record TenureAppFeatureDto(
      Long tenureAppId,
      String description,
      String purposeDesc,
      String applicationTypeCode,
      String cuttingPermitId,
      String chartAreaId,
      String referenceName,
      String mark,
      String cutBlockId,
      String mapBlockId,
      String featureDesc,
      String featureCode,
      String pointOfCommencement,
      String objectArea,
      String objectLength,
      String volume,
      String chartVolume,
      String startStation,
      String endStation,
      Long mapFeatureId,
      boolean exhibitAImage,
      String amendmentId,
      String ownedByFile,
      String ownedByCp,
      Long hvaSkey,
      String exhibitAMimeType,
      Long minX,
      Long minY,
      Long maxX,
      Long maxY) {}

  /**
   * {@code PUT .../metrics} — FTA952's Save. Dates are {@code YYYY-MM-DD}, blank for none. The
   * decision and issued dates are taken only when the application already has them.
   */
  public record TenureAppMetricsSaveRequest(
      String emailRecdDate,
      String acceptanceDate,
      String fnConsultStartDate,
      String fnConsultEndDate,
      String decisionDate,
      String issuanceDate) {}

  /**
   * FTA953's fields: Place on Hold sends the start, reason and notes; Save and End Hold the end
   * too, with the hold's revision count.
   */
  public record TenureAppHoldRequest(
      String startDate,
      String endDate,
      String reasonCode,
      String notes,
      Integer revisionCount) {}
}
