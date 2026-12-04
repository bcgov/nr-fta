package ca.bc.gov.nrs.fta.range.history;

import java.time.LocalDateTime;
import java.util.List;

/** The range tenure History tab's response. */
public final class RangeHistoryDtos {

  private RangeHistoryDtos() {}

  /** One field's value before and after a change; {@code before} is null for a first value. */
  public record FieldChange(String field, String before, String after) {}

  /**
   * One thing that happened to the file.
   *
   * @param when when it was recorded
   * @param userId who did it (an audit user id), or null when not recorded
   * @param area what part of the file: File, Range tenure, Client, Land base, Note
   * @param action what happened, e.g. "Changed", "Added", "Last changed"
   * @param changes the fields it changed, when known
   * @param detail a one-line description of the record, when there is one
   * @param comment the comment entered with the change, when there was one
   */
  public record HistoryEvent(
      LocalDateTime when,
      String userId,
      String area,
      String action,
      List<FieldChange> changes,
      String detail,
      String comment) {}

  /**
   * @param events newest first
   * @param recordedSince the earliest change the file record's audit trail holds, or null
   */
  public record HistoryDto(List<HistoryEvent> events, LocalDateTime recordedSince) {}
}
