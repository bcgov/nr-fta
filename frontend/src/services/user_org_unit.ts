import { apiGet } from './http';

/** Mirrors the backend UserOrgUnitDefaultDto. Every field is null when the user has no default. */
export interface UserOrgUnitDefault {
  orgUnitNo: string | null;
  orgUnitCode: string | null;
  /** D district, R region, H headquarters. */
  orgLevelCode: string | null;
  /** ORG_UNIT_NO of the region the default rolls up to. */
  rollupRegionNo: string | null;
}

let defaultRequest: Promise<UserOrgUnitDefault> | null = null;

/**
 * GET /api/fta/org-unit-default — the district the search and admin screens start at: the first
 * district the user's FAM grants are scoped to, or none ("all districts") when any FTA role is
 * unscoped. Fetched once and shared; a failed request is dropped so the next caller retries.
 */
export function getUserOrgUnitDefault(): Promise<UserOrgUnitDefault> {
  if (!defaultRequest) {
    const request = apiGet<UserOrgUnitDefault>('/api/fta/org-unit-default');
    defaultRequest = request;
    request.catch(() => {
      if (defaultRequest === request) defaultRequest = null;
    });
  }
  return defaultRequest;
}
