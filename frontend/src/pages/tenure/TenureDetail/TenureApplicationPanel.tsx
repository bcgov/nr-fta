import { DocumentTasks, Map as MapIcon, Misuse, Stamp, View } from '@carbon/icons-react';
import {
  Button,
  Checkbox,
  InlineNotification,
  OverflowMenu,
  OverflowMenuItem,
  Stack,
  Table,
  TableBody,
  TableCell,
  TableContainer,
  TableHead,
  TableHeader,
  TableRow,
  TextInput,
} from '@carbon/react';
import { useCallback, useState, type FC, type ReactNode } from 'react';
import { Link } from 'react-router-dom';

import AsyncBoundary from '@/components/AsyncBoundary';
import ConfirmationModal from '@/components/ConfirmationModal';
import DragDropFileInput from '@/components/DragDropFileInput';
import { EmptyState } from '@/components/EmptyState/EmptyState';
import { Modal } from '@/components/Modal';
import StatusPill from '@/components/StatusTag/StatusPill';
import UserName from '@/components/UserName';
import { useAuth } from '@/context/auth/useAuth';
import { useNotification } from '@/context/notification/useNotification';
import { useApiResource } from '@/hooks/useApiResource';
import { downloadBlob } from '@/lib/downloadBlob';
import { mapViewUrl, openMapView, sncUrl } from '@/lib/externalUrls';
import TenureAppMetricsModal from '@/pages/tenure/TenureAppMetrics';
import { canManageHarvest, effectiveRole } from '@/routes/access';
import {
  getTenureAppAdjudicationReport,
  getTenureAppExhibitAImage,
  getTenureAppFinalPermit,
  getTenureAppProfDecs,
  getTenureAppTab,
  issueTenureAppPermit,
  type TenureAppColumns,
  type TenureAppDocument,
  type TenureAppProfDec,
  type TenureAppRow,
} from '@/services/tenure_tenureapp';
import { formatDate } from '@/utils/formatDate';

import ExhibitADialog from './ExhibitADialog';
import ExhibitARegenDialog from './ExhibitARegenDialog';
import ExhibitAUploadDialog from './ExhibitAUploadDialog';
import UnavailableNotice from './UnavailableNotice';

import type { SharedTenurePanelProps } from './panelProps';

const dash = (v: string | number | null | undefined): string | number =>
  v === null || v === undefined || v === '' ? '—' : v;
const date = (v: string | null | undefined) => dash(formatDate(v));
const yesNo = (b: boolean) => (b ? 'Yes' : 'No');
const num = (v: number | null, digits = 4) =>
  v === null || v === undefined
    ? '—'
    : v.toLocaleString('en-CA', { minimumFractionDigits: 0, maximumFractionDigits: digits });
const codeDesc = (code: string | null, desc: string | null) =>
  code && desc ? `${code} - ${desc}` : dash(desc ?? code);

/** Pill colours for TENURE_APPLICATION_STATE_CODE (Inbox, Approved, Issued, Rejected…). */
const STATE_VARIANTS: Record<string, string> = {
  INB: 'submitted',
  APP: 'approved',
  ISS: 'in-effect',
  REJ: 'rejected',
};

/** Legacy web.xml max-upload-file-size: a file this size or larger is refused. */
const MAX_UPLOAD_BYTES = 4_194_304;
/** Legacy's Email field maxlength. */
const MAX_EMAIL = 50;
/** Fta950xTenAppIssuePermitForm.EMAIL_PATTERN. */
const EMAIL_PATTERN =
  /^[_A-Za-z0-9+-]+(\.[_A-Za-z0-9-]+)*@[A-Za-z0-9-]+(\.[A-Za-z0-9]+)*(\.[A-Za-z]{2,})$/;

/** Legacy Add Email's check: which field failed and its message, or null. */
const checkEmail = (
  email: string,
  reconfirm: string,
): { field: 'email' | 'reconfirm'; message: string } | null => {
  if (!email) return { field: 'email', message: 'Email is mandatory.' };
  if (!EMAIL_PATTERN.test(email))
    return { field: 'email', message: 'Email has an invalid email format.' };
  if (!reconfirm) return { field: 'reconfirm', message: 'Reconfirm Email is mandatory.' };
  if (!EMAIL_PATTERN.test(reconfirm))
    return { field: 'reconfirm', message: 'Reconfirm Email has an invalid email format.' };
  if (email !== reconfirm)
    return { field: 'reconfirm', message: 'The Email must equal Reconfirm Email.' };
  return null;
};

/** A white card with an icon heading and a count, around one of the tab's lists. */
const Section: FC<{ title: string; icon: typeof Stamp; count: number; children: ReactNode }> = ({
  title,
  icon: Icon,
  count,
  children,
}) => (
  <section className="fsp-info__tile">
    <header className="fsp-info__tile-header">
      <h2 className="fsp-info__section-title">
        <Icon size={20} />
        <span>{title}</span>
      </h2>
      <span className="detail-tab__reason">
        {count} {count === 1 ? 'row' : 'rows'}
      </span>
    </header>
    <div className="bordered-table">
      <TableContainer>{children}</TableContainer>
    </div>
  </section>
);

/** One spatial-submission row's React key: legacy can list an application once per feature. */
const rowKey = (r: TenureAppRow, i: number) =>
  `${r.tenureAppId ?? 'x'}-${r.mapFeatureId ?? ''}-${r.hvaSkey ?? ''}-${i}`;

/**
 * The Tenure application tab of the tenure detail — legacy FTA950 (Tenure
 * Application List): the ESF tenure applications ("spatial submissions")
 * submitted for the file, the smart-form cutting-permit requests and the
 * rejected CP submissions.
 *
 * Issue Permit is legacy's popup (Fta950xTenAppIssuePermit): recipients added
 * one at a time with a reconfirmed e-mail, a document name, Attach Document To
 * Email and the permit PDF. The server checks the issuance
 * (FTA_950X_TEN_APP_ISSUE_PERMIT), uploads the PDF to document management,
 * issues the permit with the document's link and e-mails the recipients.
 * Allowed for an approved or issued application. The Prof Dec flag opens the
 * application's professional declarations.
 *
 * Legacy's other row actions: the Exhibit A (a PDF is downloaded, a JPG opens
 * FTA304's page — ExhibitADialog), Upload Exhibit A (FTA307 —
 * ExhibitAUploadDialog; Administrator and HA Senior, as legacy's super user,
 * feature and senior admin; not for a rejected or regenerating application),
 * Regenerate Exhibit A (FTA306 — ExhibitARegenDialog; the same roles and the
 * same disabling as Upload, the map redrawn in the background),
 * Map view (legacy's Map View button: MapView, `VITE_MAPVIEW_URL`, zoomed to the
 * application's extent; disabled when the environment has no MapView URL),
 * Download Final Permit (an issued application) and Adjudication Report. Both
 * downloads read the document's recorded link back from document storage;
 * one filed in the NRS DMS (legacy FTA, SNC) is refused with a message.
 */
interface TenureApplicationPanelProps extends SharedTenurePanelProps {
  /**
   * Drop the Issue permit and Professional declaration actions: the range tenure
   * page. The document actions stay (legacy showed them for range files too).
   */
  hideActions?: boolean;
}

const TenureApplicationPanel: FC<TenureApplicationPanelProps> = ({
  tenure,
  canEdit,
  onTenureChanged,
  hideActions = false,
}) => {
  const forestFileId = tenure.forestFileId;
  const { display } = useNotification();
  const { user } = useAuth();
  // Legacy FTA307: super user, feature admin, senior admin.
  const mayUploadExhibitA = canManageHarvest(user);
  // Legacy FTA304: every profile but Forest Practices Branch (Range HQ).
  const mayViewExhibitA = effectiveRole(user) !== 'FTA_RANGE_HEADQUARTERS_ADMIN';
  const fetcher = useCallback(() => getTenureAppTab(forestFileId), [forestFileId]);
  const { data, loading, error, reload } = useApiResource(fetcher, [forestFileId]);

  // Issue permit dialog
  const [issuing, setIssuing] = useState<TenureAppRow | null>(null);
  const [recipients, setRecipients] = useState<string[]>([]);
  const [email, setEmail] = useState('');
  const [reconfirmEmail, setReconfirmEmail] = useState('');
  const [emailError, setEmailError] = useState<string | undefined>();
  const [reconfirmError, setReconfirmError] = useState<string | undefined>();
  const [documentName, setDocumentName] = useState('');
  const [attachDocument, setAttachDocument] = useState(true);
  const [permitFile, setPermitFile] = useState<File | null>(null);
  // Upload and Issue's refusals: a snackbar over the dialog, which stays open.
  const refuseIssue = (message: string) =>
    display({ kind: 'error', title: 'Could not issue the permit.', subtitle: message, timeout: 0 });
  const [confirmNotPdf, setConfirmNotPdf] = useState(false);
  const [saving, setSaving] = useState(false);

  // Exhibit A (JPG), Upload and Regenerate Exhibit A dialogs; a download in progress
  const [exhibitAFor, setExhibitAFor] = useState<number | null>(null);
  const [uploadFor, setUploadFor] = useState<number | null>(null);
  const [regenFor, setRegenFor] = useState<number | null>(null);
  const [metricsFor, setMetricsFor] = useState<number | null>(null);
  const [downloading, setDownloading] = useState(false);

  // Prof Dec dialog
  const [profDecFor, setProfDecFor] = useState<TenureAppRow | null>(null);
  const [profDecs, setProfDecs] = useState<TenureAppProfDec[] | null>(null);
  const [profDecError, setProfDecError] = useState<string | null>(null);

  const openIssue = (r: TenureAppRow) => {
    setIssuing(r);
    setRecipients([]);
    setEmail('');
    setReconfirmEmail('');
    setEmailError(undefined);
    setReconfirmError(undefined);
    setDocumentName('');
    setAttachDocument(true);
    setPermitFile(null);
  };

  const closeIssue = () => {
    if (!saving) setIssuing(null);
  };

  // Legacy Add Email: checks the pair, appends the address, clears both fields.
  const addEmail = () => {
    const problem = checkEmail(email, reconfirmEmail);
    if (problem) {
      setEmailError(problem.field === 'email' ? problem.message : undefined);
      setReconfirmError(problem.field === 'reconfirm' ? problem.message : undefined);
      return;
    }
    setRecipients((prev) => [...prev, email]);
    setEmail('');
    setReconfirmEmail('');
    setEmailError(undefined);
    setReconfirmError(undefined);
  };

  // Legacy Upload and Issue: a document name and a file first, then (server-side
  // in legacy) the file's size and the recipients; a non-PDF asks to proceed.
  const startIssue = () => {
    if (!documentName || !permitFile) {
      refuseIssue(
        'A PDF document must be selected and a document name given before you can proceed.',
      );
      return;
    }
    if (permitFile.size === 0) {
      refuseIssue('The uploaded file was empty.');
      return;
    }
    if (permitFile.size >= MAX_UPLOAD_BYTES) {
      refuseIssue('Uploaded files cannot be larger than 4.0Mb.');
      return;
    }
    if (recipients.length === 0) {
      refuseIssue('Recipients is mandatory.');
      return;
    }
    if (!permitFile.name.toUpperCase().endsWith('.PDF')) {
      setConfirmNotPdf(true);
      return;
    }
    void submitIssue();
  };

  const submitIssue = async () => {
    if (!issuing || issuing.tenureAppId === null || !permitFile) return;
    setSaving(true);
    try {
      const res = await issueTenureAppPermit(forestFileId, issuing.tenureAppId, {
        hvaSkey: issuing.hvaSkey,
        documentName,
        recipients,
        attachDocument,
        file: permitFile,
      });
      display({
        kind: 'success',
        title: `Permit issued for application ${issuing.tenureAppId}.`,
        subtitle: res.message,
        timeout: 7000,
      });
      if (res.emailWarning) {
        display({
          kind: 'warning',
          title: 'E-mail not sent.',
          subtitle: res.emailWarning,
          timeout: 15000,
        });
      }
      setIssuing(null);
      reload();
      // Issuing sets the file's status to HI.
      onTenureChanged();
    } catch (err) {
      display({
        kind: 'error',
        title: 'Could not issue the permit.',
        subtitle: err instanceof Error ? err.message : 'Request failed',
        timeout: 10000,
      });
    } finally {
      setSaving(false);
    }
  };

  /** Fetches one of the row's documents and hands it to the browser. */
  const download = async (fetchDoc: () => Promise<TenureAppDocument>, what: string) => {
    setDownloading(true);
    try {
      const doc = await fetchDoc();
      downloadBlob(doc.blob, doc.fileName);
    } catch (err) {
      display({
        kind: 'error',
        title: `Could not download the ${what}.`,
        subtitle: err instanceof Error ? err.message : 'Request failed',
        timeout: 10000,
      });
    } finally {
      setDownloading(false);
    }
  };

  // Legacy's Exhibit A link: a PDF is downloaded, a JPG opens FTA304.
  const viewExhibitA = (r: TenureAppRow) => {
    const id = r.tenureAppId;
    if (id === null) return;
    if (r.exhibitAMimeType === 'JPG') setExhibitAFor(id);
    else void download(() => getTenureAppExhibitAImage(forestFileId, id), 'Exhibit A');
  };

  const openProfDec = (r: TenureAppRow) => {
    if (r.tenureAppId === null) return;
    setProfDecFor(r);
    setProfDecs(null);
    setProfDecError(null);
    getTenureAppProfDecs(forestFileId, r.tenureAppId, r.cuttingPermitId, r.hvaSkey)
      .then(setProfDecs)
      .catch((err: unknown) =>
        setProfDecError(err instanceof Error ? err.message : 'Request failed'),
      );
  };

  const cpLink = (cpId: string, text: string) => (
    <Link
      to={`/harvesting-authority/${encodeURIComponent(cpId)}?forestFileId=${encodeURIComponent(
        forestFileId,
      )}`}
    >
      {text}
    </Link>
  );

  const markCell = (r: TenureAppRow, cols: TenureAppColumns) => {
    if (!r.timberMark) return '—';
    if (cols.cpLinksToPermit && r.cuttingPermitId) return cpLink(r.cuttingPermitId, r.timberMark);
    // Legacy linked a non-timber file's mark to that mark's own file (FTA100).
    if (!(data?.fileTypeCode ?? '').startsWith('A'))
      return <Link to={`/tenures/${encodeURIComponent(r.timberMark)}`}>{r.timberMark}</Link>;
    return r.timberMark;
  };

  const applicationsTable = (rows: TenureAppRow[], cols: TenureAppColumns) => {
    const headers: string[] = [
      'Submission ID',
      'Submitted',
      'Submitted by',
      'Org',
      'Application ID',
      'SNC',
      ...(cols.status ? ['Status'] : []),
      ...(cols.applicationType ? ['Type'] : []),
      'Description',
      'Purpose',
      ...(cols.featureType ? ['Feature type'] : []),
      ...(cols.chart ? ['Chart ID', 'Chart block ID'] : []),
      ...(cols.cuttingPermit ? ['CP/HVA ID'] : []),
      ...(cols.timberMark ? ['Mark'] : []),
      ...(cols.location ? ['Location'] : []),
      ...(cols.pointOfCommencement ? ['PofC'] : []),
      ...(cols.chart ? ['Chart volume (m³)'] : []),
      ...(cols.length ? ['Length (km)'] : []),
      ...(cols.area ? ['Area (Hectares)'] : []),
      'Decision date',
      'Issue date',
      'Rejected / issued by',
      'Exhibit A',
      'Prof dec',
    ];
    return (
      <div className="bordered-table">
        <Table size="md" useZebraStyles>
          <TableHead>
            <TableRow>
              {headers.map((h) => (
                <TableHeader key={h}>{h}</TableHeader>
              ))}
              <TableHeader>Actions</TableHeader>
            </TableRow>
          </TableHead>
          <TableBody>
            {rows.length === 0 ? (
              <TableRow>
                <TableCell colSpan={headers.length + 1} className="fsp-info__empty-cell">
                  No spatial submissions for this tenure.
                </TableCell>
              </TableRow>
            ) : (
              rows.map((r, i) => (
                <TableRow key={rowKey(r, i)}>
                  <TableCell>{dash(r.submissionId)}</TableCell>
                  <TableCell>{date(r.submissionDate)}</TableCell>
                  <TableCell>
                    <UserName userId={r.submittedBy} />
                  </TableCell>
                  <TableCell title={r.orgUnitName ?? undefined}>{dash(r.orgUnitCode)}</TableCell>
                  <TableCell>{dash(r.tenureAppId)}</TableCell>
                  <TableCell>
                    {/* Legacy 950x: an SNC link to the application's status request. */}
                    {!r.clearanceStatusRequestUri ? (
                      '—'
                    ) : sncUrl(r.clearanceStatusRequestUri) ? (
                      <a
                        href={sncUrl(r.clearanceStatusRequestUri) ?? undefined}
                        target="_blank"
                        rel="noopener noreferrer"
                      >
                        SNC
                      </a>
                    ) : (
                      // No SNC URL configured for this environment: the request exists, unlinked.
                      'SNC'
                    )}
                  </TableCell>
                  {cols.status && (
                    <TableCell>
                      <StatusPill
                        code={r.statusCode}
                        description={r.statusDesc}
                        variant={r.statusCode ? STATE_VARIANTS[r.statusCode] : undefined}
                      />
                    </TableCell>
                  )}
                  {cols.applicationType && (
                    <TableCell>{codeDesc(r.applicationTypeCode, r.applicationTypeDesc)}</TableCell>
                  )}
                  <TableCell>{dash(r.description)}</TableCell>
                  <TableCell>{dash(r.purposeDesc)}</TableCell>
                  {cols.featureType && <TableCell>{dash(r.featureTypeDesc)}</TableCell>}
                  {cols.chart && <TableCell>{dash(r.chartAreaId)}</TableCell>}
                  {cols.chart && <TableCell>{dash(r.chartBlockId)}</TableCell>}
                  {cols.cuttingPermit && (
                    <TableCell>
                      {r.cuttingPermitId
                        ? cols.cpLinksToPermit
                          ? cpLink(r.cuttingPermitId, r.cuttingPermitId)
                          : r.cuttingPermitId
                        : '—'}
                    </TableCell>
                  )}
                  {cols.timberMark && <TableCell>{markCell(r, cols)}</TableCell>}
                  {cols.location && <TableCell>{dash(r.location)}</TableCell>}
                  {cols.pointOfCommencement && <TableCell>{dash(r.pointOfCommencement)}</TableCell>}
                  {cols.chart && <TableCell>{num(r.chartVolume)}</TableCell>}
                  {cols.length && <TableCell>{num(r.objectLength)}</TableCell>}
                  {cols.area && <TableCell>{num(r.objectArea)}</TableCell>}
                  <TableCell>{date(r.decisionDate)}</TableCell>
                  <TableCell>{date(r.issuanceDate)}</TableCell>
                  <TableCell>
                    <UserName userId={r.decidedBy} />
                  </TableCell>
                  <TableCell>
                    {r.viewExhibitAAllowed && mayViewExhibitA ? (
                      <Button
                        kind="ghost"
                        size="sm"
                        renderIcon={View}
                        disabled={downloading}
                        onClick={() => viewExhibitA(r)}
                      >
                        View
                      </Button>
                    ) : (
                      yesNo(r.exhibitAImage)
                    )}
                  </TableCell>
                  <TableCell>
                    {r.professionalDeclaration ? (
                      <Button
                        kind="ghost"
                        size="sm"
                        renderIcon={View}
                        onClick={() => openProfDec(r)}
                      >
                        View
                      </Button>
                    ) : (
                      'No'
                    )}
                  </TableCell>
                  <TableCell>
                    <OverflowMenu
                      size="sm"
                      flipped
                      iconDescription={`Application ${r.tenureAppId ?? ''} actions`}
                    >
                      <OverflowMenuItem
                        itemText="Details/Metrics"
                        disabled={r.tenureAppId === null || data?.fileTypeCode === 'C01'}
                        onClick={() => setMetricsFor(r.tenureAppId)}
                      />
                      {!hideActions && (
                        <OverflowMenuItem
                          itemText="Issue permit"
                          disabled={!canEdit || !r.issuePermitAllowed}
                          title={canEdit ? (r.issuePermitReason ?? undefined) : undefined}
                          onClick={() => openIssue(r)}
                        />
                      )}
                      {!hideActions && (
                        <OverflowMenuItem
                          itemText="Professional declaration"
                          disabled={!r.professionalDeclaration}
                          onClick={() => openProfDec(r)}
                        />
                      )}
                      <OverflowMenuItem
                        itemText="View Exhibit A"
                        disabled={!mayViewExhibitA || !r.viewExhibitAAllowed || downloading}
                        onClick={() => viewExhibitA(r)}
                      />
                      <OverflowMenuItem
                        itemText="Upload Exhibit A"
                        disabled={!mayUploadExhibitA || !r.uploadExhibitAAllowed}
                        onClick={() => setUploadFor(r.tenureAppId)}
                      />
                      <OverflowMenuItem
                        itemText="Regenerate Exhibit A"
                        disabled={!mayUploadExhibitA || !r.uploadExhibitAAllowed}
                        onClick={() => setRegenFor(r.tenureAppId)}
                      />
                      <OverflowMenuItem
                        itemText="Download final permit"
                        disabled={!r.finalPermitAllowed || r.tenureAppId === null || downloading}
                        onClick={() => {
                          const id = r.tenureAppId;
                          if (id !== null)
                            void download(
                              () => getTenureAppFinalPermit(forestFileId, id),
                              'final permit',
                            );
                        }}
                      />
                      <OverflowMenuItem
                        itemText="Adjudication report"
                        disabled={r.tenureAppId === null || downloading}
                        onClick={() => {
                          const id = r.tenureAppId;
                          if (id !== null)
                            void download(
                              () => getTenureAppAdjudicationReport(forestFileId, id),
                              'adjudication report',
                            );
                        }}
                      />
                      <OverflowMenuItem
                        itemText="Map view"
                        disabled={mapViewUrl(r) === null}
                        onClick={() => {
                          // Legacy's Map View: MapView zoomed to the application's extent.
                          const url = mapViewUrl(r);
                          if (url) openMapView(url);
                        }}
                      />
                    </OverflowMenu>
                  </TableCell>
                </TableRow>
              ))
            )}
          </TableBody>
        </Table>
      </div>
    );
  };

  const profDec = profDecs?.[0];

  return (
    <div className="fsp-info__tab-panel">
      <AsyncBoundary
        loading={loading}
        error={error}
        onRetry={reload}
        loadingText="Loading tenure applications…"
      >
        {data && <UnavailableNotice notices={data.unavailable} />}
        {data &&
          (data.applications.length === 0 &&
          data.cpRequests.length === 0 &&
          data.cpRejections.length === 0 ? (
            <EmptyState
              icon={<DocumentTasks size={48} />}
              title="No tenure applications for this tenure"
              body="Applications submitted through ESF for this file appear here."
            />
          ) : (
            <>
              {data.warning && (
                <InlineNotification
                  kind="warning"
                  lowContrast
                  hideCloseButton
                  title="Note:"
                  subtitle={data.warning.replace(/^NOTE:\s*/, '')}
                />
              )}
              <Section title="Spatial submissions" icon={MapIcon} count={data.applications.length}>
                {applicationsTable(data.applications, data.columns)}
              </Section>
              {(data.cpRequests.length > 0 || (data.fileTypeCode ?? '').startsWith('A')) && (
                <Section
                  title="Smart form applications"
                  icon={Stamp}
                  count={data.cpRequests.length}
                >
                  <div className="bordered-table">
                    <Table size="md" useZebraStyles>
                      <TableHead>
                        <TableRow>
                          <TableHeader>Cutting Permit ID</TableHeader>
                          <TableHeader>Submitted</TableHeader>
                          <TableHeader>Request type</TableHeader>
                          <TableHeader>State</TableHeader>
                          <TableHeader>Accepted by</TableHeader>
                          <TableHeader>Completion date</TableHeader>
                          <TableHeader>Rationale</TableHeader>
                          <TableHeader>Rationale doc</TableHeader>
                        </TableRow>
                      </TableHead>
                      <TableBody>
                        {data.cpRequests.length === 0 ? (
                          <TableRow>
                            <TableCell colSpan={8} className="fsp-info__empty-cell">
                              No smart form applications for this tenure.
                            </TableCell>
                          </TableRow>
                        ) : (
                          data.cpRequests.map((q, i) => (
                            <TableRow key={`${q.requestGuid ?? ''}-${i}`}>
                              <TableCell>
                                {q.cuttingPermitId
                                  ? cpLink(q.cuttingPermitId, q.cuttingPermitId)
                                  : '—'}
                              </TableCell>
                              <TableCell>{date(q.requestDate)}</TableCell>
                              <TableCell>{codeDesc(q.requestCode, q.requestDesc)}</TableCell>
                              <TableCell>
                                <StatusPill code={q.statusCode} description={q.statusDesc} />
                              </TableCell>
                              <TableCell>
                                <UserName userId={q.acceptedUserId} />
                              </TableCell>
                              <TableCell>{date(q.acceptedDate)}</TableCell>
                              <TableCell className="detail-tab__long-text">
                                {dash(q.rationaleDetail)}
                              </TableCell>
                              <TableCell>{yesNo(q.rationaleDocument)}</TableCell>
                            </TableRow>
                          ))
                        )}
                      </TableBody>
                    </Table>
                  </div>
                </Section>
              )}
              {(data.cpRejections.length > 0 || (data.fileTypeCode ?? '').startsWith('A')) && (
                <Section
                  title="CP submission rejections"
                  icon={Misuse}
                  count={data.cpRejections.length}
                >
                  <div className="bordered-table">
                    <Table size="md" useZebraStyles>
                      <TableHead>
                        <TableRow>
                          <TableHeader>Cutting Permit ID</TableHeader>
                          <TableHeader>Submission ID</TableHeader>
                          <TableHeader>Submitted</TableHeader>
                          <TableHeader>Rejected</TableHeader>
                          <TableHeader>Rejection message</TableHeader>
                        </TableRow>
                      </TableHead>
                      <TableBody>
                        {data.cpRejections.length === 0 ? (
                          <TableRow>
                            <TableCell colSpan={5} className="fsp-info__empty-cell">
                              No rejected CP submissions for this tenure.
                            </TableCell>
                          </TableRow>
                        ) : (
                          data.cpRejections.map((j, i) => (
                            <TableRow key={`${j.submissionId ?? ''}-${i}`}>
                              <TableCell>{dash(j.cuttingPermitId)}</TableCell>
                              <TableCell>{dash(j.submissionId)}</TableCell>
                              <TableCell>{date(j.submissionDate)}</TableCell>
                              <TableCell>{date(j.rejectionDate)}</TableCell>
                              <TableCell className="detail-tab__long-text">
                                {dash(j.rejectionMessage)}
                              </TableCell>
                            </TableRow>
                          ))
                        )}
                      </TableBody>
                    </Table>
                  </div>
                </Section>
              )}
            </>
          ))}
      </AsyncBoundary>

      {/* Issue permit — legacy's Issue Permit popup: upload, issue, e-mail. */}
      <Modal
        open={issuing !== null}
        passiveModal
        size="sm"
        className="detail-dialog"
        modalHeading="Issue permit"
        onRequestClose={closeIssue}
        preventCloseOnClickOutside
      >
        <Stack gap={5}>
          <p className="detail-dialog__subtitle">
            Uploads the permit to document management, issues it for application{' '}
            {issuing?.tenureAppId}
            {issuing?.cuttingPermitId ? ` (CP ${issuing.cuttingPermitId})` : ''}, setting it to
            Issued and the tenure
            {issuing?.hvaSkey ? ' and its cutting permit' : ''} to HI, and e-mails it to the
            recipients.
          </p>
          <div>
            <span className="cds--label">Recipients</span>
            <p>{recipients.length > 0 ? recipients.join(', ') : '—'}</p>
          </div>
          <TextInput
            id="tenureapp-email"
            labelText="Email"
            value={email}
            maxLength={MAX_EMAIL}
            invalid={!!emailError}
            invalidText={emailError}
            disabled={saving}
            onChange={(e) => {
              setEmail(e.target.value);
              setEmailError(undefined);
            }}
          />
          <TextInput
            id="tenureapp-reconfirm-email"
            labelText="Reconfirm email"
            value={reconfirmEmail}
            invalid={!!reconfirmError}
            invalidText={reconfirmError}
            disabled={saving}
            onChange={(e) => {
              setReconfirmEmail(e.target.value);
              setReconfirmError(undefined);
            }}
          />
          <div>
            <Button kind="tertiary" size="sm" disabled={saving} onClick={addEmail}>
              Add email
            </Button>
          </div>
          <TextInput
            id="tenureapp-document-name"
            labelText="Document name"
            value={documentName}
            disabled={saving}
            onChange={(e) => {
              setDocumentName(e.target.value);
            }}
          />
          <Checkbox
            id="tenureapp-attach-document"
            labelText="Attach document to email"
            checked={attachDocument}
            disabled={saving}
            onChange={(_, { checked }) => setAttachDocument(checked)}
          />
          <DragDropFileInput
            label="Permit PDF"
            file={permitFile}
            disabled={saving}
            onSelect={(f) => {
              setPermitFile(f);
            }}
            onRemove={() => setPermitFile(null)}
          />
        </Stack>
        <div className="detail-dialog__actions">
          <Button kind="tertiary" disabled={saving} onClick={closeIssue}>
            Cancel
          </Button>
          <Button kind="primary" disabled={saving} onClick={startIssue}>
            {saving ? 'Issuing…' : 'Upload and issue'}
          </Button>
        </div>
      </Modal>

      {/* Legacy's confirm for a file without a .PDF extension. */}
      <ConfirmationModal
        open={confirmNotPdf}
        onClose={() => setConfirmNotPdf(false)}
        heading="Not a PDF"
        confirmLabel="Proceed"
        onConfirm={() => {
          setConfirmNotPdf(false);
          void submitIssue();
        }}
      >
        <p>
          The file you are attempting to upload does not have a .PDF extension. Do you wish to
          proceed?
        </p>
      </ConfirmationModal>

      {/* Exhibit A — legacy FTA304, for a JPG image. */}
      <ExhibitADialog
        forestFileId={forestFileId}
        tenureAppId={exhibitAFor}
        onClose={() => setExhibitAFor(null)}
      />

      {/* Upload Exhibit A — legacy FTA307. */}
      <ExhibitAUploadDialog
        forestFileId={forestFileId}
        tenureAppId={uploadFor}
        onClose={() => setUploadFor(null)}
        onUploaded={() => {
          setUploadFor(null);
          reload();
        }}
      />

      {/* Regenerate Exhibit A — legacy FTA306. */}
      <ExhibitARegenDialog
        forestFileId={forestFileId}
        tenureAppId={regenFor}
        onClose={() => setRegenFor(null)}
        onRequested={() => {
          setRegenFor(null);
          reload();
        }}
      />

      {/* Details/Metrics — legacy FTA952 (holds: FTA953). */}
      <TenureAppMetricsModal
        forestFileId={forestFileId}
        tenureAppId={metricsFor}
        open={metricsFor !== null}
        onClose={() => setMetricsFor(null)}
        onSaved={reload}
      />

      {/* Professional declaration — legacy's Prof Dec popup. */}
      <Modal
        open={profDecFor !== null}
        passiveModal
        size="md"
        className="detail-dialog"
        modalHeading="Professional declaration"
        onRequestClose={() => setProfDecFor(null)}
      >
        {profDecError ? (
          <p className="detail-tab__reason">{profDecError}</p>
        ) : !profDecs ? (
          <p className="detail-tab__reason">Loading…</p>
        ) : !profDec ? (
          <p className="detail-tab__reason">No professional declaration found.</p>
        ) : (
          <dl className="fsp-info__field-list">
            {(
              [
                [
                  'Declaration type',
                  codeDesc(profDec.declarationTypeCode, profDec.declarationTypeDesc),
                ],
                ['Declaration date', date(profDec.declarationDate)],
                ['Tenure', dash(profDec.forestFileId)],
                ['Cutting Permit ID', dash(profDecFor?.cuttingPermitId)],
                ['Cut block ID', dash(profDec.cutBlockIds)],
                ['Submission ID', dash(profDec.submissionId)],
                [
                  'Licensee',
                  dash(
                    [profDec.clientNumber, profDec.clientLocationCode].filter(Boolean).join(' '),
                  ),
                ],
                ['Name', dash(profDec.clientName)],
                ['Declarant name', dash(profDec.declarantName)],
                ['Identifier', dash(profDec.certificationReferenceId)],
                ['Designation', dash(profDec.professionalIdentifierCode)],
                ['Declarant comments', dash(profDec.declarantComments)],
              ] as [string, ReactNode][]
            ).map(([label, value]) => (
              <div
                key={label}
                className={`fsp-info__field${label === 'Declarant comments' ? ' fsp-info__field--wide' : ''}`}
              >
                <dt>{label}</dt>
                <dd>{value}</dd>
              </div>
            ))}
          </dl>
        )}
        <div className="detail-dialog__actions">
          <Button kind="primary" onClick={() => setProfDecFor(null)}>
            Close
          </Button>
        </div>
      </Modal>
    </div>
  );
};

export default TenureApplicationPanel;
