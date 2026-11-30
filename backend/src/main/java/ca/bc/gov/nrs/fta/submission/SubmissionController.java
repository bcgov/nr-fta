package ca.bc.gov.nrs.fta.submission;

import ca.bc.gov.nrs.fta.submission.SubmissionCheckService.CheckResult;
import java.io.IOException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

/**
 * FTA electronic submissions, the upload licensees made through ESF in legacy.
 *
 * <p>{@code POST /api/fta/submissions/check} reads and checks a file without writing anything
 * and answers 200 with every issue found, valid or not, so the screen can list them.
 */
@RestController
@RequestMapping("/api/fta/submissions")
public class SubmissionController {

  private final SubmissionCheckService checks;

  public SubmissionController(SubmissionCheckService checks) {
    this.checks = checks;
  }

  @PostMapping("/check")
  public CheckResult check(@RequestParam("file") MultipartFile file) {
    try {
      return checks.check(file.getOriginalFilename(), file.getBytes());
    } catch (IOException e) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The file could not be read.");
    }
  }
}
