import { useState, type ReactNode } from 'react';

import { useAuth } from '@/context/auth/useAuth';
import { useNotification } from '@/context/notification/useNotification';
import { downloadBlob } from '@/lib/downloadBlob';
import { effectiveRole } from '@/routes/access';
import { getMapFeatureImageFile } from '@/services/tenure_tenureapp';

import ExhibitADialog from './ExhibitADialog';

/** Whether legacy linked a feature's image: one is stored, of type PDF or JPG. */
export const featureImageLinked = (hasImage: boolean, mimeType: string | null | undefined) =>
  hasImage && (mimeType === 'PDF' || mimeType === 'JPG');

export interface FeatureImageViewer {
  /** Legacy FTA305's row is FTA304's: every profile but Forest Practices Branch (Range HQ). */
  mayView: boolean;
  /** Opens a feature's image: a JPG in FTA305's dialog, a PDF downloaded (legacy's link). */
  view: (mapFeatureId: number, mimeType: string | null) => void;
  /** A PDF download in progress. */
  downloading: boolean;
  /** The JPG dialog is open (a host dialog may step aside for it). */
  showing: boolean;
  /** The dialog, to render in the host. */
  dialog: ReactNode;
}

/**
 * A map feature's image — legacy FTA305 "Feature Image", the "Y" link of a feature on FTA952
 * (Details/Metrics' Submission details) and FTA905 (a cut block's amendments).
 */
export function useFeatureImage(forestFileId: string): FeatureImageViewer {
  const { user } = useAuth();
  const { display } = useNotification();
  const [showing, setShowing] = useState<number | null>(null);
  const [downloading, setDownloading] = useState(false);

  const view = (mapFeatureId: number, mimeType: string | null) => {
    if (mimeType === 'JPG') {
      setShowing(mapFeatureId);
      return;
    }
    setDownloading(true);
    getMapFeatureImageFile(forestFileId, mapFeatureId)
      .then((doc) => downloadBlob(doc.blob, doc.fileName))
      .catch((err: unknown) =>
        display({
          kind: 'error',
          title: 'Could not download the feature image.',
          subtitle: err instanceof Error ? err.message : 'Request failed',
          timeout: 10000,
        }),
      )
      .finally(() => setDownloading(false));
  };

  return {
    mayView: effectiveRole(user) !== 'FTA_RANGE_HEADQUARTERS_ADMIN',
    view,
    downloading,
    showing: showing !== null,
    dialog: (
      <ExhibitADialog
        forestFileId={forestFileId}
        mapFeatureId={showing}
        onClose={() => setShowing(null)}
      />
    ),
  };
}
