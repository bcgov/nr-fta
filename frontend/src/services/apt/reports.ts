import { downloadCsv } from '../csvExport';
import { apiGetForBlob, toQuery } from '../http';

/**
 * APT reports (APT2's APTM8000) — GET /api/fta/apt/reports/...: nine PDF reports rendered in
 * the backend from JRXML templates, and two CSV data extracts. APT2 dropped APTR018, APTR055, APTR060,
 * APTR065 and the TSA exception extract.
 */

/** An input a PDF report's form asks for. */
export type AptReportInput = 'date' | 'managementUnit' | 'orgUnit';

export interface AptPdfReport {
  code: string;
  name: string;
  /** The name a download takes when no unit or region names it, as legacy named it. */
  fileName: string;
  /** What the form asks for; a report with none runs straight away. */
  inputs: AptReportInput[];
  /** Offer only the TSAs (units whose name includes "TSA") as its management unit. */
  tsaUnitsOnly?: boolean;
  /**
   * The label of its batch button, for a report run per management unit or region: one PDF
   * for each of them, zipped (see {@link getAptReportZip}).
   */
  batchLabel?: string;
}

/** APT2's report list, names and inputs as it has them. */
export const APT_PDF_REPORTS: AptPdfReport[] = [
  {
    code: 'APTR011',
    fileName: 'APTR011_TSAAAC',
    name: 'TSA AAC, Apportionment and Commitments',
    inputs: ['managementUnit', 'date'],
    tsaUnitsOnly: true,
    batchLabel: 'Generate PDFs for all MUs',
  },
  {
    code: 'APTR012',
    fileName: 'APTR012_RegionAACbyPartition',
    name: 'Region AAC, Apport and Commit - by Partition',
    inputs: ['orgUnit', 'date'],
    batchLabel: 'Generate PDFs for all regions',
  },
  {
    code: 'APTR013',
    fileName: 'APTR013_RegionAACbyTSA',
    name: 'Region AAC, Apportionment and Commitments - by TSA',
    inputs: ['orgUnit', 'date'],
    batchLabel: 'Generate PDFs for all regions',
  },
  {
    code: 'APTR017',
    fileName: 'APTR017_AACbyTSA',
    name: 'AAC Summary By TSA',
    inputs: [],
  },
  {
    code: 'APTR021',
    fileName: 'APTR021_TFLsummary',
    name: 'Tree Farm Licence Summary Report',
    inputs: ['date'],
  },
  {
    code: 'APTR032',
    fileName: 'APTR032_ProvSummary',
    name: 'Provincial Summary Report',
    inputs: ['date'],
  },
  {
    code: 'APTR033',
    fileName: 'APTR033_ProvSummaryRegion',
    name: 'Provincial Summary Report by Region',
    inputs: ['date'],
  },
  {
    code: 'APTR041',
    fileName: 'APTR041_LinkagesLicences',
    name: 'Linkages and Licences',
    inputs: [],
  },
  {
    code: 'APTR043',
    fileName: 'APTR043_ProvLinkageAAC',
    name: 'Licencees Annual Commitment',
    inputs: [],
  },
];

export interface AptDataExtract {
  code: string;
  label: string;
}

/** The CSV data extracts, as APT2 labelled them. */
export const APT_DATA_EXTRACTS: AptDataExtract[] = [
  { code: 'APTR041', label: 'Linkages and Licences Data' },
  { code: 'APTR013', label: 'TSA Apportionment Data' },
];

/** A PDF report's inputs; send only those the report takes. */
export interface AptReportParams {
  /** yyyy-mm-dd */
  reportDate?: string;
  managementUnitId?: number;
  /** A region's org unit number. */
  orgUnitNo?: number;
}

const BASE = '/api/fta/apt/reports';

/**
 * GET /api/fta/apt/reports/{code} — the report as a PDF, rendered in the backend from APT2's own
 * templates. An error carries the backend's message.
 */
export function getAptReportPdf(code: string, params: AptReportParams = {}): Promise<Blob> {
  return apiGetForBlob(`${BASE}/${encodeURIComponent(code)}${toQuery({ ...params })}`);
}

/**
 * GET /api/fta/apt/reports/{code}/zip — the report for every management unit (APTR011) or region
 * (APTR012, APTR013) the form offers, one PDF each, zipped. A PDF that could not be generated is
 * listed in the zip's not-generated.txt.
 */
export function getAptReportZip(code: string, reportDate: string): Promise<Blob> {
  return apiGetForBlob(`${BASE}/${encodeURIComponent(code)}/zip${toQuery({ reportDate })}`);
}

/** A batch's zip name: the report's file name (`APTR011_TSAAAC.zip`). */
export function aptReportZipName(report: AptPdfReport) {
  return `${report.fileName}.zip`;
}

/**
 * GET /api/fta/apt/reports/{code}/csv — saves the extract under the server's file name, APT2's
 * (`TSA_Apportionment_Data_APTR013.csv`).
 */
export function downloadAptDataExtract(code: string): Promise<void> {
  return downloadCsv(`${BASE}/${encodeURIComponent(code)}/csv`);
}

/**
 * A generated PDF's file name: the report code and the chosen management unit or region
 * (`APTR011_Arrow_TSA.pdf`), or, without one, the report's
 * file name (`APTR017_AACbyTSA.pdf`). Spaces become underscores.
 */
export function aptReportFileName(report: AptPdfReport, chosen?: string | null) {
  const name = chosen?.trim() ? `${report.code} ${chosen.trim()}` : report.fileName;
  return `${name.replace(/\s+/g, '_')}.pdf`;
}
