package ca.bc.gov.nrs.fta.mark.controller;

import ca.bc.gov.nrs.fta.mark.dto.MarkNoteRequest;
import ca.bc.gov.nrs.fta.mark.service.MarkNoteWriteService;
import ca.bc.gov.nrs.fta.util.JwtPrincipalUtil;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * Private mark notes API — {@code POST /api/fta/marks/{id}/notes} (add a note) and
 * {@code PUT /api/fta/marks/{id}/notes/{noteId}} (change one; its author only).
 * As on the detail endpoint, the id is the timber mark, or the certificate with
 * {@code ?by=certificate}. Write access is {@code FTA_ADMIN} or the Headquarters timber mark
 * role: {@code ApiAuthorizationCustomizer} admits both timber mark roles, and the district's is
 * refused here ({@code MarkEditRules#notes}). The audit user id is taken from the
 * authenticated JWT.
 */
@RestController
@RequestMapping("/api/fta/marks")
public class MarkNoteWriteController {

  private final MarkNoteWriteService markNoteWriteService;

  public MarkNoteWriteController(MarkNoteWriteService markNoteWriteService) {
    this.markNoteWriteService = markNoteWriteService;
  }

  @PostMapping("/{markNumber}/notes")
  public ResponseEntity<Map<String, String>> add(
      @PathVariable String markNumber,
      @RequestParam(required = false) String by,
      @RequestBody MarkNoteRequest request,
      JwtAuthenticationToken principal) {
    if (MarkDetailController.isDistrictUser(principal)) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "A district cannot add notes.");
    }
    String userId = JwtPrincipalUtil.getAuditUserId(principal);
    String forestFileId = markNoteWriteService.add(
        markNumber, "certificate".equals(by), request.note(), userId);
    return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("forestFileId", forestFileId));
  }

  @PutMapping("/{markNumber}/notes/{noteId}")
  public ResponseEntity<Void> update(
      @PathVariable String markNumber,
      @PathVariable long noteId,
      @RequestParam(required = false) String by,
      @RequestBody MarkNoteRequest request,
      JwtAuthenticationToken principal) {
    if (MarkDetailController.isDistrictUser(principal)) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "A district cannot change notes.");
    }
    markNoteWriteService.update(markNumber, "certificate".equals(by), noteId,
        request == null ? null : request.note(),
        request == null ? null : request.revisionCount(),
        JwtPrincipalUtil.getAuditUserId(principal));
    return ResponseEntity.noContent().build();
  }
}
