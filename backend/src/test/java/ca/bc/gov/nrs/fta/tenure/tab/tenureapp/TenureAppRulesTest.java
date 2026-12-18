package ca.bc.gov.nrs.fta.tenure.tab.tenureapp;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Pins legacy FTA950's Spatial Submissions columns, Issue Permit gate and package messages. */
class TenureAppRulesTest {

  @Test
  void issuePermitOnlyForApprovedOrIssued() {
    assertThat(TenureAppRules.canIssue("APP")).isTrue();
    assertThat(TenureAppRules.canIssue("ISS")).isTrue();
    assertThat(TenureAppRules.issueBlockedReason("APP")).isNull();
    assertThat(TenureAppRules.canIssue("INB")).isFalse();
    assertThat(TenureAppRules.canIssue("REJ")).isFalse();
    assertThat(TenureAppRules.canIssue(null)).isFalse();
    assertThat(TenureAppRules.issueBlockedReason("INB"))
        .isEqualTo("A permit can be issued only for an application that is approved or issued.");
  }

  @Test
  void decidedByIsTheLastUpdaterOnlyWhenThatUpdateWasTheDecision() {
    LocalDate day = LocalDate.of(2026, 11, 10);
    LocalDate later = day.plusDays(3);
    // Issued: the issuing update is the last one.
    assertThat(TenureAppRules.decidedBy("ISS", "IDIR\\JSMITH", day, null, day))
        .isEqualTo("IDIR\\JSMITH");
    // Issued, then edited later: the updater is not the issuer.
    assertThat(TenureAppRules.decidedBy("ISS", "IDIR\\OTHER", later, null, day)).isNull();
    // Issued before ISSUANCE_DATE existed.
    assertThat(TenureAppRules.decidedBy("ISS", "IDIR\\JSMITH", day, null, null)).isNull();
    // Rejected through SNC, decision dated that day / a later edit.
    assertThat(TenureAppRules.decidedBy("REJ", "SCL\\SNCSC_WORKFLOW", day, day, null))
        .isEqualTo("SCL\\SNCSC_WORKFLOW");
    assertThat(TenureAppRules.decidedBy("REJ", "IDIR\\OTHER", later, day, null)).isNull();
    // Rejected through the old inbox: no decision date, the last updater stands.
    assertThat(TenureAppRules.decidedBy("REJ", "IDIR\\JSMITH", later, null, null))
        .isEqualTo("IDIR\\JSMITH");
    // A data fix's bare label is nobody.
    assertThat(TenureAppRules.decidedBy("REJ", "DATAFIX_ABP_2014", day, null, null)).isNull();
    // Not a decision.
    assertThat(TenureAppRules.decidedBy("APP", "IDIR\\JSMITH", day, day, null)).isNull();
    assertThat(TenureAppRules.decidedBy("INB", "IDIR\\JSMITH", day, null, null)).isNull();
    assertThat(TenureAppRules.decidedBy(null, "IDIR\\JSMITH", day, null, day)).isNull();
    assertThat(TenureAppRules.decidedBy("ISS", null, day, null, day)).isNull();
  }

  @Test
  void everyApplicationsBranchSelectsTheSubmitterAndLastUpdate() {
    for (String type : List.of("C01", "A01", "F05", "E01", "B07")) {
      assertThat(TenureAppService.applicationsSql(type))
          .as(type)
          .contains("AS submitted_by")
          .contains("AS update_userid")
          .contains("AS update_timestamp");
    }
  }

  @Test
  void addEmailChecksLikeLegacy() {
    assertThat(TenureAppRules.validateEmail("", "")).isEqualTo("Email is mandatory.");
    assertThat(TenureAppRules.validateEmail(null, null)).isEqualTo("Email is mandatory.");
    assertThat(TenureAppRules.validateEmail("not-an-email", ""))
        .isEqualTo("Email has an invalid email format.");
    assertThat(TenureAppRules.validateEmail("a.b@example.com", ""))
        .isEqualTo("Reconfirm Email is mandatory.");
    assertThat(TenureAppRules.validateEmail("a.b@example.com", "a.b@gov"))
        .isEqualTo("Reconfirm Email has an invalid email format.");
    assertThat(TenureAppRules.validateEmail("a.b@example.com", "c.d@example.com"))
        .isEqualTo("The Email must equal Reconfirm Email.");
    // Legacy compares exactly: case matters.
    assertThat(TenureAppRules.validateEmail("a.b@example.com", "A.B@example.com"))
        .isEqualTo("The Email must equal Reconfirm Email.");
    assertThat(TenureAppRules.validateEmail("first-last+x@example.com", "first-last+x@example.com"))
        .isNull();
  }

  @Test
  void uploadAndIssueChecksStopAtTheFirst() {
    List<String> to = List.of("a@example.com");
    assertThat(TenureAppRules.validateIssue("", null, 0, List.of()))
        .isEqualTo("Document Name is mandatory.");
    assertThat(TenureAppRules.validateIssue(null, "p.pdf", 10, to))
        .isEqualTo("Document Name is mandatory.");
    assertThat(TenureAppRules.validateIssue("Permit", " ", 10, to))
        .isEqualTo("File Name is mandatory.");
    assertThat(TenureAppRules.validateIssue("Permit", "p.pdf", 0, to))
        .isEqualTo("The uploaded file was empty.");
    assertThat(TenureAppRules.validateIssue("Permit", "p.pdf", 4_194_304L, to))
        .isEqualTo("Uploaded files cannot be larger than 4.0Mb.");
    assertThat(TenureAppRules.validateIssue("Permit", "p.pdf", 4_194_303L, to)).isNull();
    assertThat(TenureAppRules.validateIssue("Permit", "p.pdf", 10, List.of()))
        .isEqualTo("Recipients is mandatory.");
    assertThat(TenureAppRules.validateIssue("Permit", "p.pdf", 10, List.of("a@example.com", "x")))
        .isEqualTo("Email has an invalid email format.");
  }

  @Test
  void storedLinkMustFitTheColumn() {
    assertThat(TenureAppRules.linkFits("x".repeat(2000))).isTrue();
    assertThat(TenureAppRules.linkFits("x".repeat(2001))).isFalse();
    // The column holds 2000 bytes: 1001 two-byte characters are too many.
    assertThat(TenureAppRules.linkFits("é".repeat(1001))).isFalse();
    assertThat(TenureAppRules.linkFits(null)).isFalse();
  }

  @Test
  void timberLicenceColumns() {
    TenureAppColumns c = TenureAppColumns.of("A01", false, false, false, false, false);
    assertThat(c.status()).isTrue();
    assertThat(c.applicationType()).isTrue();
    assertThat(c.featureType()).isFalse();
    assertThat(c.chart()).isFalse();
    assertThat(c.cuttingPermit()).isTrue();
    assertThat(c.timberMark()).isTrue();
    assertThat(c.location()).isTrue();
    assertThat(c.pointOfCommencement()).isTrue();
    assertThat(c.area()).isTrue();
    assertThat(c.length()).isFalse();
    assertThat(c.cpLinksToPermit()).isTrue();
  }

  @Test
  void minorTslHasNoCpAndSomeTimberTypesNoTypeOrLink() {
    TenureAppColumns c = TenureAppColumns.of("A20", true, false, false, false, false);
    assertThat(c.cuttingPermit()).isFalse();
    assertThat(c.applicationType()).isFalse();
    assertThat(c.cpLinksToPermit()).isFalse();
  }

  @Test
  void chartFileShowsChartAndFeatureNotStatus() {
    TenureAppColumns c = TenureAppColumns.of("C01", false, false, false, false, false);
    assertThat(c.chart()).isTrue();
    assertThat(c.featureType()).isTrue();
    assertThat(c.status()).isFalse();
    assertThat(c.timberMark()).isFalse();
    assertThat(c.cpLinksToPermit()).isFalse();
  }

  @Test
  void rangeFileHasNoPofCOrArea() {
    TenureAppColumns c = TenureAppColumns.of("E01", false, false, false, true, false);
    assertThat(c.pointOfCommencement()).isFalse();
    assertThat(c.area()).isFalse();
  }

  @Test
  void f05ShowsLengthNotPofC() {
    TenureAppColumns c = TenureAppColumns.of("F05", false, false, false, false, false);
    assertThat(c.length()).isTrue();
    assertThat(c.pointOfCommencement()).isFalse();
    assertThat(c.area()).isTrue();
  }

  @Test
  void specialUseRoadWithRpHidesArea() {
    assertThat(TenureAppColumns.of("S01", false, false, false, false, true).area()).isFalse();
    assertThat(TenureAppColumns.of("S01", false, false, false, false, false).area()).isTrue();
    // The RP rule is S01/S02's only.
    assertThat(TenureAppColumns.of("B20", false, false, false, false, true).area()).isTrue();
  }

  @Test
  void singleMarkAndPermitTypes() {
    TenureAppColumns c = TenureAppColumns.of("B20", false, true, true, false, false);
    assertThat(c.timberMark()).isTrue();
    assertThat(c.location()).isTrue();
    assertThat(c.cuttingPermit()).isFalse();
  }

  @Test
  void ftcWarning() {
    String note = "NOTE: Information may not be displayed correctly for FTC submissions";
    assertThat(TenureAppColumns.warning("F05", false)).isEqualTo(note);
    assertThat(TenureAppColumns.warning("A28", false)).isEqualTo(note);
    assertThat(TenureAppColumns.warning("R01", true)).isEqualTo(note);
    assertThat(TenureAppColumns.warning("A01", false)).isNull();
  }

  @Test
  void applicationsBranchByFileType() {
    String c01 = TenureAppService.applicationsSql("C01");
    assertThat(c01).contains("feature_type_code = 'CH'");
    assertThat(TenureAppService.applicationsSql("A01")).contains("UNION").contains("'TU'");
    assertThat(TenureAppService.applicationsSql("F05")).contains("GROUP BY ta.tenure_app_id");
    assertThat(TenureAppService.applicationsSql("S01")).contains("ta.cutting_permit_id");
    assertThat(TenureAppService.applicationsSql("B20")).contains("'RPP'");
  }

  @Test
  void packageMessagesAreReadable() {
    assertThat(TenureAppLegacyMessages.readable(null)).isNull();
    assertThat(TenureAppLegacyMessages.readable("")).isNull();
    assertThat(TenureAppLegacyMessages.readable(
        "fta.web.error.user.custom.msg:The mark has no expiry date.;"))
        .isEqualTo("The mark has no expiry date.");
    assertThat(TenureAppLegacyMessages.readable(
        "fta.web.usr.database.record.invalid:FTA_950X_TEN_APP_ISSUE_PERMIT,ISSUE_PERMIT,"
            + "TENURE_APPLICATION;"))
        .isEqualTo("No Records Found. System Information: Table TENURE_APPLICATION"
            + " Package/Procedure FTA_950X_TEN_APP_ISSUE_PERMIT, ISSUE_PERMIT.");
    assertThat(TenureAppLegacyMessages.readable(
        "fta.web.usr.database.unexpected:FTA_950X_TEN_APP_ISSUE_PERMIT,ISSUE_PERMIT,-1,"
            + "ORA-00001: unique constraint (A,B) violated;"))
        .isEqualTo("An unexpected error has occurred in package/procedure"
            + " FTA_950X_TEN_APP_ISSUE_PERMIT, ISSUE_PERMIT - -1, ORA-00001: unique constraint"
            + " (A,B) violated Please contact System Support.");
  }

  @Test
  void exhibitALinkOnlyForAnImageOfAKnownType() {
    assertThat(TenureAppRules.canViewExhibitA(true, "PDF")).isTrue();
    assertThat(TenureAppRules.canViewExhibitA(true, "JPG")).isTrue();
    assertThat(TenureAppRules.canViewExhibitA(true, null)).isFalse();
    assertThat(TenureAppRules.canViewExhibitA(true, "TIF")).isFalse();
    assertThat(TenureAppRules.canViewExhibitA(false, "PDF")).isFalse();
  }

  @Test
  void uploadExhibitANotWhenRejectedOrRegenerating() {
    assertThat(TenureAppRules.canUploadExhibitA("INB", false)).isTrue();
    assertThat(TenureAppRules.canUploadExhibitA("APP", false)).isTrue();
    assertThat(TenureAppRules.canUploadExhibitA("ISS", false)).isTrue();
    assertThat(TenureAppRules.canUploadExhibitA(null, false)).isTrue();
    assertThat(TenureAppRules.uploadBlockedReason("ISS", false)).isNull();
    assertThat(TenureAppRules.canUploadExhibitA("REJ", false)).isFalse();
    assertThat(TenureAppRules.canUploadExhibitA("APP", true)).isFalse();
    assertThat(TenureAppRules.uploadBlockedReason("REJ", false)).contains("rejected");
    assertThat(TenureAppRules.uploadBlockedReason("APP", true)).contains("regenerated");
  }

  @Test
  void uploadExhibitAChecksAreFta307sInOrder() {
    assertThat(TenureAppRules.validateExhibitAUpload(" ", 0)).isEqualTo("File Name is mandatory.");
    assertThat(TenureAppRules.validateExhibitAUpload("ex.pdf", 0))
        .isEqualTo("The uploaded file was empty.");
    assertThat(TenureAppRules.validateExhibitAUpload("ex.pdf", 4_194_304L))
        .isEqualTo("Uploaded files cannot be larger than 4.0Mb.");
    assertThat(TenureAppRules.validateExhibitAUpload("ex.pdf", 4_194_303L)).isNull();
    // A non-PDF passes: legacy only asked the user to confirm.
    assertThat(TenureAppRules.validateExhibitAUpload("ex.jpg", 10)).isNull();
  }

  @Test
  void uploadExhibitAClearanceAndConflictChecks() {
    assertThat(TenureAppRules.clearanceAllowsUpload("SRM")).isFalse();
    assertThat(TenureAppRules.clearanceAllowsUpload("DIS")).isTrue();
    assertThat(TenureAppRules.clearanceAllowsUpload(null)).isTrue();
    assertThat(TenureAppRules.conflictsAllowUpload("Y")).isFalse();
    assertThat(TenureAppRules.conflictsAllowUpload("W")).isTrue();
    assertThat(TenureAppRules.conflictsAllowUpload("N")).isTrue();
  }

  @Test
  void finalPermitOnlyForIssued() {
    assertThat(TenureAppRules.canDownloadFinalPermit("ISS")).isTrue();
    assertThat(TenureAppRules.canDownloadFinalPermit("APP")).isFalse();
    assertThat(TenureAppRules.canDownloadFinalPermit(null)).isFalse();
  }

  @Test
  void regenerateIsDisabledAsUploadIs() {
    assertThat(TenureAppRules.canRegenerateExhibitA("INB", false)).isTrue();
    assertThat(TenureAppRules.canRegenerateExhibitA("APP", false)).isTrue();
    assertThat(TenureAppRules.canRegenerateExhibitA("REJ", false)).isFalse();
    assertThat(TenureAppRules.canRegenerateExhibitA("INB", true)).isFalse();
    assertThat(TenureAppRules.regenerateBlockedReason("INB", false)).isNull();
    assertThat(TenureAppRules.regenerateBlockedReason("INB", true))
        .isEqualTo("The Exhibit A is being regenerated.");
    assertThat(TenureAppRules.regenerateBlockedReason("REJ", false))
        .isEqualTo("An Exhibit A cannot be regenerated for a rejected application.");
  }

  @Test
  void regenerateChecksFta306sThreeChoices() {
    assertThat(TenureAppRules.validateExhibitARegen("A", "P", "20000")).isNull();
    assertThat(TenureAppRules.validateExhibitARegen("E", "L", "5000")).isNull();
    assertThat(TenureAppRules.validateExhibitARegen("", "P", "20000"))
        .isEqualTo("Map Size is required.");
    assertThat(TenureAppRules.validateExhibitARegen("A", null, "20000"))
        .isEqualTo("Orientation is required.");
    assertThat(TenureAppRules.validateExhibitARegen("A", "P", " "))
        .isEqualTo("Scale is required.");
    assertThat(TenureAppRules.validateExhibitARegen("F", "P", "20000"))
        .isEqualTo("Map Size must be A, B, C, D or E.");
    assertThat(TenureAppRules.validateExhibitARegen("A", "X", "20000"))
        .isEqualTo("Orientation must be L or P.");
    assertThat(TenureAppRules.validateExhibitARegen("A", "P", "1:20000"))
        .isEqualTo("Scale must be a whole number greater than zero.");
    assertThat(TenureAppRules.validateExhibitARegen("A", "P", "0"))
        .isEqualTo("Scale must be a whole number greater than zero.");
    assertThat(TenureAppRules.exhibitARegenRequested(42)).isEqualTo(
        "Exhibit A for tenure application id 42 will be regenerated. This may take several"
            + " minutes.");
  }
}
