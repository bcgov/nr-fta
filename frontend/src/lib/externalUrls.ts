import { env } from '@/env';

/** A configured URL, or null when the setting is blank. */
const configured = (value: string | undefined): string | null => value?.trim() || null;

/**
 * The GBS (government billing system) page FTA680's G.B.S. button opens: `VITE_GBS_URL`, set per
 * environment (legacy's `gbs-invoice-url`). Legacy redirected there without the invoice number
 * (GBS could not open one invoice), so every row's button opens GBS's main page. Null when the
 * environment has no GBS URL; the button is then disabled.
 */
export function gbsUrl(): string | null {
  return configured(env.VITE_GBS_URL);
}

/**
 * The SNC (Status and Clearance) page for an application's status request, as legacy
 * UrlUtils.generateSncUrl: `VITE_SNC_URL` (legacy's `sncsc-web.url`, set per environment)
 * followed by the request's URI. Null when the environment has no SNC URL.
 */
export function sncUrl(clearanceStatusRequestUri: string): string | null {
  const base = configured(env.VITE_SNC_URL);
  return base ? base + clearanceStatusRequestUri : null;
}

/**
 * The Client system's page for one client, so its details can be checked or corrected there:
 * `VITE_CLIENT_URL`, set per environment, with `{clientNumber}` replaced by the client number
 * (e.g. `<Client system base>/…/{clientNumber}`). A template without the placeholder
 * gets the number appended. Null when the environment has no Client URL or there is no number;
 * the link is then not shown.
 */
export function clientUrl(clientNumber: string | null | undefined): string | null {
  const template = configured(env.VITE_CLIENT_URL);
  const number = clientNumber?.trim();
  if (!template || !number) return null;
  const encoded = encodeURIComponent(number);
  return template.includes('{clientNumber}')
    ? template.replaceAll('{clientNumber}', encoded)
    : template + encoded;
}

/** A map extent (BC Albers): legacy's MIN_X, MIN_Y, MAX_X, MAX_Y of an application or feature. */
export interface MapExtent {
  minX: number | null;
  minY: number | null;
  maxX: number | null;
  maxY: number | null;
}

/**
 * The MapView page legacy's Map View buttons (FTA950's rows, FTA952's features) opened:
 * `VITE_MAPVIEW_URL` (legacy's `mapview-url` context parameter), set per environment, followed by
 * `extent=minX,minY,maxX,maxY` when the extent is known — joined with `&` as legacy did when the
 * URL already has a query, else with `?`. Without an extent, the URL alone, as legacy. Null when
 * the environment has no MapView URL; the action is then disabled.
 */
export function mapViewUrl(extent: MapExtent): string | null {
  const base = configured(env.VITE_MAPVIEW_URL);
  if (!base) return null;
  const { minX, minY, maxX, maxY } = extent;
  if (minX === null || minY === null || maxX === null || maxY === null) return base;
  return `${base}${base.includes('?') ? '&' : '?'}extent=${minX},${minY},${maxX},${maxY}`;
}

/** Opens a MapView URL in a new tab (legacy opened a separate browser window). */
export function openMapView(url: string): void {
  window.open(url, '_blank', 'noopener,noreferrer');
}
