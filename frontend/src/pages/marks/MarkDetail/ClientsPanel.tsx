import { Add, UserFollow } from '@carbon/icons-react';
import {
  Button,
  DatePicker,
  DatePickerInput,
  OverflowMenu,
  OverflowMenuItem,
  Select,
  SelectItem,
  Stack,
  Table,
  TableBody,
  TableCell,
  TableContainer,
  TableHead,
  TableHeader,
  TableRow,
} from '@carbon/react';
import { useEffect, useState, type FC } from 'react';

import ClientComboBox from '@/components/ClientComboBox';
import ClientNumber from '@/components/ClientNumber';
import { EmptyState } from '@/components/EmptyState/EmptyState';
import { Modal } from '@/components/Modal';
import { useNotification } from '@/context/notification/useNotification';
import { getFileClientTypes, type CodeOption } from '@/services/codeLists';
import {
  addClient,
  deleteClient,
  updateClient,
  type MarkAssociatedClient,
} from '@/services/mark_detail';
import { formatDate } from '@/utils/formatDate';
import { parseTypedDate, TYPED_DATE_PATTERN } from '@/utils/typedDate';

const dash = (v: string | number | null | undefined) =>
  v === null || v === undefined || v === '' ? '—' : v;

/** "A - Main Licensee": the client type's code ahead of its description. */
const typeLabel = (c: MarkAssociatedClient) =>
  c.fileClientType && c.fileClientTypeDesc
    ? `${c.fileClientType} - ${c.fileClientTypeDesc}`
    : (c.fileClientType ?? c.fileClientTypeDesc);

/** yyyy-mm-dd in local time. */
const toIsoDate = (d: Date) =>
  `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;

/** FTA_513's date rules by client type: which dates a type needs, and which it must not have. */
const startRequired = (type: string) => ['A', 'B', 'C'].includes(type);
const endRequired = (type: string) => ['C', 'P'].includes(type);
const endForbidden = (type: string) => ['A', 'B'].includes(type);

interface Form {
  clientNumber: string;
  clientLocnCode: string;
  /** Text typed in the client box without picking a client. */
  clientName: string;
  fileClientType: string;
  start: string;
  end: string;
}

type Errors = Partial<Record<keyof Form, string>>;

const EMPTY: Form = {
  clientNumber: '',
  clientLocnCode: '',
  clientName: '',
  fileClientType: '',
  start: '',
  end: '',
};

/** The legacy form's and save_pmc/save_ffc's field checks; the backend repeats them. */
const validate = (f: Form, hasMainLicensee: boolean): Errors => {
  const e: Errors = {};
  if (!f.clientNumber) {
    e.clientName = f.clientName ? 'Pick a client from the list.' : 'Client is required.';
  } else if (!f.clientLocnCode) {
    e.clientLocnCode = 'Client location is required.';
  }
  if (!f.fileClientType) e.fileClientType = 'Client type is required.';
  else {
    if (!hasMainLicensee && f.fileClientType !== 'A')
      e.fileClientType = 'Add the Main Licensee (A) first.';
    if (startRequired(f.fileClientType) && !f.start)
      e.start = `Required for type ${f.fileClientType}.`;
    if (endRequired(f.fileClientType) && !f.end) e.end = `Required for type ${f.fileClientType}.`;
    if (endForbidden(f.fileClientType) && f.end) e.end = 'Must be blank for a licensee (A or B).';
    if (f.fileClientType === 'M' && f.start && !f.end)
      e.end = 'Required when a start date is given.';
  }
  if (f.end && !f.start && !e.start) e.start = 'Required when an end date is given.';
  if (f.start && f.end && f.start > f.end) e.end = 'Must be on or after the start date.';
  return e;
};

interface Props {
  /** The detail route's id: a timber mark, or a certificate with `byCertificate`. */
  id: string;
  byCertificate: boolean;
  rows: MarkAssociatedClient[];
  /**
   * Whether the user may add (the mark's `editRules.clients`) — and, as legacy's
   * Delete, remove a previous licensee (C).
   */
  canAdd: boolean;
  /** Whether the user may update a row (the mark's `editRules.clientsUpdate`). */
  canUpdate: boolean;
  /** Called after an add, update or delete, to re-read the mark. */
  onAdded: () => void;
}

/**
 * The Associated clients tab of the private-mark detail — legacy FTA513. Laid
 * out exactly as the Land index tab (nr-fsp-new's Attachments pattern): an empty
 * state, or the table with an Add button above it, and a small modal to add.
 *
 * Who may add, and when, is the backend's `editRules.clients` (FTA_513: HI, PI
 * or PA only, not B15/B16); the backend enforces it and the field rules too.
 * Each row's Update reopens the dialog on that row — `editRules.clientsUpdate`,
 * which Headquarters has at any status. As in legacy, a Main or Previous
 * Licensee (A or C) keeps its client and type; its location and dates change. Delete
 * is legacy's: only a Previous Licensee (C), and only where clients can be
 * added.
 */
const ClientsPanel: FC<Props> = ({ id, byCertificate, rows, canAdd, canUpdate, onAdded }) => {
  const { display } = useNotification();
  const [open, setOpen] = useState(false);
  const [form, setForm] = useState<Form>(EMPTY);
  const [errors, setErrors] = useState<Errors>({});
  const [saving, setSaving] = useState(false);
  const [types, setTypes] = useState<CodeOption[]>([]);
  const [typesLoading, setTypesLoading] = useState(false);
  /** The row being updated; null while adding. */
  const [editing, setEditing] = useState<MarkAssociatedClient | null>(null);
  const [pendingDelete, setPendingDelete] = useState<MarkAssociatedClient | null>(null);
  const [deleting, setDeleting] = useState(false);
  const hasMainLicensee = rows.some((r) => r.fileClientType === 'A');
  /** Legacy: a Main or Previous Licensee's client and type are fixed; its location is not. */
  const lockedLicensee = editing?.fileClientType === 'A' || editing?.fileClientType === 'C';

  useEffect(() => {
    if (!open) return;
    let cancelled = false;
    setTypesLoading(true);
    getFileClientTypes()
      .then((t) => {
        if (!cancelled) setTypes(t);
      })
      .catch(() => {
        if (!cancelled) {
          display({
            kind: 'error',
            title: 'Could not load the client types.',
            subtitle: 'Close the dialog and try again.',
            timeout: 6000,
          });
        }
      })
      .finally(() => {
        if (!cancelled) setTypesLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, [open, display]);

  const set = <K extends keyof Form>(key: K, value: Form[K]) => {
    setForm((prev) => ({ ...prev, [key]: value }));
    setErrors((prev) => {
      if (!prev[key]) return prev;
      const next = { ...prev };
      delete next[key];
      return next;
    });
  };

  const openDialog = () => {
    // The first client must be the Main Licensee, so preselect it.
    setForm({ ...EMPTY, fileClientType: hasMainLicensee ? '' : 'A' });
    setErrors({});
    setEditing(null);
    setOpen(true);
  };

  const openUpdate = (row: MarkAssociatedClient) => {
    setForm({
      clientNumber: row.clientNumber ?? '',
      clientLocnCode: row.clientLocnCode ?? '',
      clientName: row.clientName ?? '',
      fileClientType: row.fileClientType ?? '',
      start: row.licenseeStartDt ?? '',
      end: row.licenseeEndDate ?? '',
    });
    setErrors({});
    setEditing(row);
    setOpen(true);
  };

  const closeDialog = () => {
    if (!saving) setOpen(false);
  };

  const submit = async () => {
    // The Main Licensee-first rule is the add's; an updated row is already on the mark.
    const found = validate(form, hasMainLicensee || !!editing);
    if (Object.keys(found).length > 0) {
      setErrors(found);
      return;
    }
    setSaving(true);
    const request = {
      clientNumber: form.clientNumber,
      clientLocnCode: form.clientLocnCode,
      fileClientType: form.fileClientType,
      licenseeStartDate: form.start || null,
      licenseeEndDate: form.end || null,
    };
    try {
      const { note } =
        editing?.forClientLinkSkey != null
          ? await updateClient(
              id,
              editing.forClientLinkSkey,
              { ...request, revisionCount: editing.revisionCount },
              byCertificate,
            )
          : await addClient(id, request, byCertificate);
      display({
        kind: 'success',
        title: editing ? 'Client updated' : 'Client added',
        subtitle: note,
        timeout: 7000,
      });
      setOpen(false);
      onAdded();
    } catch (err) {
      display({
        kind: 'error',
        title: editing ? 'Could not update the client' : 'Could not add the client',
        subtitle: err instanceof Error ? err.message : 'Request failed',
        timeout: 9000,
      });
    } finally {
      setSaving(false);
    }
  };

  const confirmDelete = async () => {
    if (pendingDelete?.forClientLinkSkey == null) return;
    setDeleting(true);
    try {
      await deleteClient(
        id,
        pendingDelete.forClientLinkSkey,
        pendingDelete.revisionCount,
        byCertificate,
      );
      display({
        kind: 'success',
        title: `Client ${pendingDelete.clientNumber ?? ''} deleted.`,
        timeout: 6000,
      });
      setPendingDelete(null);
      onAdded();
    } catch (err) {
      display({
        kind: 'error',
        title: 'Could not delete the client.',
        subtitle: err instanceof Error ? err.message : 'Request failed',
        timeout: 9000,
      });
    } finally {
      setDeleting(false);
    }
  };

  const type = form.fileClientType;
  const dateInput = (key: 'start' | 'end', label: string, disabled = false) => (
    <DatePicker
      datePickerType="single"
      dateFormat="Y-m-d"
      className="detail-dialog__date"
      value={form[key]}
      invalid={!!errors[key]}
      onChange={(dates: Date[]) => set(key, dates[0] ? toIsoDate(dates[0]) : '')}
    >
      <DatePickerInput
        id={`client-${key}`}
        labelText={label}
        placeholder="yyyy-mm-dd"
        pattern={TYPED_DATE_PATTERN}
        invalidText={errors[key]}
        disabled={saving || disabled}
        onChange={(e) => {
          const text = e.target.value;
          if (text.trim() === '') set(key, '');
          else {
            const typed = parseTypedDate(text);
            if (typed) set(key, typed);
          }
        }}
      />
    </DatePicker>
  );

  return (
    <div className="fsp-info__tab-panel">
      {rows.length === 0 ? (
        <EmptyState
          icon={<UserFollow size={48} />}
          title="No clients for this mark"
          body="Add the Main Licensee first, then any other licensees or agents."
          action={
            // Always shown; disabled when adding isn't allowed.
            <div className="detail-tab__empty-action">
              <Button kind="primary" renderIcon={Add} disabled={!canAdd} onClick={openDialog}>
                Add client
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
              disabled={!canAdd}
              onClick={openDialog}
            >
              Add client
            </Button>
          </header>
          <div className="bordered-table">
            <TableContainer>
              <Table size="md" useZebraStyles>
                <TableHead>
                  <TableRow>
                    <TableHeader>Client #</TableHeader>
                    <TableHeader>Location</TableHeader>
                    <TableHeader>Name</TableHeader>
                    <TableHeader>Client Type</TableHeader>
                    <TableHeader>Start Date</TableHeader>
                    <TableHeader>End Date</TableHeader>
                    <TableHeader>Actions</TableHeader>
                  </TableRow>
                </TableHead>
                <TableBody>
                  {rows.map((c) => (
                    <TableRow
                      key={
                        c.forClientLinkSkey ??
                        `${c.clientNumber}-${c.clientLocnCode}-${c.fileClientType}`
                      }
                    >
                      <TableCell>
                        <ClientNumber clientNumber={c.clientNumber} />
                      </TableCell>
                      <TableCell>{dash(c.clientLocnCode)}</TableCell>
                      <TableCell>{dash(c.clientName)}</TableCell>
                      <TableCell>{dash(typeLabel(c))}</TableCell>
                      <TableCell>{dash(formatDate(c.licenseeStartDt))}</TableCell>
                      <TableCell>{dash(formatDate(c.licenseeEndDate))}</TableCell>
                      <TableCell>
                        <OverflowMenu
                          size="sm"
                          flipped
                          iconDescription={`Client ${c.clientNumber ?? ''} actions`}
                        >
                          <OverflowMenuItem
                            itemText="Update"
                            disabled={!canUpdate || c.forClientLinkSkey == null}
                            onClick={() => openUpdate(c)}
                          />
                          <OverflowMenuItem
                            itemText="Delete"
                            isDelete
                            hasDivider
                            disabled={
                              !canAdd || c.fileClientType !== 'C' || c.forClientLinkSkey == null
                            }
                            onClick={() => setPendingDelete(c)}
                          />
                        </OverflowMenu>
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
        modalHeading={editing ? 'Update client' : 'Add client'}
        onRequestClose={closeDialog}
        preventCloseOnClickOutside
      >
        <Stack gap={5}>
          <p className="detail-dialog__subtitle">All fields are required unless marked optional.</p>
          <ClientComboBox
            // Carbon's ComboBox shows a preset selection only from its first render,
            // so each row (and the add) gets a fresh one.
            key={editing?.forClientLinkSkey ?? 'new'}
            id="client-picker"
            inDialog
            titleText="Client"
            helperText={
              lockedLicensee
                ? 'Only the location can change for a Main or Previous Licensee.'
                : 'Pick the client, then its location.'
            }
            location="required"
            clientNumber={form.clientNumber}
            clientLocnCode={form.clientLocnCode}
            clientName={form.clientName}
            invalid={!!errors.clientName}
            invalidText={errors.clientName}
            locationInvalidText={errors.clientLocnCode}
            disabled={saving}
            // Legacy save_ffc / save_pmc refuse a new client number for an A or C, not a new
            // location (its location check is commented out).
            clientDisabled={lockedLicensee}
            onChange={({ clientNumber, clientLocnCode, clientName }) => {
              set('clientNumber', clientNumber);
              set('clientLocnCode', clientLocnCode);
              set('clientName', clientName);
            }}
          />
          <Select
            id="client-type"
            labelText="Client type"
            value={type}
            helperText={
              lockedLicensee
                ? 'A Main or Previous Licensee keeps its type.'
                : !hasMainLicensee && !editing
                  ? 'The first client must be the Main Licensee (A).'
                  : type === 'A' && hasMainLicensee
                    ? `${editing ? 'Making this' : 'Adding a'} Main Licensee makes the current one the previous licensee (C).`
                    : undefined
            }
            invalid={!!errors.fileClientType}
            invalidText={errors.fileClientType}
            disabled={saving || typesLoading || lockedLicensee}
            onChange={(e) => {
              set('fileClientType', e.target.value);
              // A licensee takes no end date.
              if (endForbidden(e.target.value)) set('end', '');
            }}
          >
            <SelectItem value="" text={typesLoading ? 'Loading…' : '— Select client type —'} />
            {/* A row's type that has since expired isn't in the list; keep it pickable. */}
            {editing?.fileClientType && !types.some((o) => o.code === editing.fileClientType) && (
              <SelectItem
                value={editing.fileClientType}
                text={typeLabel(editing) ?? editing.fileClientType}
              />
            )}
            {types.map((o) => (
              <SelectItem key={o.code} value={o.code} text={o.description || o.code} />
            ))}
          </Select>
          <div className="detail-dialog__pair">
            {dateInput(
              'start',
              type && !startRequired(type) ? 'Start date (optional)' : 'Start date',
            )}
            {dateInput(
              'end',
              type && endRequired(type) ? 'End date' : 'End date (optional)',
              endForbidden(type),
            )}
          </div>
        </Stack>
        <div className="detail-dialog__actions">
          <Button kind="tertiary" disabled={saving} onClick={closeDialog}>
            Cancel
          </Button>
          <Button kind="primary" disabled={saving} onClick={() => void submit()}>
            {editing ? (saving ? 'Updating…' : 'Update client') : saving ? 'Adding…' : 'Add client'}
          </Button>
        </div>
      </Modal>

      {/* Delete confirmation — the tenure clients tab's. */}
      <Modal
        open={!!pendingDelete}
        passiveModal
        size="sm"
        className="detail-dialog"
        modalHeading="Delete client?"
        onRequestClose={() => {
          if (!deleting) setPendingDelete(null);
        }}
        preventCloseOnClickOutside
      >
        {pendingDelete && (
          <p className="detail-dialog__subtitle">
            {`This removes ${pendingDelete.clientNumber ?? ''} ${pendingDelete.clientLocnCode ?? ''}${
              pendingDelete.clientName ? ` (${pendingDelete.clientName})` : ''
            }, ${typeLabel(pendingDelete) ?? ''}, from this mark.`}
          </p>
        )}
        <div className="detail-dialog__actions">
          <Button kind="tertiary" disabled={deleting} onClick={() => setPendingDelete(null)}>
            Cancel
          </Button>
          <Button kind="danger" disabled={deleting} onClick={() => void confirmDelete()}>
            {deleting ? 'Deleting…' : 'Delete'}
          </Button>
        </div>
      </Modal>
    </div>
  );
};

export default ClientsPanel;
