package ca.bc.gov.nrs.fta.tenure.tab.tenureapp;

import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.TenureAppDocumentDtos.TenureAppExhibitADto;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.TenureAppDocumentDtos.TenureAppExhibitAUploadResult;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.TenureAppDocumentDtos.TenureAppFile;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.TenureAppDtos.TenureAppPermitFile;
import ca.bc.gov.nrs.fta.util.JwtPrincipalUtil;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * The tenure "Tenure application" tab's per-application documents (legacy FTA950's row actions):
 *
 * <ul>
 *   <li>{@code GET .../tenure-applications/{tenureAppId}/exhibit-a} — FTA304's header;
 *   <li>{@code GET .../exhibit-a/image} — the Exhibit A: a JPG inline, a PDF as a download;
 *   <li>{@code POST .../exhibit-a}, multipart {@code file} — FTA307 Upload Exhibit A (FTA_ADMIN
 *       and FTA_HARVEST_AUTH_SENIOR_ADMIN; see ApiAuthorizationCustomizer);
 *   <li>{@code GET .../final-permit} — Download Final Permit;
 *   <li>{@code GET .../adjudication-report} — Adjudication Report.
 * </ul>
 */
@RestController
@RequestMapping("/api/fta/tenures/{forestFileId}/tenure-applications/{tenureAppId}")
public class TenureAppDocumentsController {

  private final TenureAppDocumentsService service;

  public TenureAppDocumentsController(TenureAppDocumentsService service) {
    this.service = service;
  }

  @GetMapping("/exhibit-a")
  public TenureAppExhibitADto exhibitA(
      @PathVariable String forestFileId, @PathVariable long tenureAppId) {
    return service.exhibitA(forestFileId, tenureAppId);
  }

  @GetMapping("/exhibit-a/image")
  public ResponseEntity<byte[]> exhibitAImage(
      @PathVariable String forestFileId, @PathVariable long tenureAppId) {
    return file(service.exhibitAImage(forestFileId, tenureAppId));
  }

  @PostMapping(value = "/exhibit-a", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public TenureAppExhibitAUploadResult uploadExhibitA(
      @PathVariable String forestFileId,
      @PathVariable long tenureAppId,
      @RequestParam(required = false) MultipartFile file,
      JwtAuthenticationToken principal) {
    TenureAppPermitFile upload;
    try {
      upload = file == null
          ? null
          : new TenureAppPermitFile(file.getOriginalFilename(), file.getBytes());
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
    return service.uploadExhibitA(
        forestFileId, tenureAppId, upload, JwtPrincipalUtil.getAuditUserId(principal));
  }

  @GetMapping("/final-permit")
  public ResponseEntity<byte[]> finalPermit(
      @PathVariable String forestFileId, @PathVariable long tenureAppId) {
    return file(service.finalPermit(forestFileId, tenureAppId));
  }

  @GetMapping("/adjudication-report")
  public ResponseEntity<byte[]> adjudicationReport(
      @PathVariable String forestFileId, @PathVariable long tenureAppId) {
    return file(service.adjudicationReport(forestFileId, tenureAppId));
  }

  /** The file with its type and name; non-ASCII names in RFC 5987 form. */
  static ResponseEntity<byte[]> file(TenureAppFile f) {
    ContentDisposition.Builder disposition = f.inline()
        ? ContentDisposition.inline()
        : ContentDisposition.attachment();
    String name = f.fileName() == null ? "document" : f.fileName();
    if (StandardCharsets.US_ASCII.newEncoder().canEncode(name)) {
      disposition.filename(name);
    } else {
      disposition.filename(name, StandardCharsets.UTF_8);
    }
    MediaType type;
    try {
      type = MediaType.parseMediaType(f.contentType());
    } catch (RuntimeException e) {
      type = MediaType.APPLICATION_OCTET_STREAM;
    }
    return ResponseEntity.ok()
        .contentType(type)
        .header(HttpHeaders.CONTENT_DISPOSITION, disposition.build().toString())
        .body(f.content());
  }
}
