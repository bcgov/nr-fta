import { Button, Select, SelectItem, Stack, TextArea } from '@carbon/react';
import { useEffect, useState, type FC } from 'react';

import ConfirmationModal from '@/components/ConfirmationModal';
import DateField from '@/components/DateField';
import { Modal } from '@/components/Modal';
import { useNotification } from '@/context/notification/useNotification';
import type { CodeOption } from '@/services/codeLists';
import {
  deleteTenureAppHold,
  endTenureAppHold,
  placeTenureAppOnHold,
  updateTenureAppHold,
  type TenureAppHold,
  type TenureAppHoldInput,
  type TenureAppMetrics,
} from '@/services/tenure_tenureapp_metrics';

/** FTA953's three uses: Place on Hold, Edit Current Hold, End Hold. */
export type HoldMode = 'place' | 'edit' | 'end';

const HEADINGS: Record<HoldMode, string> = {
  place: 'Place application on hold',
  edit: 'Edit hold',
  end: 'End application hold',
};

/** APPLICATION_HOLD_NOTES VARCHAR2(200); legacy's holdNotesLength. */
const MAX_NOTES = 200;

interface Form {
  startDate: string;
  endDate: string;
  reasonCode: string;
  notes: string;
}

const initial = (mode: HoldMode, hold: TenureAppHold | null): Form =>
  mode === 'place' || !hold
    ? { startDate: '', endDate: '', reasonCode: '', notes: '' }
    : {
        startDate: hold.startDate ?? '',
        endDate: hold.endDate ?? '',
        reasonCode: hold.reasonCode ?? '',
        notes: hold.notes ?? '',
      };

const orNull = (v: string) => (v.trim() === '' ? null : v.trim());

interface HoldModalProps {
  forestFileId: string;
  tenureAppId: number;
  mode: HoldMode;
  /** The latest hold (edit, end); null to place a new one. */
  hold: TenureAppHold | null;
  reasons: CodeOption[];
  open: boolean;
  onClose: () => void;
  /** After a change: the screen as the server read it again. */
  onDone: (metrics: TenureAppMetrics) => void;
}

/**
 * Legacy FTA953 (Application Hold). Place on Hold asks for the start date, reason and notes;
 * Edit Current Hold the same, plus the end date when the hold has ended, and offers Delete Hold;
 * End Hold adds the end date. The server checks the fields as legacy's form did and the package
 * refuses a hold that overlaps another.
 */
const HoldModal: FC<HoldModalProps> = ({
  forestFileId,
  tenureAppId,
  mode,
  hold,
  reasons,
  open,
  onClose,
  onDone,
}) => {
  const { display } = useNotification();
  const [form, setForm] = useState<Form>(() => initial(mode, hold));
  const [saving, setSaving] = useState(false);
  const [confirmDelete, setConfirmDelete] = useState(false);

  useEffect(() => {
    if (open) setForm(initial(mode, hold));
  }, [open, mode, hold]);

  const set = (key: keyof Form, value: string) => setForm((f) => ({ ...f, [key]: value }));

  // Edit shows the end date only for a hold that has ended (legacy's EditCurrentHold).
  const showEnd = mode === 'end' || (mode === 'edit' && !!hold?.endDate);

  const input = (): TenureAppHoldInput => ({
    startDate: orNull(form.startDate),
    endDate: showEnd ? orNull(form.endDate) : null,
    reasonCode: orNull(form.reasonCode),
    notes: orNull(form.notes),
    revisionCount: hold?.revisionCount ?? null,
  });

  const run = async (call: () => Promise<TenureAppMetrics>, failure: string) => {
    setSaving(true);
    try {
      const updated = await call();
      display({ kind: 'success', title: 'Save successful.', timeout: 7000 });
      onDone(updated);
      onClose();
    } catch (err) {
      display({
        kind: 'error',
        title: failure,
        subtitle: err instanceof Error ? err.message : 'Request failed',
        timeout: 10000,
      });
    } finally {
      setSaving(false);
    }
  };

  const submit = () => {
    if (mode === 'place') {
      void run(
        () => placeTenureAppOnHold(forestFileId, tenureAppId, input()),
        'Could not place the application on hold.',
      );
    } else if (hold && mode === 'edit') {
      void run(
        () => updateTenureAppHold(forestFileId, tenureAppId, hold.holdId, input()),
        'Could not save the hold.',
      );
    } else if (hold) {
      void run(
        () => endTenureAppHold(forestFileId, tenureAppId, hold.holdId, input()),
        'Could not end the hold.',
      );
    }
  };

  const close = () => {
    if (!saving) onClose();
  };

  const primaryLabel = mode === 'place' ? 'Place on hold' : mode === 'edit' ? 'Save' : 'End hold';

  return (
    <>
      <Modal
        open={open && !confirmDelete}
        passiveModal
        size="sm"
        className="detail-dialog"
        modalHeading={HEADINGS[mode]}
        onRequestClose={close}
        preventCloseOnClickOutside
      >
        <Stack gap={5}>
          <div className="detail-dialog__pair">
            <DateField
              id="tenureapp-hold-start"
              labelText="Hold start date"
              value={form.startDate}
              disabled={saving}
              onChange={(v) => set('startDate', v)}
            />
            {showEnd && (
              <DateField
                id="tenureapp-hold-end"
                labelText="Hold end date"
                value={form.endDate}
                disabled={saving}
                onChange={(v) => set('endDate', v)}
              />
            )}
          </div>
          <Select
            id="tenureapp-hold-reason"
            labelText="Hold reason"
            value={form.reasonCode}
            disabled={saving}
            onChange={(e) => set('reasonCode', e.target.value)}
          >
            <SelectItem value="" text="" />
            {form.reasonCode && !reasons.some((r) => r.code === form.reasonCode) && (
              <SelectItem value={form.reasonCode} text={hold?.reasonDesc ?? form.reasonCode} />
            )}
            {reasons.map((r) => (
              <SelectItem key={r.code} value={r.code} text={r.description} />
            ))}
          </Select>
          <TextArea
            id="tenureapp-hold-notes"
            labelText="Hold notes"
            rows={4}
            maxCount={MAX_NOTES}
            enableCounter
            value={form.notes}
            disabled={saving}
            onChange={(e) => set('notes', e.target.value)}
          />
        </Stack>
        <div className="detail-dialog__actions">
          {mode === 'edit' && hold && (
            <Button
              kind="danger--tertiary"
              disabled={saving}
              onClick={() => setConfirmDelete(true)}
            >
              Delete hold
            </Button>
          )}
          <Button kind="tertiary" disabled={saving} onClick={close}>
            Cancel
          </Button>
          <Button kind="primary" disabled={saving} onClick={submit}>
            {saving ? 'Saving…' : primaryLabel}
          </Button>
        </div>
      </Modal>

      <ConfirmationModal
        open={open && confirmDelete}
        onClose={() => setConfirmDelete(false)}
        heading="Delete hold"
        confirmLabel="Delete"
        danger
        errorTitle="Could not delete the hold."
        onConfirm={async () => {
          if (!hold) return;
          const updated = await deleteTenureAppHold(
            forestFileId,
            tenureAppId,
            hold.holdId,
            hold.revisionCount,
          );
          display({ kind: 'success', title: 'Save successful.', timeout: 7000 });
          setConfirmDelete(false);
          onDone(updated);
          onClose();
        }}
      >
        <p>Delete the hold that started {hold?.startDate ?? ''}?</p>
      </ConfirmationModal>
    </>
  );
};

export default HoldModal;
