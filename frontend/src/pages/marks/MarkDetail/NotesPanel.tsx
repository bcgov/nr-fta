import { Add, AddComment, Edit } from '@carbon/icons-react';
import {
  Button,
  Stack,
  Table,
  TableBody,
  TableCell,
  TableContainer,
  TableHead,
  TableHeader,
  TableRow,
  TextArea,
} from '@carbon/react';
import { useState, type FC } from 'react';

import { EmptyState } from '@/components/EmptyState/EmptyState';
import { Modal } from '@/components/Modal';
import UserName from '@/components/UserName';
import { useNotification } from '@/context/notification/useNotification';
import type { MarkNote } from '@/services/mark_detail';
import { addMarkNote, MARK_NOTE_MAX_LENGTH, updateMarkNote } from '@/services/mark_write';
import { formatDate } from '@/utils/formatDate';

/**
 * "Apr 10, 2021 2:05 PM" — the legacy screen shows the time as well as the
 * date (`YYYY-MM-DD HH12:MI AM`), since several notes can land on one day.
 */
const formatTimestamp = (value: string | null): string => {
  if (!value) return '—';
  const m = /T(\d{2}):(\d{2})/.exec(value);
  if (!m) return formatDate(value) || value;
  const hours = Number(m[1]);
  const time = `${hours % 12 || 12}:${m[2]} ${hours < 12 ? 'AM' : 'PM'}`;
  return `${formatDate(value)} ${time}`;
};

interface Props {
  /** The detail route's id: a timber mark, or a certificate with `byCertificate`. */
  id: string;
  byCertificate: boolean;
  /** Null until the application is given a forest file — notes need one. */
  forestFileId: string | null;
  notes: MarkNote[];
  /** Whether the user's role may add notes (FTA_ADMIN and the two timber mark roles). */
  canAdd: boolean;
  /** Called after a note is saved, to re-read the mark. */
  onAdded: () => void;
}

/**
 * The Notes tab of the private-mark detail — legacy FTA970 (Forest Notes),
 * which the private-mark tab set shares with the tenure screens. Laid out as
 * the Land index, Associated clients and Amendments tabs: an empty state, or
 * the list (newest first) with an Add button above it, and a small modal to
 * add. Notes belong to the mark's forest file; as in legacy, an application
 * without a forest file cannot take a note.
 *
 * A note's author, and only its author, can change it (Update on its row). Not in
 * legacy, where notes were append-only: asked for by ministry staff.
 */
const NotesPanel: FC<Props> = ({ id, byCertificate, forestFileId, notes, canAdd, onAdded }) => {
  const { display } = useNotification();
  const [open, setOpen] = useState(false);
  /** The note being changed; null while adding one. */
  const [editing, setEditing] = useState<MarkNote | null>(null);
  const [note, setNote] = useState('');
  const [showValidation, setShowValidation] = useState(false);
  const [saving, setSaving] = useState(false);

  // Notes hang off the forest file, so an application without one can't take them.
  const allowed = canAdd && forestFileId !== null;

  const trimmed = note.trim();
  const error = !trimmed
    ? 'A note is required.'
    : trimmed.length > MARK_NOTE_MAX_LENGTH
      ? `A note can be at most ${MARK_NOTE_MAX_LENGTH} characters.`
      : null;

  const openDialog = () => {
    setEditing(null);
    setNote('');
    setShowValidation(false);
    setOpen(true);
  };

  const openEdit = (n: MarkNote) => {
    setEditing(n);
    setNote(n.note ?? '');
    setShowValidation(false);
    setOpen(true);
  };

  const closeDialog = () => {
    if (!saving) setOpen(false);
  };

  const submit = async () => {
    if (error) {
      setShowValidation(true);
      return;
    }
    setSaving(true);
    try {
      if (editing?.noteId != null && editing.revisionCount != null) {
        await updateMarkNote(id, editing.noteId, trimmed, editing.revisionCount, byCertificate);
        display({ kind: 'success', title: 'Note updated.', timeout: 5000 });
      } else {
        await addMarkNote(id, trimmed, byCertificate);
        display({ kind: 'success', title: 'Note added.', timeout: 5000 });
      }
      setOpen(false);
      onAdded();
    } catch (err) {
      display({
        kind: 'error',
        title: editing ? 'Could not update the note.' : 'Could not add the note.',
        subtitle: err instanceof Error ? err.message : 'Request failed',
        timeout: 9000,
      });
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="fsp-info__tab-panel">
      {notes.length === 0 ? (
        <EmptyState
          icon={<AddComment size={48} />}
          title="No notes for this mark"
          body="Add a note to record decisions, contacts or anything else about this mark."
          action={
            // Always shown; disabled when adding isn't allowed.
            <div className="detail-tab__empty-action">
              <Button kind="primary" renderIcon={Add} disabled={!allowed} onClick={openDialog}>
                Add note
              </Button>
            </div>
          }
        />
      ) : (
        <div>
          <header className="detail-tab__actions">
            <Button
              kind="tertiary"
              size="sm"
              renderIcon={Add}
              disabled={!allowed}
              onClick={openDialog}
            >
              Add note
            </Button>
          </header>
          <div className="bordered-table">
            <TableContainer>
              <Table size="md" useZebraStyles>
                <TableHead>
                  <TableRow>
                    <TableHeader>Date</TableHeader>
                    <TableHeader>Note</TableHeader>
                    <TableHeader>Entered By</TableHeader>
                    <TableHeader>Actions</TableHeader>
                  </TableRow>
                </TableHead>
                <TableBody>
                  {notes.map((n, i) => (
                    <TableRow key={`${n.entryTimestamp ?? 'note'}-${i}`}>
                      <TableCell className="mark-notes__when">
                        {formatTimestamp(n.entryTimestamp)}
                      </TableCell>
                      <TableCell className="mark-notes__text">{n.note || '—'}</TableCell>
                      <TableCell>
                        <UserName userId={n.entryUserid} />
                      </TableCell>
                      <TableCell>
                        {/* Only the note's author can change it. */}
                        <Button
                          kind="ghost"
                          size="sm"
                          renderIcon={Edit}
                          disabled={!n.canEdit || n.noteId == null}
                          onClick={() => openEdit(n)}
                        >
                          Update
                        </Button>
                      </TableCell>
                    </TableRow>
                  ))}
                </TableBody>
              </Table>
            </TableContainer>
          </div>
        </div>
      )}

      {/* Add dialog — the Land index dialog's shape. */}
      <Modal
        open={open}
        passiveModal
        size="sm"
        className="detail-dialog"
        modalHeading={editing ? 'Update note' : 'Add note'}
        onRequestClose={closeDialog}
        preventCloseOnClickOutside
      >
        <Stack gap={5}>
          <p className="detail-dialog__subtitle">
            {editing
              ? 'Only you can change this note, as its author.'
              : 'Notes are added to the mark\u2019s forest file. Only you can change a note you add.'}
          </p>
          <TextArea
            id="mark-note"
            labelText="Note"
            rows={6}
            value={note}
            enableCounter
            maxCount={MARK_NOTE_MAX_LENGTH}
            invalid={showValidation && !!error}
            invalidText={error ?? undefined}
            disabled={saving}
            onChange={(e) => setNote(e.target.value)}
          />
        </Stack>
        <div className="detail-dialog__actions">
          <Button kind="tertiary" disabled={saving} onClick={closeDialog}>
            Cancel
          </Button>
          <Button kind="primary" disabled={saving} onClick={() => void submit()}>
            {editing ? (saving ? 'Saving…' : 'Save') : saving ? 'Adding…' : 'Add note'}
          </Button>
        </div>
      </Modal>
    </div>
  );
};

export default NotesPanel;
