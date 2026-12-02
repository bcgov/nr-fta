import { apiGet, toQuery } from './http';

import type { CodeOption } from './codeLists';
import type { PageableResponse } from './paging';

/** A management unit, as the backend MgmtUnitSearchDto (legacy SIL004's result row). */
export interface MgmtUnitSearch {
  mgmtUnitTypeCode: string;
  /** "code - description", as legacy shows the type. */
  mgmtUnitTypeDesc: string | null;
  mgmtUnitId: string;
  /** The unit's name. */
  description: string | null;
  /** ISO date; legacy showed none, so this tells an expired unit from a current one. */
  expiryDate: string | null;
}

export interface MgmtUnitSearchParams {
  /** Legacy's one criterion; blank searches every type. */
  mgmtUnitTypeCode?: string;
  /** A results-table column sort, `<column key>,asc|desc` (lib/columnSort). */
  sort?: string;
  /** 0-indexed, following the backend. Carbon's Pagination is 1-indexed. */
  page?: number;
  size?: number;
}

/** GET /api/fta/management-units — the management units of a type, or of every type. */
export function searchManagementUnits(
  params: MgmtUnitSearchParams,
): Promise<PageableResponse<MgmtUnitSearch>> {
  return apiGet<PageableResponse<MgmtUnitSearch>>(
    `/api/fta/management-units${toQuery({ ...params })}`,
  );
}

/** GET /api/fta/management-units/types — the Management Unit Type list. */
export const getMgmtUnitTypes = () => apiGet<CodeOption[]>('/api/fta/management-units/types');

/**
 * GET /api/fta/management-units/export — every matching unit as a CSV download.
 *
 * Paging is dropped: the export covers the whole result set, not a page of it.
 */
export function mgmtUnitSearchExportPath(params: MgmtUnitSearchParams): string {
  return `/api/fta/management-units/export${toQuery({ ...params, page: undefined, size: undefined })}`;
}
