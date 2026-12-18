package ca.bc.gov.nrs.fta.tenure.tab.tenureapp;

import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.TenureAppMetricsDtos.TenureAppHoldDto;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.TenureAppMetricsDtos.TenureAppHoldRequest;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.TenureAppMetricsDtos.TenureAppMetricsActions;
import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.TenureAppMetricsDtos.TenureAppMetricsSaveRequest;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.List;

/**
 * Legacy FTA952's and FTA953's checks and button gates, shared by the read (to enable the
 * buttons) and the writes (to enforce them).
 *
 * <ul>
 *   <li>The field checks are the forms' validators ({@code Fta952xTamfDetForm} on Save,
 *       {@code Fta953ApplicationHoldForm} on Place on Hold, Save and End Hold), in the order the
 *       forms add them, with ApplicationResources' texts where it has them.
 *   <li>The gates are {@code fta952xTamfDet.jsp}'s conditions for each button.
 *   <li>What the packages check themselves (overlapping holds, clearing a decision or issued
 *       date, another user's change) stays in the packages.
 * </ul>
 */
public final class TenureAppMetricsRules {

  /** The hold reason whose notes Fta953ApplicationHoldForm's reasonValidator requires. */
  static final String OTHER = "OTHER";

  /** Fta953ApplicationHoldForm.holdNotesLength (APPLICATION_HOLD_NOTES VARCHAR2(200)). */
  static final int MAX_NOTES = 200;

  /** A message the packages flag as a warning ({@code ~W}), not an error. */
  private static final String WARNING = "fta.web.error.user.custom.msg:~W,";

  private static final DateTimeFormatter ISO =
      DateTimeFormatter.ofPattern("uuuu-MM-dd").withResolverStyle(ResolverStyle.STRICT);

  // Fta952xTamfDetForm's labels: the format checks', then the "today" checks'.
  static final String EMAIL = "Email Received Date";
  static final String ACCEPTANCE = "Acceptance Date";
  static final String FN_START = "FN Consult Start Date";
  static final String FN_END = "FN Consult Complete Date";
  static final String DECISION = "Decision Date";
  static final String ISSUED = "Issued Date";

  static final String HOLD_START = "Hold Start Date";
  static final String HOLD_END = "Hold End Date";
  static final String HOLD_REASON = "Hold Reason";
  static final String HOLD_NOTES = "Hold Notes";

  static final String OTHER_NEEDS_NOTES =
      "Hold Notes are required when the Hold Reason is Other.";

  private TenureAppMetricsRules() {}

  // ---------------------------------------------------------------- gates

  /**
   * The buttons fta952xTamfDet.jsp shows for this record.
   *
   * <ul>
   *   <li>Place on Hold: a metrics record with an e-mail received date, and either no hold or a
   *       latest hold that has ended;
   *   <li>Edit Current Hold (with Delete Hold): a latest hold;
   *   <li>End Hold: a latest hold with no end date;
   *   <li>Export: a metrics record;
   *   <li>Decision Date and Issued Date are editable only once set (a blank one was text).
   * </ul>
   */
  static TenureAppMetricsActions actions(
      Long harvAuthMetricsId,
      LocalDate emailRecdDate,
      TenureAppHoldDto latestHold,
      LocalDate decisionDate,
      LocalDate issuanceDate) {
    boolean metrics = harvAuthMetricsId != null;
    boolean running = latestHold != null && latestHold.endDate() == null;
    return new TenureAppMetricsActions(
        metrics && emailRecdDate != null && !running,
        latestHold != null,
        running,
        metrics,
        decisionDate != null,
        issuanceDate != null);
  }

  static final String PLACE_ON_HOLD_BLOCKED = "The application can be placed on hold once its"
      + " metrics are saved with an e-mail received date, and while no hold is in progress.";
  static final String NOT_LATEST_HOLD = "Only the application's latest hold can be changed.";
  static final String HOLD_ENDED = "The hold has already ended.";

  // ---------------------------------------------------------------- FTA952 Save

  /** Fta952xTamfDetForm's Save validators, in order: the first message of each failing one. */
  static List<String> validateMetrics(TenureAppMetricsSaveRequest q, LocalDate today) {
    List<String> errors = new ArrayList<>();
    String[] values = {
        q.emailRecdDate(), q.acceptanceDate(), q.fnConsultStartDate(), q.fnConsultEndDate(),
        q.decisionDate(), q.issuanceDate()};
    String[] formatLabels = {EMAIL, ACCEPTANCE, FN_START, FN_END, DECISION, ISSUED};
    // The "less than or equal to today" checks name the fields differently.
    String[] todayLabels = {
        "Email Recd Date", "Acceptance Date", "FN Consult Start Date", "FN Consult End Date",
        "Decision Date", "Issuance Date"};
    LocalDate[] dates = new LocalDate[values.length];
    for (int i = 0; i < values.length; i++) {
      dates[i] = parse(values[i], formatLabels[i], errors);
    }
    for (int i = 0; i < values.length; i++) {
      notAfterToday(dates[i], todayLabels[i], today, errors);
    }
    notAfter(dates[0], dates[1], "Email Rec'd Date", "Email Acceptance Date", errors);
    notAfter(dates[2], dates[3], "FN Consult Start Date", "FN Consult End Date", errors);
    return errors;
  }

  // ---------------------------------------------------------------- FTA953

  /** Fta953ApplicationHoldForm's Place on Hold validators. */
  static List<String> validatePlaceOnHold(TenureAppHoldRequest q, LocalDate today) {
    List<String> errors = new ArrayList<>();
    LocalDate start = parse(q.startDate(), HOLD_START, errors);
    otherNeedsNotes(q, errors);
    notAfterToday(start, HOLD_START, today, errors);
    required(q.startDate(), HOLD_START, errors);
    notesLength(q, errors);
    required(q.reasonCode(), HOLD_REASON, errors);
    return errors;
  }

  /** Fta953ApplicationHoldForm's Save (Edit Current Hold) validators. */
  static List<String> validateUpdateHold(TenureAppHoldRequest q, LocalDate today) {
    List<String> errors = new ArrayList<>();
    otherNeedsNotes(q, errors);
    required(q.startDate(), HOLD_START, errors);
    LocalDate end = parse(q.endDate(), HOLD_END, errors);
    LocalDate start = parseQuietly(q.startDate());
    endAfterStart(start, end, errors);
    parse(q.startDate(), HOLD_START, errors);
    notesLength(q, errors);
    notAfterToday(start, HOLD_START, today, errors);
    notAfterToday(end, HOLD_END, today, errors);
    required(q.reasonCode(), HOLD_REASON, errors);
    return errors;
  }

  /** Fta953ApplicationHoldForm's End Hold validators. */
  static List<String> validateEndHold(TenureAppHoldRequest q, LocalDate today) {
    List<String> errors = new ArrayList<>();
    required(q.endDate(), HOLD_END, errors);
    required(q.startDate(), HOLD_START, errors);
    LocalDate start = parse(q.startDate(), HOLD_START, errors);
    LocalDate end = parse(q.endDate(), HOLD_END, errors);
    endAfterStart(start, end, errors);
    notAfterToday(start, HOLD_START, today, errors);
    notAfterToday(end, HOLD_END, today, errors);
    otherNeedsNotes(q, errors);
    notesLength(q, errors);
    required(q.reasonCode(), HOLD_REASON, errors);
    return errors;
  }

  // ---------------------------------------------------------------- package messages

  /** Whether the package's message holds only warnings ({@code ~W}), or nothing. */
  static boolean warningsOnly(String error) {
    return errorPart(error) == null;
  }

  /** The error entries of a package message, warnings dropped; null when there are none. */
  static String errorPart(String error) {
    return part(error, false);
  }

  /** The warning entries' text ({@code ~W} stripped); null when there are none. */
  static String warningText(String error) {
    String w = part(error, true);
    return w == null ? null : TenureAppLegacyMessages.readable(w);
  }

  private static String part(String error, boolean warnings) {
    if (error == null || error.isBlank()) {
      return null;
    }
    StringBuilder sb = new StringBuilder();
    for (String entry : error.split(";")) {
      String e = entry.trim();
      if (e.isEmpty() || e.startsWith(WARNING) != warnings) {
        continue;
      }
      sb.append(e).append(';');
    }
    return sb.isEmpty() ? null : sb.toString();
  }

  // ---------------------------------------------------------------- helpers

  static boolean blank(String s) {
    return s == null || s.isBlank();
  }

  /** The date, or null when blank or invalid (adding DateValidator's message when invalid). */
  private static LocalDate parse(String value, String label, List<String> errors) {
    if (blank(value)) {
      return null;
    }
    try {
      return LocalDate.parse(value.trim(), ISO);
    } catch (DateTimeParseException e) {
      errors.add(label + " must be a valid date in the format YYYY-MM-DD.");
      return null;
    }
  }

  static LocalDate parseQuietly(String value) {
    if (blank(value)) {
      return null;
    }
    try {
      return LocalDate.parse(value.trim(), ISO);
    } catch (DateTimeParseException e) {
      return null;
    }
  }

  private static void required(String value, String label, List<String> errors) {
    if (blank(value)) {
      errors.add(label + " is required.");
    }
  }

  private static void notAfterToday(
      LocalDate date, String label, LocalDate today, List<String> errors) {
    if (date != null && date.isAfter(today)) {
      errors.add(label + " must be less than or equal to today's date.");
    }
  }

  /** DateRangeCompareValidator "&lt;=", not required: only when both are given. */
  private static void notAfter(
      LocalDate first, LocalDate second, String firstLabel, String secondLabel,
      List<String> errors) {
    if (first != null && second != null && first.isAfter(second)) {
      errors.add(firstLabel + " must be less than or equal to " + secondLabel + ".");
    }
  }

  /** holStartLessThanEnd: DateRangeCompareValidator "&gt;", only when both are given. */
  private static void endAfterStart(LocalDate start, LocalDate end, List<String> errors) {
    if (start != null && end != null && !end.isAfter(start)) {
      errors.add(HOLD_END + " must be greater than " + HOLD_START + ".");
    }
  }

  private static void otherNeedsNotes(TenureAppHoldRequest q, List<String> errors) {
    if (q.reasonCode() != null && OTHER.equals(q.reasonCode().trim()) && blank(q.notes())) {
      errors.add(OTHER_NEEDS_NOTES);
    }
  }

  private static void notesLength(TenureAppHoldRequest q, List<String> errors) {
    if (q.notes() != null && q.notes().length() > MAX_NOTES) {
      errors.add(HOLD_NOTES + " must not exceed " + MAX_NOTES + " characters.");
    }
  }
}
