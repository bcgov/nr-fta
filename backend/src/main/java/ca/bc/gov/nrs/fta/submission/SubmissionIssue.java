package ca.bc.gov.nrs.fta.submission;

/**
 * One problem found in an FTA submission, for the upload screen's issues table.
 *
 * <p>Legacy reported these as flat strings: ESF's schema and geometry messages ("Line: 12 Column:
 * 8: …") and FTASVC's per-application texts from {@code FTA_ERROR_REFERENCE}. Here each carries
 * where it was found, so the screen can group them by application and point at the line.
 *
 * @param stage       which check found it
 * @param severity    {@link Severity#ERROR} blocks the submission (or its application);
 *                    {@link Severity#WARNING} does not
 * @param code        the legacy message key ({@code fta.submission.cb.pna.required}) or the
 *                    schema validator's code ({@code cvc-complex-type.2.4.a}); null if none
 * @param message     the text shown
 * @param line        the file's line, when known
 * @param column      the line's column, when known
 * @param application the application it belongs to (1-based position in the file), or null for
 *                    the file as a whole
 * @param feature     the cutting permit, cut block or map block it is about ("Cut Block ID 12"),
 *                    or null
 */
public record SubmissionIssue(
    Stage stage,
    Severity severity,
    String code,
    String message,
    Integer line,
    Integer column,
    Integer application,
    String feature) {

  /** The check that found an issue, in the order they run. */
  public enum Stage {
    /** The file itself: type, size, zip contents, schema version. */
    FILE,
    /** XML well-formedness and the FTA submission schema. */
    SCHEMA,
    /** GML geometry: coordinate system, topology, inside British Columbia. */
    GEOMETRY,
    /** FTASVC's application rules, checked before anything is written. */
    RULE,
    /** The database's rules (FTA_XML_VALIDATION) and load (FTA_XML_PROCESS). */
    DATABASE
  }

  /** Whether an issue stops the submission. */
  public enum Severity { ERROR, WARNING }

  public static SubmissionIssue fileError(String code, String message) {
    return new SubmissionIssue(Stage.FILE, Severity.ERROR, code, message, null, null, null, null);
  }
}
