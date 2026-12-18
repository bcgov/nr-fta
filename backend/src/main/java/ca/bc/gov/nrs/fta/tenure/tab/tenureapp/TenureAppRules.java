package ca.bc.gov.nrs.fta.tenure.tab.tenureapp;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Legacy FTA950's gates and checks for its row actions — Issue Permit, the Exhibit A link,
 * Upload Exhibit A (FTA307) and Download Final Permit — shared by the list (to enable the action)
 * and the request (to enforce it). The popups' checks are Fta950xTenAppIssuePermitForm's and
 * Fta307UploadExhibitAForm's, with ApplicationResources.properties' texts.
 */
public final class TenureAppRules {

  /** FTA_950X_TEN_APP.GET's disable_issue_permit_ind: enabled for APP and ISS (since 2023). */
  private static final Set<String> ISSUABLE_STATES = Set.of("APP", "ISS");

  /** CP_EXTERNAL_DOCUMENT_SDW.CUTTING_PERMIT_DOCUMENT_URI: VARCHAR2(2000 BYTE). */
  static final int MAX_URI = 2000;

  /** web.xml max-upload-file-size: 4,194,304 bytes; a file this size or larger is refused. */
  static final long MAX_UPLOAD_BYTES = 4_194_304L;

  /** The popup's e-mail fields: maxlength 50 on Email. */
  static final int MAX_EMAIL = 50;

  /** Fta950xTenAppIssuePermitForm.EMAIL_PATTERN. */
  private static final Pattern EMAIL = Pattern.compile(
      "^[_A-Za-z0-9-\\+]+(\\.[_A-Za-z0-9-]+)*@[A-Za-z0-9-]+(\\.[A-Za-z0-9]+)*(\\.[A-Za-z]{2,})$");

  /** fta.web.warning.exhibitAUploaded. */
  static final String EXHIBIT_A_UPLOADED = "The Exhibit A has been successfully uploaded.";

  /** fta.web.error.usr.regenUploadNotAllowed (ExAClearanceAllowedValidator). */
  static final String UPLOAD_NOT_ALLOWED =
      "The Exhibit A cannot be regenerated or uploaded if the application is in a state that does"
          + " not permit Approval or Clearance (your current org level or role do not permit you"
          + " to clear at this time).";

  /** fta.web.error.usr.regenUploadNotAllowedConflicts (FindConflictsValidator). */
  static final String UPLOAD_NOT_ALLOWED_CONFLICTS =
      "The Exhibit A cannot be regenerated or uploaded if the application is in a state that does"
          + " not permit Approval or Clearance (conflicts without exlusion exists for this"
          + " application).";

  /** fta.web.warning.adjudicationReport. */
  static final String NO_ADJUDICATION_REPORT =
      "Adjudication Report URI not found. Please retrieve from SNC.";

  /** Legacy's image types: FTA950 linked the Exhibit A only for these. */
  private static final Set<String> EXHIBIT_A_TYPES = Set.of("PDF", "JPG");

  private TenureAppRules() {}

  /**
   * Whether the Exhibit A can be opened: legacy's FTA950 linked it when the application has an
   * image (IMAGE_CREATED_IND) of a type it knew (IMAGE_MIME_TYPE_CODE PDF or JPG).
   */
  public static boolean canViewExhibitA(boolean imageCreated, String mimeType) {
    return imageCreated && mimeType != null && EXHIBIT_A_TYPES.contains(mimeType.trim());
  }

  /**
   * FTA_950X_TEN_APP.GET's {@code disable_regen_upload_ind}, the application's part: not for a
   * rejected application, nor while its Exhibit A is being regenerated. (The package's user part
   * — feature admin, BCTS or district-admin flag — is the URL rule; its FTA_FILE_CP_AUTHORITY
   * org-level check has no equivalent here, as for the harvest roles' other writes.)
   */
  public static boolean canUploadExhibitA(String stateCode, boolean regenInProgress) {
    return !regenInProgress && !(stateCode != null && "REJ".equals(stateCode.trim()));
  }

  /** Why not, or null when it is allowed. */
  public static String uploadBlockedReason(String stateCode, boolean regenInProgress) {
    if (regenInProgress) {
      return "The Exhibit A is being regenerated.";
    }
    return canUploadExhibitA(stateCode, false)
        ? null
        : "An Exhibit A cannot be uploaded for a rejected application.";
  }

  /**
   * Regenerate Exhibit A (FTA306): the same {@code disable_regen_upload_ind} as Upload — legacy
   * FTA950 enabled and disabled both buttons on the one flag.
   */
  public static boolean canRegenerateExhibitA(String stateCode, boolean regenInProgress) {
    return canUploadExhibitA(stateCode, regenInProgress);
  }

  /** Why not, or null when it is allowed. */
  public static String regenerateBlockedReason(String stateCode, boolean regenInProgress) {
    if (regenInProgress) {
      return "The Exhibit A is being regenerated.";
    }
    return canRegenerateExhibitA(stateCode, false)
        ? null
        : "An Exhibit A cannot be regenerated for a rejected application.";
  }

  /** fta.web.warning.regeneration.success, with the application id. */
  static String exhibitARegenRequested(long tenureAppId) {
    return "Exhibit A for tenure application id " + tenureAppId
        + " will be regenerated. This may take several minutes.";
  }

  /**
   * FTA306's checks (Fta306RegenExhibitAForm: Map Size, Orientation and Scale required), then
   * that each is one this app can draw: ANSI A–E, L or P, a whole positive scale.
   *
   * @return the first failure's text, or null when all pass
   */
  public static String validateExhibitARegen(String mapSize, String orientation, String scale) {
    if (mapSize == null || mapSize.isBlank()) {
      return "Map Size is required.";
    }
    if (orientation == null || orientation.isBlank()) {
      return "Orientation is required.";
    }
    if (scale == null || scale.isBlank()) {
      return "Scale is required.";
    }
    if (!Set.of("A", "B", "C", "D", "E").contains(mapSize.trim())) {
      return "Map Size must be A, B, C, D or E.";
    }
    if (!Set.of("L", "P").contains(orientation.trim())) {
      return "Orientation must be L or P.";
    }
    try {
      if (Integer.parseInt(scale.trim()) <= 0) {
        return "Scale must be a whole number greater than zero.";
      }
    } catch (NumberFormatException e) {
      return "Scale must be a whole number greater than zero.";
    }
    return null;
  }

  /**
   * ExAClearanceAllowedValidator's FTA_GET_CLEAR_UNCLEAR_ALLOWED, for a user who is not MSRM
   * staff: refused when the application is assigned to MSRM. (The function's other branches turn
   * on the legacy org level, MSRM and recreation staff flags, which this app does not have.)
   */
  public static boolean clearanceAllowsUpload(String currentAssignedTo) {
    return !(currentAssignedTo != null && "SRM".equals(currentAssignedTo.trim()));
  }

  /** FindConflictsValidator: refused when FTA_FIND_CONFLICT says 'Y' (a 'W' passes). */
  public static boolean conflictsAllowUpload(String findConflict) {
    return !(findConflict != null && "Y".equals(findConflict.trim()));
  }

  /**
   * Upload's checks (Fta307UploadExhibitAForm's chain: file name, empty file, file size — the
   * first failure only).
   *
   * @return the message, or null when the file may be uploaded
   */
  public static String validateExhibitAUpload(String fileName, long fileSize) {
    if (fileName == null || fileName.isBlank()) {
      return "File Name is mandatory.";
    }
    if (fileSize == 0) {
      return "The uploaded file was empty.";
    }
    if (fileSize >= MAX_UPLOAD_BYTES) {
      return "Uploaded files cannot be larger than 4.0Mb.";
    }
    return null;
  }

  /** FTA_950X_TEN_APP.GET's {@code disable_gen_final_permit_ind}: enabled for ISS only. */
  public static boolean canDownloadFinalPermit(String stateCode) {
    return stateCode != null && "ISS".equals(stateCode.trim());
  }

  /** Whether Issue Permit is allowed for an application in this state. */
  public static boolean canIssue(String stateCode) {
    return stateCode != null && ISSUABLE_STATES.contains(stateCode.trim());
  }

  /**
   * Who rejected or issued an application, or null when that can't be told reliably.
   *
   * <p>Neither decision records its user anywhere but {@code TENURE_APPLICATION.UPDATE_USERID}:
   * SNC's reject (FTA_SNC_MANAGEMENT.FTA_INBOX_REJECT, and legacy's FTA300N inbox before it) and
   * Issue Permit (FTA_950X_TEN_APP_ISSUE_PERMIT, which this app calls) set only that, and
   * neither writes {@code FDC_AUDIT_LOG} (it audits file / mark / block status overrides, not
   * applications); {@code ADJUDICATED_BY} is who cleared the Exhibit A conflicts, not who
   * decided. A later edit of the row overwrites that column, so it is taken as the decider only
   * when the row was last updated on the decision's own day ({@code DECISION_DATE} for a
   * rejection, {@code ISSUANCE_DATE} for an issuance). Rejections from before SNC carry no
   * decision date; a rejected application is not edited afterwards, so its last updater stands.
   * An issued application without an issuance date (before that column) gets null, as does
   * a row last touched by a data fix. SNC's own decisions carry its service account
   * ({@code SCL\SNCSC_WORKFLOW}), not the person who decided in SNC.
   */
  public static String decidedBy(
      String stateCode,
      String updateUserid,
      LocalDate updated,
      LocalDate decisionDate,
      LocalDate issuanceDate) {
    // Data fixes stamp the row with a bare label ("DATAFIX_ABP_2014", "exhibita fix"), not a
    // DOMAIN\USER id.
    if (stateCode == null || updateUserid == null || !updateUserid.contains("\\")
        || updated == null) {
      return null;
    }
    return switch (stateCode.trim()) {
      case "REJ" -> decisionDate == null || decisionDate.equals(updated) ? updateUserid : null;
      case "ISS" -> updated.equals(issuanceDate) ? updateUserid : null;
      default -> null;
    };
  }

  /** Why not, or null when it is allowed. */
  public static String issueBlockedReason(String stateCode) {
    return canIssue(stateCode)
        ? null
        : "A permit can be issued only for an application that is approved or issued.";
  }

  /**
   * Add Email's check (legacy emailValidator): the first failure's message, or null.
   */
  public static String validateEmail(String email, String reconfirmEmail) {
    String e = email == null ? "" : email;
    String r = reconfirmEmail == null ? "" : reconfirmEmail;
    if (e.isEmpty()) {
      return "Email is mandatory.";
    }
    if (!EMAIL.matcher(e).matches()) {
      return "Email has an invalid email format.";
    }
    if (r.isEmpty()) {
      return "Reconfirm Email is mandatory.";
    }
    if (!EMAIL.matcher(r).matches()) {
      return "Reconfirm Email has an invalid email format.";
    }
    if (!e.equals(r)) {
      return "The Email must equal Reconfirm Email.";
    }
    return null;
  }

  /**
   * Upload and Issue's checks (legacy's Upload chain: document name, file name, empty file, file
   * size, recipients — the first failure only), plus each recipient's format, which legacy
   * checked as it was added.
   *
   * @return the message, or null when the request may proceed
   */
  public static String validateIssue(
      String documentName, String fileName, long fileSize, List<String> recipients) {
    if (documentName == null || documentName.isEmpty()) {
      return "Document Name is mandatory.";
    }
    if (fileName == null || fileName.isBlank()) {
      return "File Name is mandatory.";
    }
    if (fileSize == 0) {
      return "The uploaded file was empty.";
    }
    if (fileSize >= MAX_UPLOAD_BYTES) {
      return "Uploaded files cannot be larger than 4.0Mb.";
    }
    if (recipients == null || recipients.isEmpty()) {
      return "Recipients is mandatory.";
    }
    for (String r : recipients) {
      if (r == null || !EMAIL.matcher(r).matches()) {
        return "Email has an invalid email format.";
      }
    }
    return null;
  }

  /** Whether the stored document's link fits the permit document column. */
  static boolean linkFits(String link) {
    return link != null && link.getBytes(StandardCharsets.UTF_8).length <= MAX_URI;
  }
}
