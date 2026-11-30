package ca.bc.gov.nrs.fta.submission;

import ca.bc.gov.nrs.fta.submission.SubmissionIssue.Severity;
import ca.bc.gov.nrs.fta.submission.SubmissionIssue.Stage;
import ca.bc.gov.nrs.fta.submission.model.Submission;
import ca.bc.gov.nrs.fta.submission.model.Submission.Application;
import ca.bc.gov.nrs.fta.submission.model.Submission.HarvestWithCp;
import ca.bc.gov.nrs.fta.submission.read.SubmissionReader;
import ca.bc.gov.nrs.fta.submission.read.SubmissionReader.ReadResult;
import ca.bc.gov.nrs.fta.submission.rules.ApplicationRules;
import ca.bc.gov.nrs.fta.submission.rules.SubmissionMessages;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * Checks an FTA submission without writing anything: the file, its schema and geometry
 * ({@link SubmissionReader}), then FTASVC's application rules ({@link ApplicationRules}). The
 * database's own rules and load come after these (FTA_XML_VALIDATION, FTA_XML_PROCESS) and are
 * run by the submit step.
 */
@Service
public class SubmissionCheckService {

  static final String SQUARED_OFF_SQL =
      "SELECT COUNT(*) FROM the.squared_off_cp WHERE forest_file_id = ? AND cutting_permit_id = ?";

  private final SubmissionReader reader;
  private final SubmissionMessages messages;
  private final JdbcTemplate jdbc;

  public SubmissionCheckService(SubmissionReader reader, SubmissionMessages messages,
      JdbcTemplate jdbc) {
    this.reader = reader;
    this.messages = messages;
    this.jdbc = jdbc;
  }

  /** One application as the screen lists it. */
  public record ApplicationSummary(
      int index, String type, String typeLabel, String forestFileId, String cuttingPermitId,
      String purpose, String districtCode, int featureCount, Integer line, int errorCount) {}

  /**
   * What a check found.
   *
   * @param fileName      the file as uploaded
   * @param schemaVersion the {@code fta} schema version, once known
   * @param valid         no errors anywhere
   * @param clientNumber  the submitting client, once read
   * @param districtCode  the submitter's district, once read
   * @param applications  the applications read (empty when the file could not be read)
   * @param issues        every problem, file-level first, then by application and line
   */
  public record CheckResult(
      String fileName, Integer schemaVersion, boolean valid, String clientNumber,
      String districtCode, List<ApplicationSummary> applications, List<SubmissionIssue> issues) {}

  public CheckResult check(String fileName, byte[] content) {
    ReadResult read = reader.read(fileName, content);
    List<SubmissionIssue> issues = new ArrayList<>(read.issues());
    if (read.submission().isEmpty()) {
      return result(fileName, read.schemaVersion(), null, issues);
    }
    Submission submission = read.submission().get();
    ApplicationRules rules = new ApplicationRules(this::squaredOff);
    for (Application app : submission.applications()) {
      for (ApplicationRules.Finding f : rules.check(app)) {
        issues.add(new SubmissionIssue(Stage.RULE, Severity.ERROR, key(f.key()),
            messages.text(f.key()), app.line(), null, app.index(), f.feature()));
      }
    }
    return result(fileName, read.schemaVersion(), submission, issues);
  }

  private boolean squaredOff(String forestFileId, String cuttingPermitId) {
    if (forestFileId == null || cuttingPermitId == null) {
      return false;
    }
    Integer n = jdbc.queryForObject(SQUARED_OFF_SQL, Integer.class, forestFileId, cuttingPermitId);
    return n != null && n > 0;
  }

  private static CheckResult result(String fileName, Integer version, Submission submission,
      List<SubmissionIssue> issues) {
    issues.sort(Comparator
        .comparing((SubmissionIssue i) -> i.application() == null ? 0 : i.application())
        .thenComparing(i -> i.line() == null ? Integer.MAX_VALUE : i.line()));
    List<ApplicationSummary> apps = submission == null ? List.of()
        : submission.applications().stream().map(a -> summary(a, issues)).toList();
    boolean valid = issues.stream().noneMatch(i -> i.severity() == Severity.ERROR);
    return new CheckResult(fileName, version, valid,
        submission == null ? null : submission.clientNumber(),
        submission == null ? null : submission.districtCode(), apps, List.copyOf(issues));
  }

  private static ApplicationSummary summary(Application a, List<SubmissionIssue> issues) {
    int errors = (int) issues.stream()
        .filter(i -> i.severity() == Severity.ERROR && Integer.valueOf(a.index()).equals(i.application()))
        .count();
    return new ApplicationSummary(a.index(), a.type().name(), a.type().label(), a.forestFileId(),
        a instanceof HarvestWithCp cp ? cp.cuttingPermitId() : null, a.purpose(), a.districtCode(),
        a.featureCount(), a.line(), errors);
  }

  private static String key(String keyAndParams) {
    int colon = keyAndParams.indexOf(':');
    return colon < 0 ? keyAndParams : keyAndParams.substring(0, colon);
  }
}
