import { apiGet } from './http';

// Mirrors the backend RangeHistoryDtos (ca.bc.gov.nrs.fta.range.history).

/** One field's value before and after a change; `before` is null for a first value. */
export interface RangeHistoryChange {
  field: string;
  before: string | null;
  after: string | null;
}

export interface RangeHistoryEvent {
  when: string | null; // ISO timestamp
  userId: string | null;
  /** File, Range tenure, Client, Land base or Note. */
  area: string;
  /** Created, First recorded, Changed, Deleted, Added, Last changed, Edited or Removed. */
  action: string;
  changes: RangeHistoryChange[];
  detail: string | null;
  comment: string | null;
}

export interface RangeHistory {
  /** Newest first. */
  events: RangeHistoryEvent[];
  /** The earliest change the file record's audit trail holds. */
  recordedSince: string | null;
}

/** GET /api/fta/range-tenures/{forestFileId}/history — the range tenure's History tab. */
export function getRangeHistory(forestFileId: string): Promise<RangeHistory> {
  return apiGet<RangeHistory>(`/api/fta/range-tenures/${encodeURIComponent(forestFileId)}/history`);
}
