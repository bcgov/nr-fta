package ca.bc.gov.nrs.fta.tenure.tab.notes;

import ca.bc.gov.nrs.fta.security.RoleConstants;
import ca.bc.gov.nrs.fta.tenure.tab.notes.NotesDtos.NotesAddRequest;
import ca.bc.gov.nrs.fta.tenure.tab.notes.NotesDtos.NotesListDto;
import ca.bc.gov.nrs.fta.tenure.tab.notes.NotesDtos.NotesUpdateRequest;
import ca.bc.gov.nrs.fta.util.JwtPrincipalUtil;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Tenure Notes tab API (legacy FTA970): {@code GET /api/fta/tenures/{forestFileId}/notes},
 * {@code POST} the same path with {@code {"note": "..."}}, and
 * {@code PUT …/notes/{noteId}} with {@code {"note": "...", "revisionCount": n}}. Reads follow
 * the tenure's read rule; the writes are open to the note-writing roles
 * ({@code ApiAuthorizationCustomizer}), and a change further to the note's author or an
 * Administrator. The audit user id comes from the JWT.
 */
@RestController
@RequestMapping("/api/fta/tenures")
public class NotesController {

  private final NotesService notesService;

  public NotesController(NotesService notesService) {
    this.notesService = notesService;
  }

  @GetMapping("/{forestFileId}/notes")
  public NotesListDto list(@PathVariable String forestFileId, JwtAuthenticationToken principal) {
    return notesService.list(forestFileId, userId(principal), isAdmin(principal));
  }

  @PostMapping("/{forestFileId}/notes")
  @ResponseStatus(HttpStatus.CREATED)
  public NotesListDto add(
      @PathVariable String forestFileId,
      @RequestBody NotesAddRequest request,
      JwtAuthenticationToken principal) {
    notesService.add(forestFileId, request == null ? null : request.note(), userId(principal));
    return list(forestFileId, principal);
  }

  @PutMapping("/{forestFileId}/notes/{noteId}")
  public NotesListDto update(
      @PathVariable String forestFileId,
      @PathVariable long noteId,
      @RequestBody NotesUpdateRequest request,
      JwtAuthenticationToken principal) {
    notesService.update(forestFileId, noteId,
        request == null ? null : request.note(),
        request == null ? null : request.revisionCount(),
        userId(principal), isAdmin(principal));
    return list(forestFileId, principal);
  }

  private static String userId(JwtAuthenticationToken principal) {
    return principal == null ? null : JwtPrincipalUtil.getAuditUserId(principal);
  }

  private static boolean isAdmin(JwtAuthenticationToken principal) {
    return principal != null && principal.getAuthorities().stream()
        .anyMatch(a -> RoleConstants.ADMIN_AUTHORITY.equals(a.getAuthority()));
  }
}
