import { apiGet, apiPost, apiPut } from './http';

// Mirrors the backend NotesDtos (ca.bc.gov.nrs.fta.tenure.tab.notes) — the
// tenure's forest notes, legacy FTA970 (FTA_970_FOREST_NOTE).

/** Legacy Fta970ForestNotesForm's limit; the backend enforces it too. */
export const TENURE_NOTE_MAX_LENGTH = 4000;

export interface TenureNote {
  noteId: number;
  entryUserid: string | null;
  /** ISO date-time. */
  entryTimestamp: string | null;
  note: string | null;
  updateUserid: string | null;
  /** ISO date-time. */
  updateTimestamp: string | null;
  revisionCount: number;
  /** Whether the caller may change it: its author or an Administrator. */
  canEdit: boolean;
}

export interface TenureNotes {
  /** Newest first. */
  notes: TenureNote[];
}

const path = (forestFileId: string) => `/api/fta/tenures/${encodeURIComponent(forestFileId)}/notes`;

/** GET /api/fta/tenures/{forestFileId}/notes. */
export function getTenureNotes(forestFileId: string): Promise<TenureNotes> {
  return apiGet<TenureNotes>(path(forestFileId));
}

/** POST /api/fta/tenures/{forestFileId}/notes — returns the refreshed list. */
export function addTenureNote(forestFileId: string, note: string): Promise<TenureNotes> {
  return apiPost<TenureNotes>(path(forestFileId), { note });
}

/** PUT /api/fta/tenures/{forestFileId}/notes/{noteId} — returns the refreshed list. */
export function updateTenureNote(
  forestFileId: string,
  noteId: number,
  note: string,
  revisionCount: number,
): Promise<TenureNotes> {
  return apiPut<TenureNotes>(`${path(forestFileId)}/${noteId}`, { note, revisionCount });
}
