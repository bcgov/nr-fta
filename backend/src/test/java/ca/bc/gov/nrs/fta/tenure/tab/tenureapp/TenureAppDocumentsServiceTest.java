package ca.bc.gov.nrs.fta.tenure.tab.tenureapp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import ca.bc.gov.nrs.fta.integration.DocumentStore;
import ca.bc.gov.nrs.fta.integration.DocumentStore.RetrievedDocument;
import ca.bc.gov.nrs.fta.integration.IntegrationException;
import ca.bc.gov.nrs.fta.integration.IntegrationNotConfiguredException;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.TenureAppDocumentDtos.MapFeatureImageDto;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.TenureAppDocumentDtos.TenureAppExhibitADto;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.TenureAppDocumentDtos.TenureAppFile;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.TenureAppDocumentsDao.AmbiguousDocumentException;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.TenureAppDocumentsDao.ExhibitA;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.TenureAppDocumentsDao.FeatureImage;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.TenureAppDocumentsDao.Target;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.TenureAppDtos.TenureAppPermitFile;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.SimpleTransactionStatus;
import org.springframework.web.server.ResponseStatusException;

/** Legacy FTA950's document actions: Exhibit A, FTA307 upload, final permit, adjudication. */
class TenureAppDocumentsServiceTest {

  private static final String FILE = "A12345";
  private static final long APP = 77L;
  private static final String USER = "IDIR\\JSMITH";
  private static final byte[] PDF = {'%', 'P', 'D', 'F'};
  private static final String OUR_LINK = "https://s3.example.com/fta/A12345/permit1.pdf";
  private static final String DMS_LINK = "https://dms.example.com/documents/123";

  private TenureAppDocumentsDao dao;
  private DocumentStore documents;
  private PlatformTransactionManager tm;
  private TenureAppDocumentsService service;

  @BeforeEach
  void setUp() {
    dao = mock(TenureAppDocumentsDao.class);
    documents = mock(DocumentStore.class);
    tm = mock(PlatformTransactionManager.class);
    when(tm.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
    service = new TenureAppDocumentsService(dao, documents, tm);
    when(dao.target(FILE, APP)).thenReturn(Optional.of(target("APP", false, "DIS")));
    when(dao.findConflict(APP)).thenReturn("N");
    when(dao.uploadExhibitA(anyLong(), any(), any(), any())).thenReturn(null);
  }

  private static Target target(String state, boolean regen, String assignedTo) {
    return new Target(state, regen, assignedTo, "4", "2");
  }

  private static ExhibitA exhibitA(String mime, byte[] image) {
    return new ExhibitA(null, FILE, "A01 - Forest Licence", "Block 1", "2026-01-02", "1:20000",
        "DCK - Chilliwack", "12.5000", "N", "Acme Ltd.", "092H.001, 092H.002", "NAD 83", null,
        null, "NOT AVAILABLE", mime, image);
  }

  private static TenureAppPermitFile pdf() {
    return new TenureAppPermitFile("exhibit.pdf", PDF);
  }

  // ── Exhibit A ────────────────────────────────────────────────────────────

  @Test
  void aPdfExhibitAIsLegacysDownload() {
    when(dao.exhibitA(APP)).thenReturn(exhibitA("PDF", PDF));

    TenureAppFile f = service.exhibitAImage(FILE, APP);

    assertThat(f.fileName()).isEqualTo("ta_77_exhibitA.pdf");
    assertThat(f.contentType()).isEqualTo("application/pdf");
    assertThat(f.inline()).isFalse();
    assertThat(f.content()).isEqualTo(PDF);
  }

  @Test
  void aJpgExhibitAIsShownInPlace() {
    when(dao.exhibitA(APP)).thenReturn(exhibitA("JPG", PDF));

    TenureAppFile f = service.exhibitAImage(FILE, APP);

    assertThat(f.contentType()).isEqualTo("image/jpeg");
    assertThat(f.inline()).isTrue();
  }

  @Test
  void theHeaderIsFta304s() {
    when(dao.exhibitA(APP)).thenReturn(exhibitA("JPG", PDF));

    TenureAppExhibitADto h = service.exhibitA(FILE, APP);

    assertThat(h.tenureAppId()).isEqualTo(APP);
    assertThat(h.clientName()).isEqualTo("Acme Ltd.");
    assertThat(h.submittedTo()).isEqualTo("DCK - Chilliwack");
    assertThat(h.bcgsMapSheetReferences()).isEqualTo("092H.001, 092H.002");
    assertThat(h.mimeType()).isEqualTo("JPG");
    assertThat(h.hasImage()).isTrue();
  }

  @Test
  void noStoredImageIsNotFound() {
    when(dao.exhibitA(APP)).thenReturn(exhibitA("PDF", new byte[0]));

    assertThatThrownBy(() -> service.exhibitAImage(FILE, APP))
        .isInstanceOfSatisfying(ResponseStatusException.class, e -> {
          assertThat(e.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
          assertThat(e.getReason()).isEqualTo(TenureAppDocumentsService.NO_EXHIBIT_A);
        });
  }

  @Test
  void anApplicationNotOnTheFileIsNotFound() {
    when(dao.target(FILE, 9L)).thenReturn(Optional.empty());

    assertThatThrownBy(() -> service.exhibitAImage(FILE, 9L))
        .isInstanceOfSatisfying(ResponseStatusException.class,
            e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));
    verify(dao, never()).exhibitA(anyLong());
  }

  // ── Upload Exhibit A ─────────────────────────────────────────────────────

  @Test
  void uploadRunsThePackageInATransactionAndConfirms() {
    var result = service.uploadExhibitA(FILE, APP, pdf(), USER);

    verify(dao).uploadExhibitA(APP, PDF, USER, target("APP", false, "DIS"));
    verify(tm).commit(any(TransactionStatus.class));
    assertThat(result.message()).isEqualTo("The Exhibit A has been successfully uploaded.");
  }

  @Test
  void aPackageErrorRollsBackWithItsText() {
    when(dao.uploadExhibitA(anyLong(), any(), any(), any())).thenReturn(
        "fta.web.usr.database.record.modified:FTA_307_UPLOAD_EXHIBIT_A,UPLOAD,"
            + "TENURE_APPLICATION;");

    assertThatThrownBy(() -> service.uploadExhibitA(FILE, APP, pdf(), USER))
        .isInstanceOfSatisfying(ResponseStatusException.class, e -> {
          assertThat(e.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
          assertThat(e.getReason()).contains("modified by another user")
              .contains("TENURE_APPLICATION");
        });
    verify(tm).rollback(any(TransactionStatus.class));
  }

  @Test
  void uploadIsRefusedForARejectedOrRegeneratingApplication() {
    when(dao.target(FILE, APP)).thenReturn(Optional.of(target("REJ", false, null)));
    assertThatThrownBy(() -> service.uploadExhibitA(FILE, APP, pdf(), USER))
        .isInstanceOfSatisfying(ResponseStatusException.class,
            e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.CONFLICT));

    when(dao.target(FILE, APP)).thenReturn(Optional.of(target("INB", true, null)));
    assertThatThrownBy(() -> service.uploadExhibitA(FILE, APP, pdf(), USER))
        .isInstanceOfSatisfying(ResponseStatusException.class,
            e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.CONFLICT));
    verify(dao, never()).uploadExhibitA(anyLong(), any(), any(), any());
  }

  @Test
  void uploadChecksTheFileFirst() {
    assertThatThrownBy(() -> service.uploadExhibitA(
        FILE, APP, new TenureAppPermitFile("exhibit.pdf", new byte[0]), USER))
        .isInstanceOfSatisfying(ResponseStatusException.class,
            e -> assertThat(e.getReason()).isEqualTo("The uploaded file was empty."));
    assertThatThrownBy(() -> service.uploadExhibitA(FILE, APP, null, USER))
        .isInstanceOfSatisfying(ResponseStatusException.class,
            e -> assertThat(e.getReason()).isEqualTo("File Name is mandatory."));
    verifyNoInteractions(tm);
  }

  @Test
  void uploadIsRefusedWhenAssignedToMsrmOrWithUnresolvedConflicts() {
    when(dao.target(FILE, APP)).thenReturn(Optional.of(target("INB", false, "SRM")));
    assertThatThrownBy(() -> service.uploadExhibitA(FILE, APP, pdf(), USER))
        .isInstanceOfSatisfying(ResponseStatusException.class,
            e -> assertThat(e.getReason()).isEqualTo(TenureAppRules.UPLOAD_NOT_ALLOWED));

    when(dao.target(FILE, APP)).thenReturn(Optional.of(target("INB", false, "DIS")));
    when(dao.findConflict(APP)).thenReturn("Y");
    assertThatThrownBy(() -> service.uploadExhibitA(FILE, APP, pdf(), USER))
        .isInstanceOfSatisfying(ResponseStatusException.class, e -> assertThat(e.getReason())
            .isEqualTo(TenureAppRules.UPLOAD_NOT_ALLOWED_CONFLICTS));
    verify(dao, never()).uploadExhibitA(anyLong(), any(), any(), any());
  }

  @Test
  void excludedConflictsDoNotBlockTheUpload() {
    when(dao.findConflict(APP)).thenReturn("W");

    service.uploadExhibitA(FILE, APP, pdf(), USER);

    verify(dao).uploadExhibitA(anyLong(), any(), any(), any());
  }

  // ── Final permit, adjudication report ────────────────────────────────────

  @Test
  void theFinalPermitIsServedFromOurStore() {
    when(dao.target(FILE, APP)).thenReturn(Optional.of(target("ISS", false, null)));
    when(dao.cpDocumentUri(APP)).thenReturn(OUR_LINK);
    when(documents.download(OUR_LINK)).thenReturn(
        Optional.of(new RetrievedDocument("permit.pdf", "application/pdf", PDF)));

    TenureAppFile f = service.finalPermit(FILE, APP);

    assertThat(f.fileName()).isEqualTo("permit.pdf");
    assertThat(f.content()).isEqualTo(PDF);
    assertThat(f.inline()).isFalse();
  }

  @Test
  void theFinalPermitOnlyForAnIssuedApplication() {
    assertThatThrownBy(() -> service.finalPermit(FILE, APP))
        .isInstanceOfSatisfying(ResponseStatusException.class,
            e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.CONFLICT));
    verifyNoInteractions(documents);
  }

  @Test
  void aDmsLinkIsRefusedWithWhereItLives() {
    when(dao.target(FILE, APP)).thenReturn(Optional.of(target("ISS", false, null)));
    when(dao.cpDocumentUri(APP)).thenReturn(DMS_LINK);
    when(documents.download(DMS_LINK)).thenReturn(Optional.empty());

    assertThatThrownBy(() -> service.finalPermit(FILE, APP))
        .isInstanceOfSatisfying(ResponseStatusException.class, e -> {
          assertThat(e.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
          assertThat(e.getReason()).isEqualTo(TenureAppDocumentsService.NOT_IN_STORE);
        });
  }

  @Test
  void noOrSeveralPermitDocumentsAreSaid() {
    when(dao.target(FILE, APP)).thenReturn(Optional.of(target("ISS", false, null)));
    when(dao.cpDocumentUri(APP)).thenReturn(null);
    assertThatThrownBy(() -> service.finalPermit(FILE, APP))
        .isInstanceOfSatisfying(ResponseStatusException.class, e -> assertThat(e.getReason())
            .isEqualTo(TenureAppDocumentsService.NO_PERMIT_DOCUMENT));

    when(dao.cpDocumentUri(APP)).thenThrow(new AmbiguousDocumentException(null));
    assertThatThrownBy(() -> service.finalPermit(FILE, APP))
        .isInstanceOfSatisfying(ResponseStatusException.class, e -> assertThat(e.getReason())
            .isEqualTo(TenureAppDocumentsService.SEVERAL_DOCUMENTS));
  }

  @Test
  void noAdjudicationReportIsLegacysMessage() {
    when(dao.adjudicationReportUri(APP)).thenReturn(null);

    assertThatThrownBy(() -> service.adjudicationReport(FILE, APP))
        .isInstanceOfSatisfying(ResponseStatusException.class, e -> {
          assertThat(e.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
          assertThat(e.getReason())
              .isEqualTo("Adjudication Report URI not found. Please retrieve from SNC.");
        });
  }

  @Test
  void theAdjudicationReportIsServedFromOurStoreInAnyState() {
    when(dao.target(FILE, APP)).thenReturn(Optional.of(target("INB", false, null)));
    when(dao.adjudicationReportUri(APP)).thenReturn(OUR_LINK);
    when(documents.download(OUR_LINK)).thenReturn(
        Optional.of(new RetrievedDocument("adj.pdf", "application/pdf", PDF)));

    assertThat(service.adjudicationReport(FILE, APP).fileName()).isEqualTo("adj.pdf");
  }

  @Test
  void storageProblemsAreGatewayOrUnavailable() {
    when(dao.adjudicationReportUri(APP)).thenReturn(OUR_LINK);
    when(documents.download(OUR_LINK))
        .thenThrow(new IntegrationException("Document storage could not be reached.", null))
        .thenThrow(new IntegrationNotConfiguredException("not configured"));

    assertThatThrownBy(() -> service.adjudicationReport(FILE, APP))
        .isInstanceOfSatisfying(ResponseStatusException.class,
            e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.BAD_GATEWAY));
    assertThatThrownBy(() -> service.adjudicationReport(FILE, APP))
        .isInstanceOfSatisfying(ResponseStatusException.class,
            e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE));
  }

  // ── Response ─────────────────────────────────────────────────────────────

  @Test
  void filesCarryTheirTypeAndName() {
    ResponseEntity<byte[]> pdf = TenureAppDocumentsController.file(
        new TenureAppFile("ta_77_exhibitA.pdf", "application/pdf", PDF, false));
    assertThat(pdf.getHeaders().getContentType()).hasToString("application/pdf");
    assertThat(pdf.getHeaders().getFirst("Content-Disposition"))
        .isEqualTo("attachment; filename=\"ta_77_exhibitA.pdf\"");

    ResponseEntity<byte[]> jpg = TenureAppDocumentsController.file(
        new TenureAppFile("é.jpg", "image/jpeg", PDF, true));
    assertThat(jpg.getHeaders().getFirst("Content-Disposition"))
        .startsWith("inline; filename=").contains("UTF-8''%C3%A9.jpg");

    ResponseEntity<byte[]> odd = TenureAppDocumentsController.file(
        new TenureAppFile("x", "not a type", PDF, false));
    assertThat(odd.getHeaders().getContentType()).hasToString("application/octet-stream");
  }

  // ── Feature image (FTA305) ───────────────────────────────────────────────

  private static final long FEATURE = 900L;

  private static FeatureImage featureImage(String mime, byte[] image) {
    return new FeatureImage(null, "CB", FILE, "12", "B1", null, null, "A01 - Forest Licence",
        "Block 1", "2026-01-02", "1:20000", "DCK - Chilliwack", "3.2000", "N", "Acme Ltd.",
        "092H.001", "NAD 83", null, null, "NOT AVAILABLE", true, mime, image);
  }

  @Test
  void aFeatureImageHeaderCarriesTheFeaturesIdentification() {
    when(dao.featureOnFile(FILE, FEATURE)).thenReturn(true);
    when(dao.featureImage(FEATURE)).thenReturn(featureImage("JPG", new byte[] {1}));

    MapFeatureImageDto d = service.featureImage(FILE, FEATURE);

    assertThat(d.mapFeatureId()).isEqualTo(FEATURE);
    assertThat(d.featureTypeCode()).isEqualTo("CB");
    assertThat(d.cutBlockId()).isEqualTo("B1");
    assertThat(d.hideCuttingPermit()).isTrue();
    assertThat(d.submissionArea()).isEqualTo("3.2000");
    assertThat(d.hasImage()).isTrue();
  }

  @Test
  void aJpgFeatureImageIsShownAndAPdfIsLegacysDownload() {
    when(dao.featureOnFile(FILE, FEATURE)).thenReturn(true);
    when(dao.featureImage(FEATURE)).thenReturn(featureImage("JPG", new byte[] {1}));
    TenureAppFile jpg = service.featureImageFile(FILE, FEATURE);
    assertThat(jpg.inline()).isTrue();
    assertThat(jpg.contentType()).isEqualTo("image/jpeg");
    assertThat(jpg.fileName()).isEqualTo("tamf_900_mapFeature.jpg");

    when(dao.featureImage(FEATURE)).thenReturn(featureImage("PDF", PDF));
    TenureAppFile pdf = service.featureImageFile(FILE, FEATURE);
    assertThat(pdf.inline()).isFalse();
    assertThat(pdf.contentType()).isEqualTo("application/pdf");
    assertThat(pdf.fileName()).isEqualTo("tamf_900_mapFeature.pdf");
  }

  @Test
  void aMissingFeatureImageOrAFeatureOffTheFileIsNotFound() {
    when(dao.featureOnFile(FILE, FEATURE)).thenReturn(true);
    when(dao.featureImage(FEATURE)).thenReturn(featureImage("JPG", null));
    assertThatThrownBy(() -> service.featureImageFile(FILE, FEATURE))
        .isInstanceOfSatisfying(ResponseStatusException.class,
            e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));

    when(dao.featureOnFile(FILE, FEATURE)).thenReturn(false);
    assertThatThrownBy(() -> service.featureImage(FILE, FEATURE))
        .isInstanceOfSatisfying(ResponseStatusException.class,
            e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));
  }
}
