import { downloadBlob } from '@/lib/downloadBlob';

import { metricsFilename } from './applicationMetrics';
import { apiDelete, apiGet, apiGetForBlob, apiPost, apiPut, toQuery } from './http';

import type { CodeOption } from './codeLists';

/**
 * A tenure application's details and metrics — legacy FTA952 (Tenure Application
 * Detail, the Details/Metrics button on the Tenure application tab's rows) and its
 * FTA953 (Application Hold) popup: the e-mail received, acceptance, First Nations
 * consultation, decision and issued dates, the holds, the day counts, and the
 * application's map features.
 */

/** One hold (APPLICATION_HOLD_METRICS). */
export interface TenureAppHold {
  holdId: number;
  startDate: string | null;
  endDate: string | null;
  reasonCode: string | null;
  reasonDesc: string | null;
  notes: string | null;
  /** Sent back with a change, to detect another user's edit. */
  revisionCount: number | null;
}

/** Which of FTA952's buttons the record allows (the role is checked separately). */
export interface TenureAppMetricsActions {
  /** Metrics saved with an e-mail received date, and no hold running. */
  placeOnHold: boolean;
  /** There is a latest hold (Edit current hold, with Delete hold). */
  editHold: boolean;
  /** The latest hold is running. */
  endHold: boolean;
  /** A metrics record exists. */
  export: boolean;
  /** Legacy showed a blank decision / issued date read-only. */
  decisionDateEditable: boolean;
  issuanceDateEditable: boolean;
}

/** Which Submission details columns legacy shows for the file type. */
export interface TenureAppFeatureColumns {
  amendmentId: boolean;
  location: boolean;
  cuttingPermit: boolean;
  mark: boolean;
  cutBlock: boolean;
  chartArea: boolean;
  mapBlock: boolean;
  /** The block column's heading (Map Block, TL Block, Chart Block). */
  blockHeaderName: string | null;
  pointOfCommencement: boolean;
  chartVolume: boolean;
  /** F05 files' extra Length (km) column. */
  lengthKm: boolean;
  area: boolean;
  volume: boolean;
  length: boolean;
}

/** One map feature of the application. Numbers come formatted by the package. */
export interface TenureAppFeature {
  tenureAppId: number | null;
  description: string | null;
  purposeDesc: string | null;
  applicationTypeCode: string | null;
  cuttingPermitId: string | null;
  chartAreaId: string | null;
  referenceName: string | null;
  mark: string | null;
  cutBlockId: string | null;
  mapBlockId: string | null;
  featureDesc: string | null;
  featureCode: string | null;
  pointOfCommencement: string | null;
  objectArea: string | null;
  objectLength: string | null;
  volume: string | null;
  chartVolume: string | null;
  startStation: string | null;
  endStation: string | null;
  mapFeatureId: number | null;
  exhibitAImage: boolean;
  amendmentId: string | null;
  ownedByFile: string | null;
  ownedByCp: string | null;
  hvaSkey: number | null;
  /** The feature image's type: PDF (downloaded) or JPG (shown with FTA305's header). */
  exhibitAMimeType: string | null;
  /** The feature's extent (BC Albers), for its Map view (lib/externalUrls mapViewUrl). */
  minX: number | null;
  minY: number | null;
  maxX: number | null;
  maxY: number | null;
}

export interface TenureAppMetrics {
  tenureAppId: number;
  forestFileId: string;
  applicationTypeCode: string | null;
  stateCode: string | null;
  /** Null until the first Save. */
  harvAuthMetricsId: number | null;
  submissionDate: string | null;
  emailRecdDate: string | null;
  acceptanceDate: string | null;
  fnConsultStartDate: string | null;
  fnConsultEndDate: string | null;
  decisionDate: string | null;
  issuanceDate: string | null;
  wildfireSalvage: boolean;
  latestHold: TenureAppHold | null;
  onHold: boolean;
  daysOnLatestHold: number | null;
  numberOfHolds: number | null;
  totalDaysOnHold: number | null;
  daysInProcess: number | null;
  netDays: number | null;
  actions: TenureAppMetricsActions;
  columns: TenureAppFeatureColumns;
  features: TenureAppFeature[];
  holdReasons: CodeOption[];
  /** The package's note (FTC submissions), else null. */
  warning: string | null;
}

/** FTA952's Save: yyyy-mm-dd, or null for none. */
export interface TenureAppMetricsInput {
  emailRecdDate: string | null;
  acceptanceDate: string | null;
  fnConsultStartDate: string | null;
  fnConsultEndDate: string | null;
  /** Taken only when the application already has one. */
  decisionDate: string | null;
  issuanceDate: string | null;
}

/** FTA953's fields. */
export interface TenureAppHoldInput {
  startDate: string | null;
  endDate: string | null;
  reasonCode: string | null;
  notes: string | null;
  revisionCount: number | null;
}

const base = (forestFileId: string, tenureAppId: number) =>
  `/api/fta/tenures/${encodeURIComponent(forestFileId)}/tenure-applications/${tenureAppId}/metrics`;

/** GET — the application's details and metrics. */
export function getTenureAppMetrics(
  forestFileId: string,
  tenureAppId: number,
): Promise<TenureAppMetrics> {
  return apiGet<TenureAppMetrics>(base(forestFileId, tenureAppId));
}

/** PUT — Save; answers with the screen read again. */
export function saveTenureAppMetrics(
  forestFileId: string,
  tenureAppId: number,
  input: TenureAppMetricsInput,
): Promise<TenureAppMetrics> {
  return apiPut<TenureAppMetrics>(base(forestFileId, tenureAppId), input);
}

/** POST — Place on Hold. */
export function placeTenureAppOnHold(
  forestFileId: string,
  tenureAppId: number,
  input: TenureAppHoldInput,
): Promise<TenureAppMetrics> {
  return apiPost<TenureAppMetrics>(`${base(forestFileId, tenureAppId)}/holds`, input);
}

/** PUT — Edit current hold's Save. */
export function updateTenureAppHold(
  forestFileId: string,
  tenureAppId: number,
  holdId: number,
  input: TenureAppHoldInput,
): Promise<TenureAppMetrics> {
  return apiPut<TenureAppMetrics>(`${base(forestFileId, tenureAppId)}/holds/${holdId}`, input);
}

/** POST — End Hold. */
export function endTenureAppHold(
  forestFileId: string,
  tenureAppId: number,
  holdId: number,
  input: TenureAppHoldInput,
): Promise<TenureAppMetrics> {
  return apiPost<TenureAppMetrics>(`${base(forestFileId, tenureAppId)}/holds/${holdId}/end`, input);
}

/** DELETE — Delete Hold (from Edit current hold). */
export function deleteTenureAppHold(
  forestFileId: string,
  tenureAppId: number,
  holdId: number,
  revisionCount: number | null,
): Promise<TenureAppMetrics> {
  return apiDelete<TenureAppMetrics>(
    `${base(forestFileId, tenureAppId)}/holds/${holdId}${toQuery({ revisionCount })}`,
  );
}

/** GET — Export: this application's metrics workbook, under legacy's file name. */
export async function exportTenureAppMetrics(
  forestFileId: string,
  tenureAppId: number,
): Promise<void> {
  const blob = await apiGetForBlob(`${base(forestFileId, tenureAppId)}/export`);
  downloadBlob(blob, metricsFilename());
}
