import {
  ArrowLeft,
  ArrowRight,
  CheckmarkFilled,
  ErrorFilled,
  InformationFilled,
} from '@carbon/icons-react';
import {
  Button,
  InlineLoading,
  Table,
  TableBody,
  TableCell,
  TableContainer,
  TableHead,
  TableHeader,
  TableRow,
  Tag,
} from '@carbon/react';
import { useMemo, useRef, useState, type FC } from 'react';

import DragDropFileInput from '@/components/DragDropFileInput';
import { safeErrorMessage } from '@/lib/errorMessage';
import PageLayout from '@/pages/PageLayout';
import {
  checkSubmission,
  type SubmissionApplication,
  type SubmissionCheckResult,
  type SubmissionIssue,
  type SubmissionStage,
} from '@/services/submissions';

import './submission-upload.scss';

/** The backend's multipart limit (spring.servlet.multipart.max-file-size). */
const MAX_BYTES = 5 * 1024 * 1024;
const ACCEPT = ['.xml', '.zip'] as const;

const STAGE_LABEL: Record<SubmissionStage, string> = {
  FILE: 'File',
  SCHEMA: 'Schema',
  GEOMETRY: 'Geometry',
  RULE: 'Application rule',
  DATABASE: 'FTA rule',
};

const PURPOSE_LABEL: Record<string, string> = { A: 'Amend', N: 'New', R: 'Retire' };

type Step = 'upload' | 'review';

/**
 * FTA electronic submission upload — what licensees did through ESF in legacy. Picking a file
 * checks it at once: the file and its schema, the GML geometry, then FTASVC's application rules.
 * Every issue is listed with its line, application and block, and can be downloaded as CSV.
 * Laid out as nr-fsp's data submission page (stepper, dropzone, status banner, issues table).
 */
const SubmissionUpload: FC = () => {
  const [step, setStep] = useState<Step>('upload');
  const [file, setFile] = useState<File | null>(null);
  const [fileError, setFileError] = useState<string | undefined>();
  const [checking, setChecking] = useState(false);
  const [result, setResult] = useState<SubmissionCheckResult | null>(null);
  const [requestError, setRequestError] = useState<string | null>(null);
  // Ignore a slow check's answer once another file has been picked.
  const latest = useRef(0);

  const pick = async (f: File) => {
    setFile(f);
    setResult(null);
    setRequestError(null);
    const name = f.name.toLowerCase();
    if (!ACCEPT.some((ext) => name.endsWith(ext))) {
      setFileError(
        'The file must be an XML file (.xml) or a zip file (.zip) holding one XML file.',
      );
      return;
    }
    if (f.size > MAX_BYTES) {
      setFileError('The file is larger than the 5 MB limit.');
      return;
    }
    setFileError(undefined);
    const run = ++latest.current;
    setChecking(true);
    try {
      const r = await checkSubmission(f);
      if (run === latest.current) setResult(r);
    } catch (e) {
      if (run === latest.current) setRequestError(safeErrorMessage(e));
    } finally {
      if (run === latest.current) setChecking(false);
    }
  };

  const remove = () => {
    latest.current++;
    setFile(null);
    setResult(null);
    setFileError(undefined);
    setRequestError(null);
    setChecking(false);
  };

  const errors = result?.issues.filter((i) => i.severity === 'ERROR').length ?? 0;
  const warnings = result?.issues.filter((i) => i.severity === 'WARNING').length ?? 0;
  const canReview = !!result && result.valid && !checking;

  return (
    <PageLayout
      title="Upload Submission"
      subtitle="Check an FTA electronic submission (XML or zip) before it is submitted."
    >
      <div className="sub-upload">
        <ol className="sub-stepper" aria-label="Steps">
          <StepItem n={1} label="Upload" state={step === 'upload' ? 'current' : 'complete'} />
          <StepItem n={2} label="Review" state={step === 'review' ? 'current' : 'incomplete'} />
        </ol>

        {step === 'upload' && (
          <>
            <section className="sub-card">
              <DragDropFileInput
                label="Submission file"
                helperText="Accepted formats: XML, or a zip file holding one XML file. Maximum file size: 5 MB."
                accept={ACCEPT}
                file={file}
                disabled={checking}
                invalid={!!fileError || !!requestError || (!!result && !result.valid)}
                invalidText={fileError}
                onSelect={(f) => void pick(f)}
                onRemove={remove}
              />

              {checking && (
                <Notice kind="info" title="Checking file">
                  Running the file, schema, geometry and application checks…
                </Notice>
              )}
              {requestError && (
                <Notice kind="error" title="The file could not be checked">
                  {requestError}
                </Notice>
              )}
              {result && !checking && result.valid && (
                <Notice kind="success" title="Submission checked">
                  {`'${result.fileName}' passed every check`}
                  {warnings > 0 ? `, with ${warnings} warning${warnings === 1 ? '' : 's'}` : ''}
                  {`. ${result.applications.length} application${result.applications.length === 1 ? '' : 's'} found.`}
                </Notice>
              )}
              {result && !checking && !result.valid && (
                <Notice
                  kind="error"
                  title={`${errors} issue${errors === 1 ? '' : 's'} found in ${result.fileName}`}
                >
                  Correct the issues in your source file, then replace the file to check it again.
                </Notice>
              )}

              {result && !checking && result.applications.length > 0 && (
                <ApplicationsTable applications={result.applications} showErrors={!result.valid} />
              )}
              {result && !checking && result.issues.length > 0 && <IssuesTable result={result} />}
            </section>

            <div className="sub-actions">
              <Button
                kind="primary"
                renderIcon={ArrowRight}
                disabled={!canReview}
                onClick={() => setStep('review')}
              >
                Review
              </Button>
            </div>
          </>
        )}

        {step === 'review' && result && (
          <>
            <section className="sub-card">
              <dl className="sub-summary">
                <div>
                  <dt>File</dt>
                  <dd>{result.fileName}</dd>
                </div>
                <div>
                  <dt>Schema version</dt>
                  <dd>{result.schemaVersion ?? '—'}</dd>
                </div>
                <div>
                  <dt>Client</dt>
                  <dd>{result.clientNumber ?? '—'}</dd>
                </div>
                <div>
                  <dt>District</dt>
                  <dd>{result.districtCode ?? '—'}</dd>
                </div>
              </dl>
              <ApplicationsTable applications={result.applications} showErrors={false} />
            </section>
            <div className="sub-actions">
              <Button kind="tertiary" renderIcon={ArrowLeft} onClick={() => setStep('upload')}>
                Back
              </Button>
            </div>
          </>
        )}
      </div>
    </PageLayout>
  );
};

const StepItem: FC<{ n: number; label: string; state: 'current' | 'complete' | 'incomplete' }> = ({
  n,
  label,
  state,
}) => (
  <li
    className={`sub-step sub-step--${state}`}
    aria-current={state === 'current' ? 'step' : undefined}
  >
    <span className={`sub-step__dot sub-step__dot--${state}`} aria-hidden="true" />
    <span className="sub-step__name">{`${n}. ${label}`}</span>
  </li>
);

const Notice: FC<{
  kind: 'info' | 'success' | 'error';
  title: string;
  children: React.ReactNode;
}> = ({ kind, title, children }) => {
  const Icon =
    kind === 'success' ? CheckmarkFilled : kind === 'error' ? ErrorFilled : InformationFilled;
  return (
    <div className={`sub-notice sub-notice--${kind}`} role={kind === 'error' ? 'alert' : 'status'}>
      <span className="sub-notice__icon">
        {kind === 'info' ? <InlineLoading description="" /> : <Icon size={18} />}
      </span>
      <div>
        <p className="sub-notice__title">{title}</p>
        <p className="sub-notice__msg">{children}</p>
      </div>
    </div>
  );
};

const appLabel = (a: SubmissionApplication) =>
  [a.forestFileId, a.cuttingPermitId ? `CP ${a.cuttingPermitId}` : null]
    .filter(Boolean)
    .join(' ') || 'New file';

const ApplicationsTable: FC<{ applications: SubmissionApplication[]; showErrors: boolean }> = ({
  applications,
  showErrors,
}) => (
  <div className="bordered-table sub-table">
    <TableContainer title="Applications">
      <Table size="md">
        <TableHead>
          <TableRow>
            <TableHeader>#</TableHeader>
            <TableHeader>Type</TableHeader>
            <TableHeader>File</TableHeader>
            <TableHeader>Purpose</TableHeader>
            <TableHeader>District</TableHeader>
            <TableHeader>Blocks</TableHeader>
            {showErrors && <TableHeader>Issues</TableHeader>}
          </TableRow>
        </TableHead>
        <TableBody>
          {applications.map((a) => (
            <TableRow key={a.index}>
              <TableCell>{a.index}</TableCell>
              <TableCell>{a.typeLabel}</TableCell>
              <TableCell>{appLabel(a)}</TableCell>
              <TableCell>{a.purpose ? (PURPOSE_LABEL[a.purpose] ?? a.purpose) : '—'}</TableCell>
              <TableCell>{a.districtCode ?? '—'}</TableCell>
              <TableCell>{a.featureCount}</TableCell>
              {showErrors && (
                <TableCell>
                  {a.errorCount > 0 ? (
                    <Tag type="red" size="sm">
                      {a.errorCount}
                    </Tag>
                  ) : (
                    <Tag type="green" size="sm">
                      None
                    </Tag>
                  )}
                </TableCell>
              )}
            </TableRow>
          ))}
        </TableBody>
      </Table>
    </TableContainer>
  </div>
);

const location = (i: SubmissionIssue) =>
  i.line == null ? '—' : i.column == null ? `Line ${i.line}` : `Line ${i.line}, col ${i.column}`;

const csvCell = (s: string | number | null) => `"${String(s ?? '').replace(/"/g, '""')}"`;

const IssuesTable: FC<{ result: SubmissionCheckResult }> = ({ result }) => {
  const appsByIndex = useMemo(
    () => new Map(result.applications.map((a) => [a.index, a])),
    [result.applications],
  );
  const where = (i: SubmissionIssue) => {
    if (i.application == null) return 'File';
    const a = appsByIndex.get(i.application);
    return `#${i.application}${a ? ` ${appLabel(a)}` : ''}`;
  };
  const csvHref = useMemo(() => {
    const rows = [
      ['Severity', 'Check', 'Application', 'Feature', 'Line', 'Column', 'Issue', 'Code'],
      ...result.issues.map((i) => [
        i.severity,
        STAGE_LABEL[i.stage],
        where(i),
        i.feature,
        i.line,
        i.column,
        i.message,
        i.code,
      ]),
    ];
    const csv = rows.map((r) => r.map(csvCell).join(',')).join('\r\n');
    return `data:text/csv;charset=utf-8,${encodeURIComponent(csv)}`;
    // where() only reads appsByIndex
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [result.issues, appsByIndex]);

  return (
    <div className="sub-issues">
      <div className="sub-issues__header">
        <span>{`Validation issues (${result.issues.length})`}</span>
        <a
          className="sub-issues__download"
          href={csvHref}
          download={`${result.fileName.replace(/\.[^.]+$/, '')}-issues.csv`}
        >
          Download issues (.csv)
        </a>
      </div>
      <div className="bordered-table">
        <TableContainer>
          <Table size="md" useZebraStyles>
            <TableHead>
              <TableRow>
                <TableHeader>Severity</TableHeader>
                <TableHeader>Check</TableHeader>
                <TableHeader>Application</TableHeader>
                <TableHeader>Feature</TableHeader>
                <TableHeader>Location</TableHeader>
                <TableHeader>Issue</TableHeader>
              </TableRow>
            </TableHead>
            <TableBody>
              {result.issues.map((i, n) => (
                <TableRow key={n}>
                  <TableCell>
                    <Tag type={i.severity === 'ERROR' ? 'red' : 'warm-gray'} size="sm">
                      {i.severity === 'ERROR' ? 'Error' : 'Warning'}
                    </Tag>
                  </TableCell>
                  <TableCell>{STAGE_LABEL[i.stage]}</TableCell>
                  <TableCell>{where(i)}</TableCell>
                  <TableCell>{i.feature ?? '—'}</TableCell>
                  <TableCell className="sub-issues__location">{location(i)}</TableCell>
                  <TableCell>{i.message}</TableCell>
                </TableRow>
              ))}
            </TableBody>
          </Table>
        </TableContainer>
      </div>
    </div>
  );
};

export default SubmissionUpload;
