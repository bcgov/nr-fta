import { Map as MapIcon, View } from '@carbon/icons-react';
import {
  Button,
  InlineNotification,
  Table,
  TableBody,
  TableCell,
  TableContainer,
  TableHead,
  TableHeader,
  TableRow,
  Tag,
} from '@carbon/react';
import { useCallback, useEffect, useState, type FC, type ReactNode } from 'react';
import { Link } from 'react-router-dom';

import AsyncBoundary from '@/components/AsyncBoundary';
import DateField from '@/components/DateField';
import DefinitionGrid from '@/components/DefinitionGrid';
import { Modal } from '@/components/Modal';
import { useAuth } from '@/context/auth/useAuth';
import { useNotification } from '@/context/notification/useNotification';
import { mapViewUrl, openMapView } from '@/lib/externalUrls';
import {
  featureImageLinked,
  useFeatureImage,
  type FeatureImageViewer,
} from '@/pages/tenure/TenureDetail/useFeatureImage';
import { canEditHarvest } from '@/routes/access';
import {
  exportTenureAppMetrics,
  getTenureAppMetrics,
  saveTenureAppMetrics,
  type TenureAppFeature,
  type TenureAppFeatureColumns,
  type TenureAppMetrics,
} from '@/services/tenure_tenureapp_metrics';
import { formatDate } from '@/utils/formatDate';
import { parseTypedDate } from '@/utils/typedDate';

import HoldModal, { type HoldMode } from './HoldModal';

import './TenureAppMetricsModal.scss';

export interface TenureAppMetricsModalProps {
  forestFileId: string;
  /** The row's application; the dialog loads it when opened. */
  tenureAppId: number | null;
  open: boolean;
  onClose: () => void;
  /** After a save or a hold change (the decision and issued dates may have changed). */
  onSaved?: () => void;
}

interface Form {
  emailRecdDate: string;
  acceptanceDate: string;
  fnConsultStartDate: string;
  fnConsultEndDate: string;
  decisionDate: string;
  issuanceDate: string;
}

const initial = (m: TenureAppMetrics): Form => ({
  emailRecdDate: m.emailRecdDate ?? '',
  acceptanceDate: m.acceptanceDate ?? '',
  fnConsultStartDate: m.fnConsultStartDate ?? '',
  fnConsultEndDate: m.fnConsultEndDate ?? '',
  decisionDate: m.decisionDate ?? '',
  issuanceDate: m.issuanceDate ?? '',
});

const DATE_FIELDS: [keyof Form, string][] = [
  ['emailRecdDate', "Email rec'd date"],
  ['acceptanceDate', 'Email acceptance date'],
  ['fnConsultStartDate', 'FN consult start'],
  ['fnConsultEndDate', 'FN consult completion'],
  ['decisionDate', 'Decision date'],
  ['issuanceDate', 'Issued date'],
];

const orNull = (v: string) => (v.trim() === '' ? null : v.trim());
const dash = (v: string | number | null | undefined) =>
  v === null || v === undefined || v === '' ? '—' : String(v);
const date = (v: string | null | undefined) => (v ? formatDate(v) : '—');
const badDate = (v: string) => v.trim() !== '' && parseTypedDate(v) === null;

/** One column of Submission details: shown when the package says so for the file type. */
interface FeatureColumn {
  header: string;
  shown: (c: TenureAppFeatureColumns) => boolean;
  cell: (f: TenureAppFeature, forestFileId: string, image: FeatureImageViewer) => ReactNode;
}

const FEATURE_COLUMNS: FeatureColumn[] = [
  { header: 'Application ID', shown: () => true, cell: (f) => dash(f.tenureAppId) },
  { header: 'Description', shown: () => true, cell: (f) => dash(f.description) },
  { header: 'Purpose', shown: () => true, cell: (f) => dash(f.purposeDesc) },
  { header: 'Amend ID', shown: (c) => c.amendmentId, cell: (f) => dash(f.amendmentId) },
  { header: 'Location', shown: (c) => c.location, cell: (f) => dash(f.referenceName) },
  {
    header: 'CP/HVA ID',
    shown: (c) => c.cuttingPermit,
    // Legacy linked it to the cutting permit (FTA902).
    cell: (f, forestFileId) =>
      f.cuttingPermitId ? (
        <Link
          to={`/harvesting-authority/${encodeURIComponent(
            f.cuttingPermitId,
          )}?forestFileId=${encodeURIComponent(f.ownedByFile ?? forestFileId)}`}
        >
          {f.cuttingPermitId}
        </Link>
      ) : (
        '—'
      ),
  },
  { header: 'Mark', shown: (c) => c.mark, cell: (f) => dash(f.mark) },
  { header: 'Cut block', shown: (c) => c.cutBlock, cell: (f) => dash(f.cutBlockId) },
  { header: 'Feature type', shown: () => true, cell: (f) => dash(f.featureDesc) },
  { header: 'Chart ID', shown: (c) => c.chartArea, cell: (f) => dash(f.chartAreaId) },
  { header: '', shown: (c) => c.mapBlock, cell: (f) => dash(f.mapBlockId) },
  { header: 'PofC', shown: (c) => c.pointOfCommencement, cell: (f) => dash(f.pointOfCommencement) },
  { header: 'Chart volume (m³)', shown: (c) => c.chartVolume, cell: (f) => dash(f.chartVolume) },
  { header: 'Length (km)', shown: (c) => c.lengthKm, cell: (f) => dash(f.objectLength) },
  { header: 'Area (ha)', shown: (c) => c.area, cell: (f) => dash(f.objectArea) },
  { header: 'Cruise volume (m³)', shown: (c) => c.volume, cell: (f) => dash(f.volume) },
  { header: 'Length (km)', shown: (c) => c.length, cell: (f) => dash(f.objectLength) },
  { header: 'Start station (km)', shown: (c) => c.length, cell: (f) => dash(f.startStation) },
  { header: 'End station (km)', shown: (c) => c.length, cell: (f) => dash(f.endStation) },
  {
    header: 'Feature image',
    shown: () => true,
    // Legacy's "Y" link to FTA305: a PDF is downloaded, a JPG shown with its header.
    cell: (f, _forestFileId, image) =>
      featureImageLinked(f.exhibitAImage, f.exhibitAMimeType) &&
      f.mapFeatureId !== null &&
      image.mayView ? (
        <Button
          kind="ghost"
          size="sm"
          renderIcon={View}
          disabled={image.downloading}
          onClick={() => {
            if (f.mapFeatureId !== null) image.view(f.mapFeatureId, f.exhibitAMimeType);
          }}
        >
          View
        </Button>
      ) : f.exhibitAImage ? (
        'Yes'
      ) : (
        'No'
      ),
  },
  {
    header: 'Map view',
    shown: () => true,
    // Legacy's per-feature Map View button: MapView zoomed to the feature's extent.
    cell: (f) => {
      const url = mapViewUrl(f);
      return (
        <Button
          kind="ghost"
          size="sm"
          renderIcon={MapIcon}
          disabled={url === null}
          onClick={() => {
            if (url) openMapView(url);
          }}
        >
          Map view
        </Button>
      );
    },
  },
];

/**
 * A tenure application's details and metrics — legacy FTA952 (Tenure Application Detail), which
 * legacy's Tenure Application List opened from each row's Details/Metrics button:
 *
 * - Application hold metrics: the latest hold, the number of holds, and Place on hold, Edit
 *   current hold (with Delete hold) and End hold (FTA953, {@link HoldModal});
 * - Application processing metrics: the e-mail received, acceptance and First Nations
 *   consultation dates, the decision and issued dates (editable once set), Wildfire salvage CP,
 *   Save and Export, and the day totals;
 * - Submission details: the application's map features, each with its feature image (FTA305:
 *   a JPG shown, a PDF downloaded; not Range HQ, as legacy's FPB) and Map view (MapView zoomed
 *   to the feature; disabled when the environment has no MapView URL).
 *
 * Every role that reads the tenure application tab may open it; FTA_ADMIN and the two harvest
 * roles may change it (legacy's Feature Admin, Senior Admin and Admin Staff). The server checks
 * the fields and the buttons again.
 */
const TenureAppMetricsModal: FC<TenureAppMetricsModalProps> = ({
  forestFileId,
  tenureAppId,
  open,
  onClose,
  onSaved,
}) => {
  const { user } = useAuth();
  const canEdit = canEditHarvest(user);
  const { display } = useNotification();

  const [data, setData] = useState<TenureAppMetrics | null>(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | undefined>();
  const [form, setForm] = useState<Form | null>(null);
  const [saving, setSaving] = useState(false);
  const [exporting, setExporting] = useState(false);
  const [holdMode, setHoldMode] = useState<HoldMode | null>(null);
  const featureImage = useFeatureImage(forestFileId);

  const show = useCallback((m: TenureAppMetrics) => {
    setData(m);
    setForm(initial(m));
  }, []);

  const load = useCallback(() => {
    if (tenureAppId === null) return () => undefined;
    let cancelled = false;
    setLoading(true);
    setError(undefined);
    getTenureAppMetrics(forestFileId, tenureAppId)
      .then((m) => {
        if (!cancelled) show(m);
      })
      .catch((err: unknown) => {
        if (!cancelled) setError(err instanceof Error ? err.message : 'Request failed');
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, [forestFileId, tenureAppId, show]);

  useEffect(() => {
    if (!open) return undefined;
    setData(null);
    setForm(null);
    setHoldMode(null);
    return load();
  }, [open, load]);

  const changed = (m: TenureAppMetrics) => {
    show(m);
    onSaved?.();
  };

  const set = (key: keyof Form, value: string) => setForm((f) => (f ? { ...f, [key]: value } : f));

  const save = async () => {
    if (!form || tenureAppId === null) return;
    setSaving(true);
    try {
      const updated = await saveTenureAppMetrics(forestFileId, tenureAppId, {
        emailRecdDate: orNull(form.emailRecdDate),
        acceptanceDate: orNull(form.acceptanceDate),
        fnConsultStartDate: orNull(form.fnConsultStartDate),
        fnConsultEndDate: orNull(form.fnConsultEndDate),
        decisionDate: orNull(form.decisionDate),
        issuanceDate: orNull(form.issuanceDate),
      });
      display({ kind: 'success', title: 'Save successful.', timeout: 7000 });
      changed(updated);
    } catch (err) {
      display({
        kind: 'error',
        title: 'Could not save the application metrics.',
        subtitle: err instanceof Error ? err.message : 'Request failed',
        timeout: 10000,
      });
    } finally {
      setSaving(false);
    }
  };

  const runExport = async () => {
    if (tenureAppId === null) return;
    setExporting(true);
    try {
      await exportTenureAppMetrics(forestFileId, tenureAppId);
    } catch (err) {
      display({
        kind: 'error',
        title: 'Could not export the application metrics.',
        subtitle: err instanceof Error ? err.message : 'Request failed',
        timeout: 10000,
      });
    } finally {
      setExporting(false);
    }
  };

  const close = () => {
    if (!saving) onClose();
  };

  const busy = saving || exporting;

  const holds = (m: TenureAppMetrics) => {
    const h = m.latestHold;
    return (
      <section className="tenureapp-metrics__section">
        <h3 className="tenureapp-metrics__heading">
          Application hold metrics
          {m.onHold && (
            <Tag type="red" size="sm">
              On hold
            </Tag>
          )}
        </h3>
        <p className="tenureapp-metrics__note">
          Do not use the application hold metrics for the FN consult period. Use the FN consult
          dates below instead.
        </p>
        <DefinitionGrid
          items={[
            { label: 'Number of holds for this application', value: dash(m.numberOfHolds) },
            { label: '# of days on latest hold', value: dash(m.daysOnLatestHold) },
            { label: 'Latest hold reason', value: dash(h?.reasonDesc) },
            { label: 'Latest hold started', value: date(h?.startDate) },
            { label: 'Latest hold ended', value: date(h?.endDate) },
            { label: 'Latest hold notes', value: dash(h?.notes), wide: true },
          ]}
        />
        {canEdit && (
          <div className="tenureapp-metrics__buttons">
            <Button
              kind="tertiary"
              size="md"
              disabled={busy || !m.actions.placeOnHold}
              onClick={() => setHoldMode('place')}
            >
              Place on hold
            </Button>
            <Button
              kind="tertiary"
              size="md"
              disabled={busy || !m.actions.editHold}
              onClick={() => setHoldMode('edit')}
            >
              Edit current hold
            </Button>
            <Button
              kind="tertiary"
              size="md"
              disabled={busy || !m.actions.endHold}
              onClick={() => setHoldMode('end')}
            >
              End hold
            </Button>
          </div>
        )}
      </section>
    );
  };

  const editable = (m: TenureAppMetrics, key: keyof Form) =>
    canEdit &&
    (key === 'decisionDate'
      ? m.actions.decisionDateEditable
      : key === 'issuanceDate'
        ? m.actions.issuanceDateEditable
        : true);

  const processing = (m: TenureAppMetrics, f: Form) => (
    <section className="tenureapp-metrics__section">
      <h3 className="tenureapp-metrics__heading">Application processing metrics</h3>
      <div className="tenureapp-metrics__dates">
        <div>
          <span className="cds--label">Spatial submission date</span>
          <p>{date(m.submissionDate)}</p>
        </div>
        {DATE_FIELDS.map(([key, label]) =>
          editable(m, key) ? (
            <DateField
              key={key}
              id={`tenureapp-metrics-${key}`}
              labelText={label}
              value={f[key]}
              disabled={busy}
              invalidText={badDate(f[key]) ? 'Enter a date as yyyy-mm-dd.' : undefined}
              onChange={(v) => set(key, v)}
            />
          ) : (
            <div key={key}>
              <span className="cds--label">{label}</span>
              <p>{date(m[key])}</p>
            </div>
          ),
        )}
        <div>
          <span className="cds--label">Wildfire salvage CP</span>
          <p>{m.wildfireSalvage ? 'Yes' : 'No'}</p>
        </div>
      </div>
      <DefinitionGrid
        items={[
          { label: 'Total # of days in processing', value: dash(m.daysInProcess) },
          { label: 'Total # of days on hold', value: dash(m.totalDaysOnHold) },
          { label: 'Total # net days', value: dash(m.netDays) },
        ]}
      />
      <p className="tenureapp-metrics__note">
        The FN consult period is included in the hold period calculations. Days are calendar days,
        not business days.
      </p>
    </section>
  );

  const features = (m: TenureAppMetrics) => {
    const cols = FEATURE_COLUMNS.filter((c) => c.shown(m.columns));
    return (
      <section className="tenureapp-metrics__section">
        <h3 className="tenureapp-metrics__heading">Submission details</h3>
        <div className="bordered-table">
          <TableContainer>
            <Table size="sm" useZebraStyles>
              <TableHead>
                <TableRow>
                  {cols.map((c, i) => (
                    <TableHeader key={i}>
                      {c.header || (m.columns.blockHeaderName ?? 'Block')}
                    </TableHeader>
                  ))}
                </TableRow>
              </TableHead>
              <TableBody>
                {m.features.length === 0 ? (
                  <TableRow>
                    <TableCell colSpan={cols.length} className="fsp-info__empty-cell">
                      No records found
                    </TableCell>
                  </TableRow>
                ) : (
                  m.features.map((f, r) => (
                    <TableRow key={`${f.mapFeatureId ?? 'x'}-${r}`}>
                      {cols.map((c, i) => (
                        <TableCell key={i}>{c.cell(f, forestFileId, featureImage)}</TableCell>
                      ))}
                    </TableRow>
                  ))
                )}
              </TableBody>
            </Table>
          </TableContainer>
        </div>
      </section>
    );
  };

  const invalid = form !== null && DATE_FIELDS.some(([key]) => badDate(form[key]));

  return (
    <>
      <Modal
        open={open && holdMode === null && !featureImage.showing}
        passiveModal
        size="lg"
        className="detail-dialog"
        modalHeading={`Application ${tenureAppId ?? ''} — details and metrics`}
        onRequestClose={close}
        preventCloseOnClickOutside
      >
        <AsyncBoundary
          loading={loading}
          error={error}
          onRetry={load}
          loadingText="Loading the application…"
        >
          {data && form && (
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
              {holds(data)}
              {processing(data, form)}
              {features(data)}
            </>
          )}
        </AsyncBoundary>
        <div className="detail-dialog__actions">
          <Button
            kind="tertiary"
            disabled={!data || busy || !data.actions.export}
            onClick={() => void runExport()}
          >
            {exporting ? 'Exporting…' : 'Export'}
          </Button>
          <Button kind={canEdit ? 'tertiary' : 'primary'} disabled={saving} onClick={close}>
            {canEdit ? 'Cancel' : 'Close'}
          </Button>
          {canEdit && (
            <Button kind="primary" disabled={!data || busy || invalid} onClick={() => void save()}>
              {saving ? 'Saving…' : 'Save'}
            </Button>
          )}
        </div>
      </Modal>

      {/* Feature image — legacy FTA305, for a JPG image; this dialog steps aside meanwhile. */}
      {featureImage.dialog}

      {data && tenureAppId !== null && holdMode !== null && (
        <HoldModal
          forestFileId={forestFileId}
          tenureAppId={tenureAppId}
          mode={holdMode}
          hold={holdMode === 'place' ? null : data.latestHold}
          reasons={data.holdReasons}
          open={open && holdMode !== null}
          onClose={() => setHoldMode(null)}
          onDone={changed}
        />
      )}
    </>
  );
};

export default TenureAppMetricsModal;
