import { apiFetch, readErrorMessage } from './apiFetch';

/**
 * Typed JSON helpers over {@link apiFetch}. Every FTA service module calls
 * these rather than fetch() directly — they attach the bearer token + refresh
 * (via apiFetch), the CSRF header on writes, parse JSON, and turn non-2xx
 * responses into thrown Errors carrying the backend's message.
 */

function readXsrfToken(): string {
  const match = document.cookie.split(';').find((c) => c.trim().startsWith('XSRF-TOKEN='));
  return match ? decodeURIComponent(match.split('=')[1] ?? '') : '';
}

async function parse<T>(res: Response): Promise<T> {
  if (!res.ok) {
    const msg = await readErrorMessage(res);
    throw new Error(msg || `Request failed (${res.status})`);
  }
  if (res.status === 204) return undefined as T;
  // A success with no body (e.g. 201 Created from a ResponseEntity.build()) has nothing to parse.
  const text = await res.text();
  return (text ? JSON.parse(text) : undefined) as T;
}

/** Build a querystring from a params object, dropping empty/undefined values. */
export function toQuery(
  params: Record<string, string | number | boolean | undefined | null>,
): string {
  const entries = Object.entries(params).filter(
    ([, v]) => v !== undefined && v !== null && v !== '',
  );
  if (entries.length === 0) return '';
  const qs = new URLSearchParams(entries.map(([k, v]) => [k, String(v)]));
  return `?${qs.toString()}`;
}

export async function apiGet<T>(path: string): Promise<T> {
  return parse<T>(await apiFetch(path, { method: 'GET' }));
}

async function writeJson<T>(
  method: 'POST' | 'PUT' | 'DELETE',
  path: string,
  body?: unknown,
): Promise<T> {
  const headers: Record<string, string> = { 'X-XSRF-TOKEN': readXsrfToken() };
  if (body !== undefined) headers['Content-Type'] = 'application/json';
  return parse<T>(
    await apiFetch(path, {
      method,
      headers,
      body: body !== undefined ? JSON.stringify(body) : undefined,
    }),
  );
}

export const apiPost = <T>(path: string, body?: unknown) => writeJson<T>('POST', path, body);
export const apiPut = <T>(path: string, body?: unknown) => writeJson<T>('PUT', path, body);
export const apiDelete = <T>(path: string, body?: unknown) => writeJson<T>('DELETE', path, body);

/**
 * A multipart POST (a file upload with its form fields), with the CSRF header. The browser
 * sets the multipart Content-Type and boundary itself.
 */
export async function apiPostForm<T>(path: string, form: FormData): Promise<T> {
  return parse<T>(
    await apiFetch(path, {
      method: 'POST',
      headers: { 'X-XSRF-TOKEN': readXsrfToken() },
      body: form,
    }),
  );
}

/** A GET whose response is a file (a generated PDF, say) rather than JSON. */
export async function apiGetForBlob(path: string): Promise<Blob> {
  const res = await apiFetch(path, { method: 'GET' });
  if (!res.ok) {
    const msg = await readErrorMessage(res);
    throw new Error(msg || `Request failed (${res.status})`);
  }
  return res.blob();
}

/**
 * A POST whose response is a file (a generated PDF, say) rather than JSON — sent
 * with the CSRF header every write needs. Errors are read like any other call's.
 */
export async function apiPostForBlob(path: string): Promise<Blob> {
  const res = await apiFetch(path, {
    method: 'POST',
    headers: { 'X-XSRF-TOKEN': readXsrfToken() },
  });
  if (!res.ok) {
    const msg = await readErrorMessage(res);
    throw new Error(msg || `Request failed (${res.status})`);
  }
  return res.blob();
}
