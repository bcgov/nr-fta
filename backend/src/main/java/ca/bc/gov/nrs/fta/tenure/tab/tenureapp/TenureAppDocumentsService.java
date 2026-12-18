package ca.bc.gov.nrs.fta.tenure.tab.tenureapp;

import ca.bc.gov.nrs.fta.integration.DocumentStore;
import ca.bc.gov.nrs.fta.integration.DocumentStore.RetrievedDocument;
import ca.bc.gov.nrs.fta.integration.IntegrationException;
import ca.bc.gov.nrs.fta.integration.IntegrationNotConfiguredException;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.TenureAppDocumentDtos.MapFeatureImageDto;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.TenureAppDocumentDtos.TenureAppExhibitADto;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.TenureAppDocumentDtos.TenureAppExhibitAUploadResult;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.TenureAppDocumentDtos.TenureAppFile;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.TenureAppDocumentsDao.AmbiguousDocumentException;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.TenureAppDocumentsDao.ExhibitA;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.TenureAppDocumentsDao.FeatureImage;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.TenureAppDocumentsDao.Target;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.TenureAppDtos.TenureAppPermitFile;
import java.util.Optional;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

/**
 * Legacy FTA950's per-application document actions:
 *
 * <ul>
 *   <li><b>Exhibit A</b> — the row's "Y" link to FTA304 (Fta304TenuremapAction): a PDF image is
 *       sent as the download {@code ta_<id>_exhibitA.pdf}; a JPG opened FTA304's page, its header
 *       ({@link #exhibitA}) above the image ({@link #exhibitAImage}).
 *   <li><b>Feature image</b> — FTA305 (Fta305FeaturemapAction), the "Y" link of a map feature
 *       on FTA952 and FTA905: as the Exhibit A, a PDF is the download
 *       {@code tamf_<id>_mapFeature.pdf}, a JPG opens FTA305's page, its header
 *       ({@link #featureImage}) above the image ({@link #featureImageFile}).
 *   <li><b>Upload Exhibit A</b> — FTA307 (Fta307UploadExhibitAAction.handleUpload): the form's
 *       checks, ExAClearanceAllowedValidator and FindConflictsValidator, then
 *       {@code FTA_307_UPLOAD_EXHIBIT_A} GET_BLOB and UPLOAD in one transaction.
 *   <li><b>Download Final Permit</b> (handleFinalPermit) and <b>Adjudication Report</b>
 *       (handleReport) — the recorded link ({@code FTA_GET_CP_DOCUMENT_URI},
 *       {@code FTA_GET_ADJUDICATION_RPT_URI}) read back from document storage. Legacy read every
 *       link from the NRS DMS; this app reads only its own store's ({@link DocumentStore}), so a
 *       link recorded by legacy FTA or by SNC is refused with a message saying where it lives.
 * </ul>
 */
@Service
public class TenureAppDocumentsService {

  private static final Logger LOG = LoggerFactory.getLogger(TenureAppDocumentsService.class);

  /** A recorded link this app's document storage cannot serve (legacy's NRS DMS, SNC). */
  static final String NOT_IN_STORE =
      "This document was filed in the NRS Document Management System (by legacy FTA or SNC),"
          + " which this application cannot reach. Open it from SNC or the NRS Document"
          + " Management System.";

  static final String NO_PERMIT_DOCUMENT = "No permit document is recorded for this application.";

  static final String SEVERAL_DOCUMENTS =
      "More than one document is recorded for this application, so it cannot be told which to"
          + " download.";

  static final String NO_EXHIBIT_A = "No Exhibit A image is stored for this application.";

  static final String NO_FEATURE_IMAGE = "No image is stored for this map feature.";

  private final TenureAppDocumentsDao dao;
  private final DocumentStore documents;
  private final TransactionTemplate tx;

  public TenureAppDocumentsService(
      TenureAppDocumentsDao dao,
      DocumentStore documents,
      PlatformTransactionManager transactionManager) {
    this.dao = dao;
    this.documents = documents;
    this.tx = new TransactionTemplate(transactionManager);
  }

  /** FTA304's header for one of the file's applications. */
  public TenureAppExhibitADto exhibitA(String forestFileId, long tenureAppId) {
    target(forestFileId, tenureAppId);
    ExhibitA e = read(tenureAppId);
    return new TenureAppExhibitADto(
        tenureAppId,
        e.forestFileId(),
        e.fileType(),
        e.description(),
        e.clientName(),
        e.submissionDate(),
        e.submissionArea(),
        e.submittedTo(),
        e.imageScale(),
        e.revisedBy(),
        e.revisedDate(),
        e.datum(),
        e.utmZone(),
        e.cascadeSplitCode(),
        e.bcgsMapSheetReferences(),
        e.mimeType(),
        e.image() != null && e.image().length > 0);
  }

  /**
   * The stored Exhibit A image: a JPG to show in place, anything else as legacy's PDF download.
   *
   * @throws ResponseStatusException 404 when none is stored (legacy showed "image missing")
   */
  public TenureAppFile exhibitAImage(String forestFileId, long tenureAppId) {
    target(forestFileId, tenureAppId);
    ExhibitA e = read(tenureAppId);
    if (e.image() == null || e.image().length == 0) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, NO_EXHIBIT_A);
    }
    return "JPG".equals(e.mimeType())
        ? new TenureAppFile("ta_" + tenureAppId + "_exhibitA.jpg", "image/jpeg", e.image(), true)
        : new TenureAppFile(
            "ta_" + tenureAppId + "_exhibitA.pdf", "application/pdf", e.image(), false);
  }

  /**
   * FTA305's header for one map feature.
   *
   * @throws ResponseStatusException 404 if the feature's application is not on the file
   */
  public MapFeatureImageDto featureImage(String forestFileId, long mapFeatureId) {
    FeatureImage f = readFeature(forestFileId, mapFeatureId);
    return new MapFeatureImageDto(
        mapFeatureId,
        f.featureTypeCode(),
        f.forestFileId(),
        f.cuttingPermitId(),
        f.cutBlockId(),
        f.chartAreaId(),
        f.mapBlockId(),
        f.hideCuttingPermit(),
        f.fileType(),
        f.description(),
        f.clientName(),
        f.submissionDate(),
        f.submissionArea(),
        f.submittedTo(),
        f.imageScale(),
        f.revisedBy(),
        f.revisedDate(),
        f.datum(),
        f.utmZone(),
        f.cascadeSplitCode(),
        f.bcgsMapSheetReferences(),
        f.mimeType(),
        f.image() != null && f.image().length > 0);
  }

  /**
   * The map feature's stored image: a JPG to show in place, anything else as legacy's PDF
   * download.
   *
   * @throws ResponseStatusException 404 when the feature is not on the file or none is stored
   */
  public TenureAppFile featureImageFile(String forestFileId, long mapFeatureId) {
    FeatureImage f = readFeature(forestFileId, mapFeatureId);
    if (f.image() == null || f.image().length == 0) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, NO_FEATURE_IMAGE);
    }
    return "JPG".equals(f.mimeType())
        ? new TenureAppFile(
            "tamf_" + mapFeatureId + "_mapFeature.jpg", "image/jpeg", f.image(), true)
        : new TenureAppFile(
            "tamf_" + mapFeatureId + "_mapFeature.pdf", "application/pdf", f.image(), false);
  }

  /**
   * Upload Exhibit A: replaces (or, when there is none, creates) the application's image.
   *
   * @throws ResponseStatusException 404 if the application is not on the file; 409 if it is
   *     rejected or being regenerated; 400 on a failed check or a package error
   */
  public TenureAppExhibitAUploadResult uploadExhibitA(
      String forestFileId, long tenureAppId, TenureAppPermitFile file, String userId) {
    Target t = target(forestFileId, tenureAppId);
    if (!TenureAppRules.canUploadExhibitA(t.stateCode(), t.regenInProgress())) {
      throw new ResponseStatusException(HttpStatus.CONFLICT,
          TenureAppRules.uploadBlockedReason(t.stateCode(), t.regenInProgress()));
    }
    String error = TenureAppRules.validateExhibitAUpload(
        file == null ? null : file.fileName(), file == null ? 0 : file.size());
    if (error != null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, error);
    }
    if (!TenureAppRules.clearanceAllowsUpload(t.assignedTo())) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, TenureAppRules.UPLOAD_NOT_ALLOWED);
    }
    if (!TenureAppRules.conflictsAllowUpload(dao.findConflict(tenureAppId))) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, TenureAppRules.UPLOAD_NOT_ALLOWED_CONFLICTS);
    }
    tx.executeWithoutResult(status -> {
      String message = TenureAppLegacyMessages.readable(
          dao.uploadExhibitA(tenureAppId, file.content(), userId, t));
      if (message != null) {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
      }
    });
    return new TenureAppExhibitAUploadResult(tenureAppId, TenureAppRules.EXHIBIT_A_UPLOADED);
  }

  /**
   * Download Final Permit: the issued permit's document.
   *
   * @throws ResponseStatusException 409 unless the application is issued, or when its document
   *     is not in this app's store; 404 when none is recorded
   */
  public TenureAppFile finalPermit(String forestFileId, long tenureAppId) {
    Target t = target(forestFileId, tenureAppId);
    if (!TenureAppRules.canDownloadFinalPermit(t.stateCode())) {
      throw new ResponseStatusException(HttpStatus.CONFLICT,
          "A final permit can be downloaded only for an issued application.");
    }
    String uri = lookUp(() -> dao.cpDocumentUri(tenureAppId));
    if (uri == null) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, NO_PERMIT_DOCUMENT);
    }
    return fetch(uri, tenureAppId, "permit");
  }

  /**
   * Adjudication Report.
   *
   * @throws ResponseStatusException 404 with legacy's message when none is recorded; 409 when it
   *     is not in this app's store
   */
  public TenureAppFile adjudicationReport(String forestFileId, long tenureAppId) {
    target(forestFileId, tenureAppId);
    String uri = lookUp(() -> dao.adjudicationReportUri(tenureAppId));
    if (uri == null) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, TenureAppRules.NO_ADJUDICATION_REPORT);
    }
    return fetch(uri, tenureAppId, "adjudication report");
  }

  private Target target(String forestFileId, long tenureAppId) {
    return dao.target(forestFileId, tenureAppId)
        .orElseThrow(() -> new ResponseStatusException(
            HttpStatus.NOT_FOUND, "Tenure application " + tenureAppId + " is not on this file."));
  }

  private ExhibitA read(long tenureAppId) {
    ExhibitA e = dao.exhibitA(tenureAppId);
    String message = TenureAppLegacyMessages.readable(e.error());
    if (message != null) {
      throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, message);
    }
    return e;
  }

  private FeatureImage readFeature(String forestFileId, long mapFeatureId) {
    if (!dao.featureOnFile(forestFileId, mapFeatureId)) {
      throw new ResponseStatusException(
          HttpStatus.NOT_FOUND, "Map feature " + mapFeatureId + " is not on this file.");
    }
    FeatureImage f = dao.featureImage(mapFeatureId);
    String message = TenureAppLegacyMessages.readable(f.error());
    if (message != null) {
      throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, message);
    }
    return f;
  }

  private static String lookUp(Supplier<String> lookup) {
    try {
      return lookup.get();
    } catch (AmbiguousDocumentException e) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, SEVERAL_DOCUMENTS, e);
    }
  }

  private TenureAppFile fetch(String uri, long tenureAppId, String what) {
    Optional<RetrievedDocument> doc;
    try {
      doc = documents.download(uri);
    } catch (IntegrationNotConfiguredException e) {
      throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, e.getMessage(), e);
    } catch (IntegrationException e) {
      LOG.warn("The {} of application {} could not be read: {}", what, tenureAppId,
          e.getMessage());
      throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, e.getMessage(), e);
    }
    RetrievedDocument d = doc.orElseThrow(
        () -> new ResponseStatusException(HttpStatus.CONFLICT, NOT_IN_STORE));
    return new TenureAppFile(d.fileName(), d.contentType(), d.content(), false);
  }
}
