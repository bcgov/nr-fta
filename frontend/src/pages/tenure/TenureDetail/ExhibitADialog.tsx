import { Button } from '@carbon/react';
import { useEffect, useState, type FC, type ReactNode } from 'react';

import { Modal } from '@/components/Modal';
import {
  getMapFeatureImage,
  getMapFeatureImageFile,
  getTenureAppExhibitA,
  getTenureAppExhibitAImage,
  type MapFeatureImage,
  type TenureAppExhibitA,
} from '@/services/tenure_tenureapp';

const dash = (v: string | null | undefined) =>
  v === null || v === undefined || v === '' ? '—' : v;

interface Props {
  forestFileId: string;
  /** The application whose Exhibit A is shown (FTA304); null when closed. */
  tenureAppId?: number | null;
  /** Or the map feature whose image is shown (FTA305); null when closed. */
  mapFeatureId?: number | null;
  onClose: () => void;
}

interface Loaded {
  fields: [string, ReactNode][];
  imageUrl: string | null;
}

/** The fields FTA304 and FTA305 share, in legacy's order, after the screen's own. */
const shared = (h: TenureAppExhibitA | MapFeatureImage): [string, ReactNode][] => [
  ['File type', dash(h.fileType)],
  ['Submission date', dash(h.submissionDate)],
  ['Submission area', dash(h.submissionArea)],
  ['Submitted to', dash(h.submittedTo)],
  ['Scale', dash(h.imageScale)],
  ['Revised by', dash(h.revisedBy)],
  ['Datum', dash(h.datum)],
  ['Revision date', dash(h.revisedDate)],
  ['UTM zone', dash(h.utmZone)],
  ['Cascades', dash(h.cascadeSplitCode)],
  ['Description', dash(h.description)],
  ['BCGS reference maps', dash(h.bcgsMapSheetReferences)],
];

/** FTA305's feature identification, which it showed by feature type. */
const featureFields = (h: MapFeatureImage): [string, ReactNode][] => {
  switch (h.featureTypeCode) {
    case 'CH':
      return [
        ['Chart area', dash(h.chartAreaId)],
        ['Chart block', dash(h.mapBlockId)],
      ];
    case 'CP':
      return [['CP', dash(h.cuttingPermitId)]];
    case 'CB':
      return [
        ...(h.hideCuttingPermit ? [] : [['CP', dash(h.cuttingPermitId)] as [string, ReactNode]]),
        ['Cut block', dash(h.cutBlockId)],
      ];
    case 'TL':
    case 'TLE':
      return [['TL block', dash(h.mapBlockId)]];
    case 'RT':
      return [['Permit block', dash(h.mapBlockId)]];
    default:
      return [];
  }
};

const wide = new Set(['Description', 'BCGS reference maps']);

/**
 * A stored JPG image with legacy's header above it (a PDF one is downloaded instead):
 *
 * - legacy FTA304 "Exhibit A - Tenure Map", an application's Exhibit A (`tenureAppId`);
 * - legacy FTA305 "Feature Image", one map feature's image (`mapFeatureId`) — FTA304's fields
 *   plus the feature's chart, cutting permit, cut block or block.
 */
const ExhibitADialog: FC<Props> = ({
  forestFileId,
  tenureAppId = null,
  mapFeatureId = null,
  onClose,
}) => {
  const [loaded, setLoaded] = useState<Loaded | null>(null);
  const [error, setError] = useState<string | null>(null);
  const feature = mapFeatureId !== null;
  const open = feature || tenureAppId !== null;

  useEffect(() => {
    let request: Promise<[[string, ReactNode][], { blob: Blob } | null]>;
    if (mapFeatureId !== null) {
      request = Promise.all([
        getMapFeatureImage(forestFileId, mapFeatureId),
        getMapFeatureImageFile(forestFileId, mapFeatureId).catch(() => null),
      ]).then(([h, image]) => [
        [
          ['File', dash(h.forestFileId)],
          ['Submitted by', dash(h.clientName)],
          ...featureFields(h),
          ...shared(h),
        ],
        image,
      ]);
    } else if (tenureAppId !== null) {
      request = Promise.all([
        getTenureAppExhibitA(forestFileId, tenureAppId),
        getTenureAppExhibitAImage(forestFileId, tenureAppId).catch(() => null),
      ]).then(([h, image]) => [
        [['File', dash(h.forestFileId)], ['Submitted by', dash(h.clientName)], ...shared(h)],
        image,
      ]);
    } else {
      return undefined;
    }
    let cancelled = false;
    let url: string | null = null;
    setLoaded(null);
    setError(null);
    request
      .then(([fields, image]) => {
        if (cancelled) return;
        url = image ? URL.createObjectURL(image.blob) : null;
        setLoaded({ fields, imageUrl: url });
      })
      .catch((err: unknown) => {
        if (!cancelled) setError(err instanceof Error ? err.message : 'Request failed');
      });
    return () => {
      cancelled = true;
      if (url) URL.revokeObjectURL(url);
    };
  }, [forestFileId, tenureAppId, mapFeatureId]);

  return (
    <Modal
      open={open}
      passiveModal
      size="lg"
      className="detail-dialog"
      modalHeading={feature ? 'Feature image' : 'Exhibit A - Tenure map'}
      onRequestClose={onClose}
    >
      {error ? (
        <p className="detail-tab__reason">{error}</p>
      ) : !loaded ? (
        <p className="detail-tab__reason">Loading…</p>
      ) : (
        <>
          <dl className="fsp-info__field-list">
            {loaded.fields.map(([label, value]) => (
              <div
                key={label}
                className={`fsp-info__field${wide.has(label) ? ' fsp-info__field--wide' : ''}`}
              >
                <dt>{label}</dt>
                <dd>{value}</dd>
              </div>
            ))}
          </dl>
          {loaded.imageUrl ? (
            <img
              src={loaded.imageUrl}
              alt={
                feature
                  ? `Image of map feature ${mapFeatureId}`
                  : `Exhibit A of application ${tenureAppId}`
              }
              style={{ maxWidth: '100%', marginTop: '1rem' }}
            />
          ) : (
            <p className="detail-tab__reason">
              {feature
                ? 'No image is stored for this map feature.'
                : 'No Exhibit A image is stored for this application.'}
            </p>
          )}
        </>
      )}
      <div className="detail-dialog__actions">
        <Button kind="primary" onClick={onClose}>
          Close
        </Button>
      </div>
    </Modal>
  );
};

export default ExhibitADialog;
