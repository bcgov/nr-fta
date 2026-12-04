import { RecentlyViewed } from '@carbon/icons-react';
import {
  Select,
  SelectItem,
  Table,
  TableBody,
  TableCell,
  TableContainer,
  TableHead,
  TableHeader,
  TableRow,
} from '@carbon/react';
import { useCallback, useMemo, useState, type FC } from 'react';

import AsyncBoundary from '@/components/AsyncBoundary';
import { EmptyState } from '@/components/EmptyState/EmptyState';
import UserName from '@/components/UserName';
import { useApiResource } from '@/hooks/useApiResource';
import { getRangeHistory, type RangeHistoryChange } from '@/services/range_history';
import { formatDate } from '@/utils/formatDate';

import { dash } from './format';

import type { RangePanelProps } from './panelProps';

const AREAS = ['File', 'Range tenure', 'Client', 'Land base', 'Note'];

/** "Mon D, YYYY h:mm AM". */
const formatTimestamp = (value: string | null): string => {
  if (!value) return '—';
  const m = /T(\d{2}):(\d{2})/.exec(value);
  if (!m) return formatDate(value) || value;
  const hours = Number(m[1]);
  return `${formatDate(value)} ${hours % 12 || 12}:${m[2]} ${hours < 12 ? 'AM' : 'PM'}`;
};

const changeText = (c: RangeHistoryChange) =>
  c.before === null ? `${c.field}: ${dash(c.after)}` : `${c.field}: ${c.before} → ${dash(c.after)}`;

/**
 * The History tab: what the database records about the file's past, newest first. Not in legacy.
 * The file record (status, dates, district, zone, management unit) has a full trail; for the
 * range tenure details, clients, land base and notes only when each was added and last changed is
 * kept.
 */
const HistoryPanel: FC<RangePanelProps> = ({ tenure }) => {
  const forestFileId = tenure.forestFileId;
  const fetcher = useCallback(() => getRangeHistory(forestFileId), [forestFileId]);
  const { data, loading, error, reload } = useApiResource(fetcher, [forestFileId]);
  const [area, setArea] = useState('');

  const events = useMemo(
    () => (data?.events ?? []).filter((e) => !area || e.area === area),
    [data, area],
  );

  return (
    <>
      <AsyncBoundary
        loading={loading}
        error={error}
        onRetry={reload}
        loadingText="Loading history…"
      >
        {data && (
          <>
            <header className="detail-tab__actions">
              <p className="detail-tab__reason">
                {data.recordedSince
                  ? `File changes are recorded since ${formatDate(data.recordedSince)}. `
                  : ''}
                For range tenure details, clients, land base and notes, only when each was added and
                last changed is kept.
              </p>
              <Select
                id="range-history-area"
                labelText="Show"
                inline
                value={area}
                onChange={(e) => setArea(e.target.value)}
              >
                <SelectItem value="" text="Everything" />
                {AREAS.map((a) => (
                  <SelectItem key={a} value={a} text={a} />
                ))}
              </Select>
            </header>
            {events.length === 0 ? (
              <EmptyState
                icon={<RecentlyViewed size={48} />}
                title="No records found"
                body="No history is recorded for this selection."
              />
            ) : (
              <div className="bordered-table">
                <TableContainer>
                  <Table size="md" useZebraStyles>
                    <TableHead>
                      <TableRow>
                        <TableHeader>When</TableHeader>
                        <TableHeader>By</TableHeader>
                        <TableHeader>Area</TableHeader>
                        <TableHeader>What happened</TableHeader>
                        <TableHeader>Record</TableHeader>
                        <TableHeader>Comment</TableHeader>
                      </TableRow>
                    </TableHead>
                    <TableBody>
                      {events.map((e, i) => (
                        <TableRow key={`${e.when ?? ''}-${e.area}-${i}`}>
                          <TableCell>{formatTimestamp(e.when)}</TableCell>
                          <TableCell>{e.userId ? <UserName userId={e.userId} /> : '—'}</TableCell>
                          <TableCell>{e.area}</TableCell>
                          <TableCell>
                            <strong>{e.action}</strong>
                            {e.changes.length > 0 && (
                              <ul className="range-history__changes">
                                {e.changes.map((c) => (
                                  <li key={c.field}>{changeText(c)}</li>
                                ))}
                              </ul>
                            )}
                          </TableCell>
                          <TableCell className="detail-tab__long-text">{dash(e.detail)}</TableCell>
                          <TableCell className="detail-tab__long-text">{dash(e.comment)}</TableCell>
                        </TableRow>
                      ))}
                    </TableBody>
                  </Table>
                </TableContainer>
              </div>
            )}
          </>
        )}
      </AsyncBoundary>
    </>
  );
};

export default HistoryPanel;
