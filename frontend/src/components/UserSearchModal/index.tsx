import { WarningFilled, Search } from '@carbon/icons-react';
import {
  Button,
  DataTableSkeleton,
  Table,
  TableBody,
  TableCell,
  TableContainer,
  TableHead,
  TableHeader,
  TableRow,
  TextInput,
} from '@carbon/react';
import { useEffect, useState, type FC, type FormEvent } from 'react';

import { Modal } from '@/components/Modal';
import { useNotification } from '@/context/notification/useNotification';
import { safeErrorMessage } from '@/lib/errorMessage';
import type { UserSearchParams, UserSearchResult, UserSummary } from '@/services/users';

import './user-search-modal.scss';

interface UserSearchModalProps {
  open: boolean;
  onClose: () => void;
  /** Called with the picked user; the modal then closes. */
  onSelect: (user: UserSummary) => void;
  /** Runs the IDIR search (the endpoint differs by screen, for its own authorization). */
  search: (params: UserSearchParams) => Promise<UserSearchResult>;
  heading: string;
  /** A small label line above the heading, e.g. the district. */
  label?: string;
}

const SKELETON_HEADERS = [
  { key: 'userId', header: 'User ID' },
  { key: 'displayName', header: 'Name' },
  { key: 'email', header: 'Email address' },
  { key: 'actions', header: 'Actions' },
];

/**
 * Finds an IDIR user by user id, first name or last name (each a prefix; one needs two or more
 * characters) and hands back the one picked. Ported from nr-fspts' UserSearchModal.
 */
const UserSearchModal: FC<UserSearchModalProps> = ({
  open,
  onClose,
  onSelect,
  search,
  heading,
  label,
}) => {
  const { display } = useNotification();
  const [userId, setUserId] = useState('');
  const [firstName, setFirstName] = useState('');
  const [lastName, setLastName] = useState('');
  const [result, setResult] = useState<UserSearchResult | null>(null);
  const [loading, setLoading] = useState(false);
  const [validation, setValidation] = useState<string | null>(null);

  const clear = () => {
    setUserId('');
    setFirstName('');
    setLastName('');
    setResult(null);
    setValidation(null);
  };

  // Start clean on every open.
  useEffect(() => {
    if (!open) clear();
  }, [open]);

  const onSubmit = async (e: FormEvent) => {
    e.preventDefault();
    const params = {
      userId: userId.trim(),
      firstName: firstName.trim(),
      lastName: lastName.trim(),
    };
    if (Math.max(params.userId.length, params.firstName.length, params.lastName.length) < 2) {
      setValidation('Enter at least 2 characters in one of the fields to search.');
      return;
    }
    setValidation(null);
    setLoading(true);
    try {
      setResult(await search(params));
    } catch (err) {
      setResult(null);
      display({
        kind: 'error',
        title: 'User search failed.',
        subtitle: safeErrorMessage(err),
        timeout: 7000,
      });
    } finally {
      setLoading(false);
    }
  };

  const edited = (set: (v: string) => void) => (v: string) => {
    set(v);
    setValidation(null);
  };

  return (
    <Modal
      open={open}
      onRequestClose={onClose}
      modalLabel={label}
      modalHeading={heading}
      passiveModal
      size="lg"
      className="user-search-modal"
    >
      <p className="user-search-form__desc">Search the IDIR directory for the user.</p>

      <form className="user-search-form" onSubmit={(e) => void onSubmit(e)}>
        <div className="user-search-form__fields">
          <TextInput
            id="user-search-user-id"
            labelText="User ID"
            value={userId}
            autoComplete="off"
            onChange={(e) => edited(setUserId)(e.target.value)}
          />
          <TextInput
            id="user-search-first-name"
            labelText="First name"
            value={firstName}
            autoComplete="off"
            onChange={(e) => edited(setFirstName)(e.target.value)}
          />
          <TextInput
            id="user-search-last-name"
            labelText="Last name"
            value={lastName}
            autoComplete="off"
            onChange={(e) => edited(setLastName)(e.target.value)}
          />
        </div>

        {validation && (
          <p className="user-search-form__validation" role="alert">
            <WarningFilled className="user-search-form__validation-icon" size={16} />
            {validation}
          </p>
        )}

        <div className="user-search-form__search-actions">
          <Button kind="tertiary" size="md" onClick={clear} disabled={loading}>
            Clear
          </Button>
          <Button type="submit" kind="primary" size="md" renderIcon={Search} disabled={loading}>
            {loading ? 'Searching…' : 'Search'}
          </Button>
        </div>
      </form>

      {loading && (
        <DataTableSkeleton
          className="user-search-form__results"
          headers={SKELETON_HEADERS}
          rowCount={4}
          showToolbar={false}
          showHeader={false}
        />
      )}

      {!loading && result && result.results.length === 0 && (
        <p className="user-search-form__empty">
          No IDIR users found. Check the spelling and try again.
        </p>
      )}

      {!loading && result && result.results.length > 0 && (
        <div className="bordered-table user-search-form__results">
          {result.total > result.results.length && (
            <p className="user-search-form__more">
              {`Showing the first ${result.results.length} of ${result.total} users. Narrow the search to see the rest.`}
            </p>
          )}
          <TableContainer>
            <Table size="md">
              <TableHead>
                <TableRow>
                  <TableHeader>User ID</TableHeader>
                  <TableHeader>Name</TableHeader>
                  <TableHeader>Email address</TableHeader>
                  <TableHeader className="user-search-form__col-actions">Actions</TableHeader>
                </TableRow>
              </TableHead>
              <TableBody>
                {result.results.map((u) => (
                  <TableRow key={u.userId}>
                    <TableCell>{u.userId}</TableCell>
                    <TableCell>{u.displayName || '—'}</TableCell>
                    <TableCell>{u.email || '—'}</TableCell>
                    <TableCell className="user-search-form__col-actions">
                      <Button
                        kind="ghost"
                        size="sm"
                        onClick={() => {
                          onSelect(u);
                          onClose();
                        }}
                      >
                        Select
                      </Button>
                    </TableCell>
                  </TableRow>
                ))}
              </TableBody>
            </Table>
          </TableContainer>
        </div>
      )}
    </Modal>
  );
};

export default UserSearchModal;
