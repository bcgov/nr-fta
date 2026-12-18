import { Button, Stack } from '@carbon/react';
import { useState, type FC } from 'react';

import ConfirmationModal from '@/components/ConfirmationModal';
import DragDropFileInput from '@/components/DragDropFileInput';
import { Modal } from '@/components/Modal';
import { useNotification } from '@/context/notification/useNotification';
import { uploadTenureAppExhibitA } from '@/services/tenure_tenureapp';

/** Legacy web.xml max-upload-file-size: a file this size or larger is refused. */
const MAX_UPLOAD_BYTES = 4_194_304;

interface Props {
  forestFileId: string;
  /** The application whose Exhibit A is replaced; null when closed. */
  tenureAppId: number | null;
  onClose: () => void;
  /** After a successful upload. */
  onUploaded: () => void;
}

/**
 * Upload Exhibit A — legacy FTA307: one PDF that replaces the application's
 * Exhibit A image (or becomes it, when it has none). Legacy's checks: a file
 * must be chosen and not be empty or 4 MB or more; a file without a .PDF
 * extension asks to proceed. The server then checks the application
 * (FTA307's clearance and conflict validators) and stores it through
 * FTA_307_UPLOAD_EXHIBIT_A.
 */
const ExhibitAUploadDialog: FC<Props> = ({ forestFileId, tenureAppId, onClose, onUploaded }) => {
  const { display } = useNotification();
  const [file, setFile] = useState<File | null>(null);
  const [confirmNotPdf, setConfirmNotPdf] = useState(false);
  const [saving, setSaving] = useState(false);

  const refuse = (message: string) =>
    display({
      kind: 'error',
      title: 'Could not upload the Exhibit A.',
      subtitle: message,
      timeout: 0,
    });

  const close = () => {
    if (saving) return;
    setFile(null);
    onClose();
  };

  const submit = async () => {
    if (tenureAppId === null || !file) return;
    setSaving(true);
    try {
      const res = await uploadTenureAppExhibitA(forestFileId, tenureAppId, file);
      display({
        kind: 'success',
        title: `Exhibit A uploaded for application ${tenureAppId}.`,
        subtitle: res.message,
        timeout: 7000,
      });
      setFile(null);
      onUploaded();
    } catch (err) {
      refuse(err instanceof Error ? err.message : 'Request failed');
    } finally {
      setSaving(false);
    }
  };

  // Legacy Upload: the file name, its emptiness and size (server-side in
  // legacy), then the extension, which only asks.
  const start = () => {
    if (!file) {
      refuse('File Name is mandatory.');
      return;
    }
    if (file.size === 0) {
      refuse('The uploaded file was empty.');
      return;
    }
    if (file.size >= MAX_UPLOAD_BYTES) {
      refuse('Uploaded files cannot be larger than 4.0Mb.');
      return;
    }
    if (!file.name.toUpperCase().endsWith('.PDF')) {
      setConfirmNotPdf(true);
      return;
    }
    void submit();
  };

  return (
    <>
      <Modal
        open={tenureAppId !== null}
        passiveModal
        size="sm"
        className="detail-dialog"
        modalHeading="Upload Exhibit A"
        onRequestClose={close}
        preventCloseOnClickOutside
      >
        <Stack gap={5}>
          <p className="detail-dialog__subtitle">
            Replaces the Exhibit A of application {tenureAppId} with the PDF you choose.
          </p>
          <DragDropFileInput
            label="Exhibit A PDF"
            file={file}
            disabled={saving}
            onSelect={setFile}
            onRemove={() => setFile(null)}
          />
        </Stack>
        <div className="detail-dialog__actions">
          <Button kind="tertiary" disabled={saving} onClick={close}>
            Cancel
          </Button>
          <Button kind="primary" disabled={saving} onClick={start}>
            {saving ? 'Uploading…' : 'Upload'}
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
          void submit();
        }}
      >
        <p>
          The file you are attempting to upload does not have a .PDF extension. Do you wish to
          proceed?
        </p>
      </ConfirmationModal>
    </>
  );
};

export default ExhibitAUploadDialog;
