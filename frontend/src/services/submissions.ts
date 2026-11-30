import { apiPostForm } from './http';

/** Which check found an issue, in the order they run. */
export type SubmissionStage = 'FILE' | 'SCHEMA' | 'GEOMETRY' | 'RULE' | 'DATABASE';
export type SubmissionSeverity = 'ERROR' | 'WARNING';

/** Mirrors the backend SubmissionIssue. */
export interface SubmissionIssue {
  stage: SubmissionStage;
  severity: SubmissionSeverity;
  /** Legacy message key or schema validator code. */
  code: string | null;
  message: string;
  line: number | null;
  column: number | null;
  /** 1-based application position in the file; null for the whole file. */
  application: number | null;
  /** The cutting permit or block it is about. */
  feature: string | null;
}

export interface SubmissionApplication {
  index: number;
  type: string;
  typeLabel: string;
  forestFileId: string | null;
  cuttingPermitId: string | null;
  purpose: string | null;
  districtCode: string | null;
  featureCount: number;
  line: number | null;
  errorCount: number;
}

/** Mirrors the backend SubmissionCheckService.CheckResult. */
export interface SubmissionCheckResult {
  fileName: string;
  schemaVersion: number | null;
  valid: boolean;
  clientNumber: string | null;
  districtCode: string | null;
  applications: SubmissionApplication[];
  issues: SubmissionIssue[];
}

/** POST /api/fta/submissions/check — reads and checks a submission file; writes nothing. */
export function checkSubmission(file: File): Promise<SubmissionCheckResult> {
  const form = new FormData();
  form.append('file', file);
  return apiPostForm<SubmissionCheckResult>('/api/fta/submissions/check', form);
}
