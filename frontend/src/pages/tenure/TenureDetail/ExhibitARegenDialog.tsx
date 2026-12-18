import { Button, InlineLoading, Select, SelectItem, Stack } from '@carbon/react';
import { useEffect, useState, type FC } from 'react';

import { Modal } from '@/components/Modal';
import { useNotification } from '@/context/notification/useNotification';
import {
  getTenureAppExhibitARegenOptions,
  regenerateTenureAppExhibitA,
  type TenureAppExhibitARegenOptions,
} from '@/services/tenure_tenureapp';

interface Props {
  forestFileId: string;
  /** The application whose Exhibit A is redrawn; null when closed. */
  tenureAppId: number | null;
  onClose: () => void;
  /** After the regeneration was queued (the row then shows it in progress). */
  onRequested: () => void;
}

interface Choice {
  mapSize: string;
  orientation: string;
  scale: string;
}

/**
 * Regenerate Exhibit A — legacy FTA306: the map size, orientation and scale
 * to draw the application at (legacy's code lists, defaulting to ANSI A,
 * portrait, 1:20000). The server checks the application (FTA306's clearance,
 * conflict and spatial checks), marks it in progress and redraws the
 * Exhibit A and each feature's map in the background.
 */
const ExhibitARegenDialog: FC<Props> = ({ forestFileId, tenureAppId, onClose, onRequested }) => {
  const { display } = useNotification();
  const [options, setOptions] = useState<TenureAppExhibitARegenOptions | null>(null);
  const [choice, setChoice] = useState<Choice | null>(null);
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    if (tenureAppId === null) return;
    let live = true;
    getTenureAppExhibitARegenOptions(forestFileId, tenureAppId)
      .then((o) => {
        if (!live) return;
        setOptions(o);
        setChoice({
          mapSize: o.defaultMapSize,
          orientation: o.defaultOrientation,
          scale: o.defaultScale,
        });
      })
      .catch((err: unknown) => {
        if (!live) return;
        display({
          kind: 'error',
          title: 'Could not load the Exhibit A options.',
          subtitle: err instanceof Error ? err.message : 'Request failed',
          timeout: 0,
        });
      });
    return () => {
      live = false;
    };
  }, [forestFileId, tenureAppId, display]);

  const close = () => {
    if (saving) return;
    setOptions(null);
    setChoice(null);
    onClose();
  };

  const submit = async () => {
    if (tenureAppId === null || !choice) return;
    setSaving(true);
    try {
      const res = await regenerateTenureAppExhibitA(forestFileId, tenureAppId, choice);
      display({
        kind: 'success',
        title: `Exhibit A regeneration requested for application ${tenureAppId}.`,
        subtitle: res.message,
        timeout: 7000,
      });
      setOptions(null);
      setChoice(null);
      onRequested();
    } catch (err) {
      display({
        kind: 'error',
        title: 'Could not regenerate the Exhibit A.',
        subtitle: err instanceof Error ? err.message : 'Request failed',
        timeout: 0,
      });
    } finally {
      setSaving(false);
    }
  };

  const select = (
    field: keyof Choice,
    label: string,
    list: TenureAppExhibitARegenOptions['mapSizes'],
  ) => (
    <Select
      id={`exhibit-a-regen-${field}`}
      labelText={label}
      value={choice?.[field] ?? ''}
      disabled={saving}
      onChange={(e) => setChoice((c) => (c ? { ...c, [field]: e.target.value } : c))}
    >
      {list.map((o) => (
        <SelectItem key={o.code} value={o.code} text={o.description} />
      ))}
    </Select>
  );

  return (
    <Modal
      open={tenureAppId !== null}
      passiveModal
      size="sm"
      className="detail-dialog"
      modalHeading="Regenerate Exhibit A"
      onRequestClose={close}
      preventCloseOnClickOutside
    >
      <Stack gap={5}>
        <p className="detail-dialog__subtitle">
          Redraws the Exhibit A of application {tenureAppId} at the size, orientation and scale you
          choose.
        </p>
        {options && choice ? (
          <>
            {select('mapSize', 'Map Size', options.mapSizes)}
            {select('orientation', 'Orientation', options.orientations)}
            {select('scale', 'Scale', options.scales)}
          </>
        ) : (
          <InlineLoading description="Loading…" />
        )}
      </Stack>
      <div className="detail-dialog__actions">
        <Button kind="tertiary" disabled={saving} onClick={close}>
          Cancel
        </Button>
        <Button kind="primary" disabled={saving || !choice} onClick={() => void submit()}>
          {saving ? 'Requesting…' : 'Regenerate'}
        </Button>
      </div>
    </Modal>
  );
};

export default ExhibitARegenDialog;
