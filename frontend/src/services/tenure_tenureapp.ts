import { apiFetch, readErrorMessage } from './apiFetch';
import { apiGet, apiPost, apiPostForm, toQuery } from './http';

import type { CodeOption } from './codeLists';

/**
 * The tenure "Tenure application" tab — legacy FTA950 (Tenure Application List):
 * the ESF smart-form CP requests, the rejected CP submissions and the spatial
 * submissions (tenure applications) for the file.
 */

/** Which spatial-submission columns legacy shows for the file type. */
export interface TenureAppColumns {
  status: boolean;
  applicationType: boolean;
  featureType: boolean;
  chart: boolean;
  cuttingPermit: boolean;
  timberMark: boolean;
  location: boolean;
  pointOfCommencement: boolean;
  length: boolean;
  area: boolean;
  /** The CP (and an A file's mark) open the cutting permit; else a mark opens its own file. */
  cpLinksToPermit: boolean;
}

export interface TenureAppRow {
  submissionId: number | null;
  submissionDate: string | null;
  orgUnitCode: string | null;
  orgUnitName: string | null;
  tenureAppId: number | null;
  statusCode: string | null;
  statusDesc: string | null;
  applicationTypeCode: string | null;
  applicationTypeDesc: string | null;
  purposeDesc: string | null;
  description: string | null;
  featureTypeDesc: string | null;
  cuttingPermitId: string | null;
  hvaSkey: number | null;
  timberMark: string | null;
  location: string | null;
  pointOfCommencement: string | null;
  chartAreaId: string | null;
  chartBlockId: string | null;
  chartVolume: number | null;
  objectLength: number | null;
  objectArea: number | null;
  mapFeatureId: number | null;
  exhibitAImage: boolean;
  regenInProgress: boolean;
  professionalDeclaration: boolean;
  statusNotificationClearance: boolean;
  /** The SNC status request; the SNC column links to it (lib/externalUrls sncUrl). */
  clearanceStatusRequestUri: string | null;
  decisionDate: string | null;
  issuanceDate: string | null;
  /** Who submitted the application (its entry user id), when recorded. */
  submittedBy: string | null;
  /** Who rejected (REJ) or issued (ISS) it, when the record can tell; else null. */
  decidedBy: string | null;
  issuePermitAllowed: boolean;
  issuePermitReason: string | null;
  /** The Exhibit A image's type: PDF (downloaded) or JPG (shown with FTA304's header). */
  exhibitAMimeType: string | null;
  /** Whether the Exhibit A can be opened (an image of a known type). */
  viewExhibitAAllowed: boolean;
  /** Whether the application allows Upload Exhibit A (not rejected, not regenerating). */
  uploadExhibitAAllowed: boolean;
  /** Download Final Permit: the application is issued. */
  finalPermitAllowed: boolean;
  /** The extent (BC Albers) Map view zooms to; all null when none (lib/externalUrls mapViewUrl). */
  minX: number | null;
  minY: number | null;
  maxX: number | null;
  maxY: number | null;
}

export interface TenureAppCpRequest {
  requestGuid: string | null;
  hvaSkey: number | null;
  cuttingPermitId: string | null;
  requestDate: string | null;
  requestCode: string | null;
  requestDesc: string | null;
  statusCode: string | null;
  statusDesc: string | null;
  acceptedUserId: string | null;
  acceptedDate: string | null;
  rationaleDetail: string | null;
  rationaleDocument: boolean;
}

export interface TenureAppCpRejection {
  cuttingPermitId: string | null;
  submissionId: number | null;
  submissionDate: string | null;
  rejectionDate: string | null;
  rejectionMessage: string | null;
}

export interface TenureAppTab {
  fileTypeCode: string | null;
  columns: TenureAppColumns;
  warning: string | null;
  cpRequests: TenureAppCpRequest[];
  cpRejections: TenureAppCpRejection[];
  applications: TenureAppRow[];
  /** Lists this database could not read (a table it lacks). */
  unavailable: string[];
}

export interface TenureAppProfDec {
  tenureAppId: number | null;
  forestFileId: string | null;
  submissionId: number | null;
  declarationTypeCode: string | null;
  declarationTypeDesc: string | null;
  declarationDate: string | null;
  clientNumber: string | null;
  clientLocationCode: string | null;
  clientName: string | null;
  declarantName: string | null;
  certificationReferenceId: string | null;
  professionalIdentifierCode: string | null;
  phoneNumber: string | null;
  emailAddress: string | null;
  webSiteAddress: string | null;
  declarantComments: string | null;
  cutBlockIds: string | null;
}

const base = (forestFileId: string) =>
  `/api/fta/tenures/${encodeURIComponent(forestFileId)}/tenure-applications`;

/** GET — the tab's three lists and the columns for the file type. */
export function getTenureAppTab(forestFileId: string): Promise<TenureAppTab> {
  return apiGet<TenureAppTab>(base(forestFileId));
}

/** GET — the professional declarations on one application (legacy's Prof Dec popup). */
export function getTenureAppProfDecs(
  forestFileId: string,
  tenureAppId: number,
  cuttingPermitId: string | null,
  hvaSkey: number | null,
): Promise<TenureAppProfDec[]> {
  return apiGet<TenureAppProfDec[]>(
    `${base(forestFileId)}/${tenureAppId}/professional-declarations${toQuery({
      cuttingPermitId,
      hvaSkey,
    })}`,
  );
}

/** What Issue Permit sends — legacy's Issue Permit popup. */
export interface IssuePermitInput {
  hvaSkey: number | null;
  documentName: string;
  recipients: string[];
  attachDocument: boolean;
  file: File;
}

export interface IssuePermitResult {
  tenureAppId: number;
  message: string;
  /** Set when the permit was issued but the e-mail could not be sent. */
  emailWarning: string | null;
}

/**
 * POST (multipart) — upload the permit PDF to document management, issue the
 * permit for an approved (or issued) application and e-mail the recipients.
 */
export function issueTenureAppPermit(
  forestFileId: string,
  tenureAppId: number,
  input: IssuePermitInput,
): Promise<IssuePermitResult> {
  const form = new FormData();
  if (input.hvaSkey !== null) form.append('hvaSkey', String(input.hvaSkey));
  form.append('documentName', input.documentName);
  input.recipients.forEach((r) => form.append('recipients', r));
  form.append('attachDocument', String(input.attachDocument));
  form.append('file', input.file, input.file.name);
  return apiPostForm(`${base(forestFileId)}/${tenureAppId}/issue-permit`, form);
}

/** Legacy FTA304's header for an application's Exhibit A. */
export interface TenureAppExhibitA {
  tenureAppId: number;
  forestFileId: string | null;
  fileType: string | null;
  description: string | null;
  clientName: string | null;
  submissionDate: string | null;
  submissionArea: string | null;
  submittedTo: string | null;
  imageScale: string | null;
  revisedBy: string | null;
  revisedDate: string | null;
  datum: string | null;
  utmZone: string | null;
  cascadeSplitCode: string | null;
  bcgsMapSheetReferences: string | null;
  mimeType: string | null;
  hasImage: boolean;
}

/**
 * Legacy FTA305's header for one map feature's image: FTA304's fields, plus the feature's
 * identification, which FTA305 showed by feature type.
 */
export interface MapFeatureImage {
  mapFeatureId: number;
  featureTypeCode: string | null;
  forestFileId: string | null;
  cuttingPermitId: string | null;
  cutBlockId: string | null;
  chartAreaId: string | null;
  mapBlockId: string | null;
  /** Legacy's p_hide_cp_ind: a cut block feature's CP is not shown. */
  hideCuttingPermit: boolean;
  fileType: string | null;
  description: string | null;
  clientName: string | null;
  submissionDate: string | null;
  /** The feature's own area, as the package formats it. */
  submissionArea: string | null;
  submittedTo: string | null;
  imageScale: string | null;
  revisedBy: string | null;
  revisedDate: string | null;
  datum: string | null;
  utmZone: string | null;
  cascadeSplitCode: string | null;
  bcgsMapSheetReferences: string | null;
  mimeType: string | null;
  hasImage: boolean;
}

/** A file the tab serves, with the name the server gave it. */
export interface TenureAppDocument {
  blob: Blob;
  fileName: string;
}

const appBase = (forestFileId: string, tenureAppId: number) =>
  `${base(forestFileId)}/${tenureAppId}`;

/** The `filename` of a Content-Disposition header (RFC 5987 form first). */
function filenameFrom(header: string | null): string | null {
  if (!header) return null;
  const encoded = /filename\*=UTF-8''([^;]+)/i.exec(header);
  if (encoded?.[1]) {
    try {
      return decodeURIComponent(encoded[1]);
    } catch {
      // Malformed encoding: fall through to the plain form.
    }
  }
  const plain = /filename="?([^";]+)"?/i.exec(header);
  return plain?.[1] ?? null;
}

async function getDocument(path: string, fallbackName: string): Promise<TenureAppDocument> {
  const res = await apiFetch(path, { method: 'GET' });
  if (!res.ok) {
    const msg = await readErrorMessage(res);
    throw new Error(msg || `Request failed (${res.status})`);
  }
  return {
    blob: await res.blob(),
    fileName: filenameFrom(res.headers.get('content-disposition')) ?? fallbackName,
  };
}

/** GET — legacy FTA304's header for the application's Exhibit A. */
export function getTenureAppExhibitA(
  forestFileId: string,
  tenureAppId: number,
): Promise<TenureAppExhibitA> {
  return apiGet<TenureAppExhibitA>(`${appBase(forestFileId, tenureAppId)}/exhibit-a`);
}

/** GET — the stored Exhibit A image (a PDF, or a JPG). */
export function getTenureAppExhibitAImage(
  forestFileId: string,
  tenureAppId: number,
): Promise<TenureAppDocument> {
  return getDocument(
    `${appBase(forestFileId, tenureAppId)}/exhibit-a/image`,
    `ta_${tenureAppId}_exhibitA.pdf`,
  );
}

/** POST (multipart) — legacy FTA307: replace (or add) the application's Exhibit A. */
export function uploadTenureAppExhibitA(
  forestFileId: string,
  tenureAppId: number,
  file: File,
): Promise<{ tenureAppId: number; message: string }> {
  const form = new FormData();
  form.append('file', file, file.name);
  return apiPostForm(`${appBase(forestFileId, tenureAppId)}/exhibit-a`, form);
}

/** Regenerate Exhibit A's popup (legacy FTA306): its three lists and legacy's defaults. */
export interface TenureAppExhibitARegenOptions {
  mapSizes: CodeOption[];
  orientations: CodeOption[];
  scales: CodeOption[];
  defaultMapSize: string;
  defaultOrientation: string;
  defaultScale: string;
}

/** The three choices, as codes. */
export interface TenureAppExhibitARegenRequest {
  mapSize: string;
  orientation: string;
  scale: string;
}

/** GET — Regenerate Exhibit A's Map Size, Orientation and Scale lists. */
export function getTenureAppExhibitARegenOptions(
  forestFileId: string,
  tenureAppId: number,
): Promise<TenureAppExhibitARegenOptions> {
  return apiGet<TenureAppExhibitARegenOptions>(
    `${appBase(forestFileId, tenureAppId)}/exhibit-a/regenerate`,
  );
}

/**
 * POST — legacy FTA306: queue the Exhibit A's regeneration. The answer comes at once; the
 * Exhibit A is redrawn in the background, with Upload and Regenerate disabled until it is done.
 */
export function regenerateTenureAppExhibitA(
  forestFileId: string,
  tenureAppId: number,
  request: TenureAppExhibitARegenRequest,
): Promise<{ tenureAppId: number; message: string }> {
  return apiPost(`${appBase(forestFileId, tenureAppId)}/exhibit-a/regenerate`, request);
}

/** GET — Download Final Permit: the issued permit's document. */
export function getTenureAppFinalPermit(
  forestFileId: string,
  tenureAppId: number,
): Promise<TenureAppDocument> {
  return getDocument(`${appBase(forestFileId, tenureAppId)}/final-permit`, 'permit.pdf');
}

/** GET — the application's adjudication report. */
export function getTenureAppAdjudicationReport(
  forestFileId: string,
  tenureAppId: number,
): Promise<TenureAppDocument> {
  return getDocument(
    `${appBase(forestFileId, tenureAppId)}/adjudication-report`,
    'adjudication-report.pdf',
  );
}

const featureBase = (forestFileId: string, mapFeatureId: number) =>
  `/api/fta/tenures/${encodeURIComponent(forestFileId)}/map-features/${mapFeatureId}/exhibit-a`;

/** GET — legacy FTA305's header for a map feature's image. */
export function getMapFeatureImage(
  forestFileId: string,
  mapFeatureId: number,
): Promise<MapFeatureImage> {
  return apiGet<MapFeatureImage>(featureBase(forestFileId, mapFeatureId));
}

/** GET — a map feature's stored image (a PDF, or a JPG). */
export function getMapFeatureImageFile(
  forestFileId: string,
  mapFeatureId: number,
): Promise<TenureAppDocument> {
  return getDocument(
    `${featureBase(forestFileId, mapFeatureId)}/image`,
    `tamf_${mapFeatureId}_mapFeature.pdf`,
  );
}
