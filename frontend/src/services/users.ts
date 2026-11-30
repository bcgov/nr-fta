import { apiPost } from './http';

/**
 * Display names for user ids as FTA's records hold them (`IDIR\JSMITH`), from
 * the backend's nr-user-lookup-api resolver. Keyed by each id exactly as sent;
 * ids it couldn't resolve are absent. Callers go through `lib/userNameStore`,
 * which batches every id on screen into one request.
 */
export const resolveUserNames = (userIds: string[]): Promise<Record<string, string>> =>
  apiPost<Record<string, string>>('/api/fta/users/resolve', { userIds });

/** One IDIR user found by a search: the bare, upper-cased id, the name and the e-mail. */
export interface UserSummary {
  userId: string;
  displayName: string;
  email: string | null;
}

/** A search's users (at most 50, sorted by name) and how many matched in all. */
export interface UserSearchResult {
  results: UserSummary[];
  total: number;
}

/** An IDIR search: user id, first name and last name, each a prefix; blank ones are ignored. */
export interface UserSearchParams {
  userId?: string;
  firstName?: string;
  lastName?: string;
}
