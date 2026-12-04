package ca.bc.gov.nrs.fta.range.history;

import ca.bc.gov.nrs.fta.range.history.RangeHistoryDtos.FieldChange;
import ca.bc.gov.nrs.fta.range.history.RangeHistoryDtos.HistoryEvent;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Turns the file's audit rows into History events.
 *
 * <ul>
 *   <li>{@code PROV_FOREST_USE_AUDIT} holds a full copy of the file record after every insert
 *       and update (and before a delete), written by trigger {@code PFU_B_I_U_D}. Comparing each
 *       copy with the one before gives what changed. A save that changed none of the fields
 *       shown is left out.</li>
 *   <li>{@code FDC_AUDIT_LOG} holds a status or date change with its mandatory comment. When it
 *       records the same status change as the file record, by the same user within
 *       {@link #MERGE_WINDOW}, the two are shown as one event.</li>
 * </ul>
 */
public final class RangeHistoryRules {

  static final String FILE = "File";
  static final Duration MERGE_WINDOW = Duration.ofMinutes(5);
  static final String STATUS = "Status";

  private RangeHistoryRules() {}

  /** One copy of the file record, as the audit table holds it. Values are display-ready. */
  public record FileSnapshot(
      String action, LocalDateTime when, String userId, Map<String, String> values) {}

  /**
   * The file record's events, oldest first. The first copy is a baseline: an INSERT shows the
   * values the file was created with; an UPDATE (the trail starts after creation) shows the
   * values as first recorded.
   */
  public static List<HistoryEvent> fileEvents(List<FileSnapshot> snapshots) {
    List<HistoryEvent> events = new ArrayList<>();
    Map<String, String> previous = null;
    for (FileSnapshot s : snapshots) {
      if ("DELETE".equals(s.action())) {
        events.add(new HistoryEvent(s.when(), s.userId(), FILE, "Deleted", List.of(), null, null));
        previous = null;
        continue;
      }
      if (previous == null) {
        List<FieldChange> initial = new ArrayList<>();
        s.values().forEach((field, value) -> {
          if (value != null) {
            initial.add(new FieldChange(field, null, value));
          }
        });
        String action = "INSERT".equals(s.action()) ? "Created" : "First recorded";
        events.add(new HistoryEvent(s.when(), s.userId(), FILE, action, initial, null, null));
      } else {
        List<FieldChange> changes = diff(previous, s.values());
        if (!changes.isEmpty()) {
          events.add(new HistoryEvent(s.when(), s.userId(), FILE, "Changed", changes, null, null));
        }
      }
      previous = s.values();
    }
    return events;
  }

  /** The fields whose value differs, in {@code after}'s order. */
  static List<FieldChange> diff(Map<String, String> before, Map<String, String> after) {
    List<FieldChange> changes = new ArrayList<>();
    Map<String, String> fields = new LinkedHashMap<>(after);
    before.keySet().forEach(k -> fields.putIfAbsent(k, null));
    fields.forEach((field, value) -> {
      String old = before.get(field);
      if (!Objects.equals(old, value)) {
        changes.add(new FieldChange(field, old, value));
      }
    });
    return changes;
  }

  /**
   * Folds each status-and-dates event into the file event recording the same status change,
   * when there is one: its other changes and its comment join that event. The rest stay as
   * they are.
   */
  public static List<HistoryEvent> mergeStatusChanges(
      List<HistoryEvent> fileEvents, List<HistoryEvent> statusEvents) {
    List<HistoryEvent> merged = new ArrayList<>(fileEvents);
    List<HistoryEvent> unmatched = new ArrayList<>();
    for (HistoryEvent s : statusEvents) {
      int match = findMatch(merged, s);
      if (match < 0) {
        unmatched.add(s);
        continue;
      }
      HistoryEvent f = merged.get(match);
      List<FieldChange> changes = new ArrayList<>(f.changes());
      for (FieldChange c : s.changes()) {
        if (changes.stream().noneMatch(x -> x.field().equals(c.field()))) {
          changes.add(c);
        }
      }
      merged.set(match, new HistoryEvent(
          f.when(), f.userId(), f.area(), f.action(), changes, f.detail(), s.comment()));
    }
    merged.addAll(unmatched);
    return merged;
  }

  private static int findMatch(List<HistoryEvent> fileEvents, HistoryEvent s) {
    FieldChange status = statusChange(s);
    if (status == null || s.when() == null) {
      return -1;
    }
    for (int i = 0; i < fileEvents.size(); i++) {
      HistoryEvent f = fileEvents.get(i);
      FieldChange fs = statusChange(f);
      if (fs != null && f.when() != null
          && f.comment() == null
          && Objects.equals(fs.after(), status.after())
          && sameUser(f.userId(), s.userId())
          && Duration.between(f.when(), s.when()).abs().compareTo(MERGE_WINDOW) <= 0) {
        return i;
      }
    }
    return -1;
  }

  private static FieldChange statusChange(HistoryEvent e) {
    return e.changes().stream().filter(c -> STATUS.equals(c.field())).findFirst().orElse(null);
  }

  static boolean sameUser(String a, String b) {
    return a != null && b != null && a.trim().equalsIgnoreCase(b.trim());
  }

  /** Newest first; events at the same moment keep their order. */
  public static List<HistoryEvent> newestFirst(List<HistoryEvent> events) {
    List<HistoryEvent> sorted = new ArrayList<>(events);
    sorted.sort(Comparator.comparing(HistoryEvent::when,
        Comparator.nullsLast(Comparator.reverseOrder())));
    return sorted;
  }

  /**
   * Whether a record's last update is a change of its own rather than its creation: legacy and
   * this app write both timestamps on insert, a second or so apart at most.
   */
  public static boolean changedAfterCreation(LocalDateTime entry, LocalDateTime update) {
    return entry != null && update != null
        && Duration.between(entry, update).compareTo(Duration.ofMinutes(1)) > 0;
  }

  /** A code and its description, "AC - Active"; whichever is present when one is missing. */
  public static String codeDesc(String code, String description) {
    if (code == null || code.isBlank()) {
      return null;
    }
    return description == null || description.isBlank() ? code : code + " - " + description;
  }

  /** The note's first line, cut to {@code max} characters. */
  public static String excerpt(String text, int max) {
    if (text == null) {
      return null;
    }
    String line = text.strip().lines().findFirst().orElse("");
    return line.length() <= max ? line : line.substring(0, max - 1) + "…";
  }
}
