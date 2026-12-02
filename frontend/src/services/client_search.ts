import { apiGet, toQuery } from './http';

import type { PageableResponse } from './paging';

// Mirrors the backend ClientSearchDto (ca.bc.gov.nrs.fta.shared.dto), which
// mirrors the legacy THE.FTA_SIL_21_CLIENT_SEARCH_V002 rec_client_search_results
// record.
export interface ClientSearchResult {
  clientNumber: string | null;
  clientAcronym: string | null;
  displayClientNumber: string | null;
  clientName: string | null;
  legalFirstName: string | null;
  legalMiddleName: string | null;
  clientLocnCode: string | null;
  clientLocnName: string | null;
  city: string | null;
  clientStatusCode: string | null;
}

export interface ClientSearchParams {
  /** Exact match, unlike the other criteria. */
  clientNumber?: string;
  clientAcronym?: string;
  /** The client's surname / registered name. Legacy labels this "Last Name". */
  clientName?: string;
  legalFirstName?: string;
  legalMiddleName?: string;
  /** 0-indexed, following the backend. Carbon's Pagination is 1-indexed. */
  /** A results-table column sort, `<column key>,asc|desc` (lib/columnSort). */
  sort?: string;
  page?: number;
  size?: number;
}

/** GET /api/fta/clients — client search (FTA_SIL_21_CLIENT_SEARCH_V002). */
export function searchClients(
  params: ClientSearchParams,
): Promise<PageableResponse<ClientSearchResult>> {
  return apiGet<PageableResponse<ClientSearchResult>>(`/api/fta/clients${toQuery({ ...params })}`);
}

/**
 * GET /api/fta/clients/export — every matching client as a CSV download.
 *
 * Paging is dropped: the export covers the whole result set, not a page of it.
 */
export function clientSearchExportPath(params: ClientSearchParams): string {
  return `/api/fta/clients/export${toQuery({ ...params, page: undefined, size: undefined })}`;
}

/**
 * GET /api/fta/clients/suggest — type-ahead for every forest client field.
 * Matches the typed text anywhere in a client number or name and returns a
 * short list; not cached, since it changes with every keystroke.
 */
export function suggestClients(query: string): Promise<ClientSearchResult[]> {
  return apiGet<ClientSearchResult[]>(`/api/fta/clients/suggest${toQuery({ q: query })}`);
}

/** Mirrors the backend ClientLocationDto: one CLIENT_LOCATION row. */
export interface ClientLocation {
  clientLocnCode: string;
  clientLocnName: string | null;
  city: string | null;
  /** LOCN_EXPIRED_IND = 'Y'. */
  expired: boolean;
}

/** GET /api/fta/clients/{clientNumber}/locations — the picked client's locations. */
export function getClientLocations(clientNumber: string): Promise<ClientLocation[]> {
  return apiGet<ClientLocation[]>(`/api/fta/clients/${encodeURIComponent(clientNumber)}/locations`);
}
