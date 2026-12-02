import { Search as SearchIcon } from '@carbon/icons-react';
import {
  Button,
  DataTable,
  DataTableSkeleton,
  Loading,
  Pagination,
  Table,
  TableBody,
  TableCell,
  TableContainer,
  TableHead,
  TableHeader,
  TableRow,
  Select,
  SelectItem,
  Tile,
} from '@carbon/react';
import { useCallback, useEffect, useRef, useState, type FC, type FormEvent } from 'react';

import { EmptyState } from '@/components/EmptyState/EmptyState';
import ExportCsvButton from '@/components/ExportCsvButton';
import { useNotification } from '@/context/notification/useNotification';
import { useSessionState, type LastSearch } from '@/hooks/useSessionState';
import { nextColumnSort, sortHeaderProps } from '@/lib/columnSort';
import { safeErrorMessage } from '@/lib/errorMessage';
import PageLayout from '@/pages/PageLayout';
import type { CodeOption } from '@/services/codeLists';
import {
  getMgmtUnitTypes,
  mgmtUnitSearchExportPath,
  searchManagementUnits,
  type MgmtUnitSearch,
  type MgmtUnitSearchParams,
} from '@/services/mgmt_unit_search';
import { DEFAULT_PAGE_SIZE, PAGE_SIZES } from '@/services/paging';
import { formatDate } from '@/utils/formatDate';

/** Legacy SIL004's columns. Keep in step with the backend export. */
const HEADERS = [
  { key: 'mgmtUnitTypeDesc', header: 'Management unit type' },
  { key: 'mgmtUnitId', header: 'Management unit ID' },
  { key: 'description', header: 'Management unit name' },
  // Not in legacy: without it an expired unit looks like a current one.
  { key: 'expiryDate', header: 'Expiry date' },
];

/** A result row carrying the id Carbon's DataTable requires. */
type Row = MgmtUnitSearch & { id: string };

const SearchingIcon = () => <Loading small withOverlay={false} description="" />;

const formatCellText = (value: string | null | undefined) =>
  value && value.trim().length > 0 ? value.trim() : '—';

const EMPTY_FORM: MgmtUnitSearchParams = {};

/**
 * SIL004 — Management Unit Search.
 *
 * <p>As legacy: one Management Unit Type dropdown (blank for every type), and
 * the management units of that type, expired ones included, by type and ID.
 * Legacy also opened this screen from other screens' Mgmt Unit fields to pick a
 * unit; those fields are an autocomplete here, so rows are not clickable.
 *
 * <p>Layout and class names are the shared search-screen treatment in
 * `styles/_search.scss`; see TenureSearch for the pattern.
 */
const ManagementUnitSearch: FC = () => {
  const { display, clear } = useNotification();

  // Criteria and the last search are kept for the browser tab; see TenureSearch.
  const [form, setForm] = useSessionState<MgmtUnitSearchParams>(
    'fta.search.mgmtUnit.form',
    EMPTY_FORM,
  );
  const [lastSearch, setLastSearch] = useSessionState<LastSearch<MgmtUnitSearchParams> | null>(
    'fta.search.mgmtUnit.last',
    null,
  );
  const [rows, setRows] = useState<Row[] | null>(null);
  // The criteria the rows on screen came from. The export must use these, not
  // `form` — the user may have edited a field since searching, and exporting
  // criteria that were never searched would hand back a different result set.
  const [searched, setSearched] = useState<MgmtUnitSearchParams | null>(null);
  const [totalElements, setTotalElements] = useState(0);
  const [page, setPage] = useState(0);
  const [pageSize, setPageSize] = useState(DEFAULT_PAGE_SIZE);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [types, setTypes] = useState<CodeOption[]>([]);

  useEffect(() => {
    let cancelled = false;
    getMgmtUnitTypes()
      .then((t) => {
        if (!cancelled) setTypes(t);
      })
      .catch(() => {
        if (!cancelled) {
          display({
            kind: 'error',
            title: 'Could not load the management unit types.',
            timeout: 6000,
          });
        }
      });
    return () => {
      cancelled = true;
    };
  }, [display]);

  useEffect(() => {
    if (error) {
      display({ kind: 'error', title: 'Search failed.', subtitle: error, timeout: 6000 });
    }
  }, [error, display]);

  const set = <K extends keyof MgmtUnitSearchParams>(key: K, value: MgmtUnitSearchParams[K]) =>
    setForm((prev) => ({ ...prev, [key]: value }));

  const runSearch = useCallback(
    async (nextPage: number, nextSize: number, criteria: MgmtUnitSearchParams = form) => {
      clear();
      setLoading(true);
      setError(null);
      try {
        const data = await searchManagementUnits({ ...criteria, page: nextPage, size: nextSize });
        setSearched({ ...criteria });
        setLastSearch({ criteria, page: data.page.number, size: data.page.size });
        setRows(data.content.map((r) => ({ ...r, id: `${r.mgmtUnitTypeCode}|${r.mgmtUnitId}` })));
        setTotalElements(data.page.totalElements);
        setPage(data.page.number);
        setPageSize(data.page.size);
      } catch (e) {
        setError(safeErrorMessage(e));
        setRows([]);
        setTotalElements(0);
      } finally {
        setLoading(false);
      }
    },
    [form, clear, setLastSearch],
  );

  const onSubmit = useCallback(
    (event: FormEvent<HTMLFormElement>) => {
      event.preventDefault();
      void runSearch(0, pageSize);
    },
    [runSearch, pageSize],
  );

  const onPaginate = useCallback(
    ({ page: newPage, pageSize: newSize }: { page: number; pageSize: number }) => {
      void runSearch(newPage - 1, newSize);
    },
    [runSearch],
  );

  // A header click re-sorts what's on screen: the criteria last searched, not edits made
  // since, from the first page. The sort also goes into the form, so searching again keeps it.
  const onSort = useCallback(
    (key: string) => {
      if (!searched) return;
      const sort = nextColumnSort(searched.sort, key);
      setForm((prev) => ({ ...prev, sort }));
      void runSearch(0, pageSize, { ...searched, sort });
    },
    [searched, setForm, runSearch, pageSize],
  );

  const onClear = useCallback(() => {
    setForm(EMPTY_FORM);
    setLastSearch(null);
    setRows(null);
    setTotalElements(0);
    setPage(0);
    setError(null);
  }, [setForm, setLastSearch]);

  // Back on the page with a search from earlier in this tab: run it again (fresh
  // results, same page). The type list needn't be loaded first, so once on mount; a ref
  // rather than state, so StrictMode's second mount pass doesn't run it twice.
  const restored = useRef(false);
  useEffect(() => {
    if (restored.current) return;
    restored.current = true;
    if (lastSearch && rows === null) {
      void runSearch(lastSearch.page, lastSearch.size, lastSearch.criteria);
    }
  }, [lastSearch, rows, runSearch]);

  const hasResults = rows !== null && rows.length > 0;

  return (
    <PageLayout title="Management Unit Search" subtitle="Find the management units of a type">
      <Tile className="fsp-search__tile">
        <form className="fsp-search__form" onSubmit={onSubmit}>
          <div className="fsp-search__field-grid">
            <Select
              id="mu-type"
              labelText="Management unit type"
              value={form.mgmtUnitTypeCode ?? ''}
              onChange={(e) => set('mgmtUnitTypeCode', e.target.value || undefined)}
            >
              <SelectItem value="" text="All management unit types" />
              {types.map((o) => (
                <SelectItem key={o.code} value={o.code} text={o.description || o.code} />
              ))}
            </Select>
          </div>

          <div className="fsp-search__actions">
            <Button kind="tertiary" size="md" type="button" onClick={onClear} disabled={loading}>
              Clear all
            </Button>
            <Button
              type="submit"
              size="md"
              disabled={loading}
              renderIcon={loading ? SearchingIcon : SearchIcon}
            >
              {loading ? 'Searching...' : 'Search'}
            </Button>
          </div>
        </form>
      </Tile>

      {(loading || rows !== null) && (
        <div className="fsp-search__results-fullbleed">
          <div className="fsp-search__results">
            {loading ? (
              <>
                <div className="fsp-search__results-header">
                  <span className="fsp-search__results-count fsp-search__results-count--searching">
                    Searching
                    <span className="fsp-search__searching-spinner" aria-hidden="true" />
                  </span>
                </div>
                <div className="fsp-search__table">
                  <DataTableSkeleton
                    headers={HEADERS}
                    rowCount={Math.min(pageSize, 10)}
                    showHeader={false}
                    showToolbar={false}
                    aria-label="Loading search results"
                  />
                </div>
              </>
            ) : hasResults ? (
              <>
                <div className="fsp-search__results-header">
                  <span className="fsp-search__results-count">
                    {totalElements.toLocaleString()}{' '}
                    {totalElements === 1 ? 'management unit' : 'management units'} found
                  </span>
                  {searched && <ExportCsvButton path={mgmtUnitSearchExportPath(searched)} />}
                </div>

                <div className="fsp-search__table">
                  <DataTable rows={rows!} headers={HEADERS}>
                    {({ rows: dtRows, headers, getTableProps, getHeaderProps, getRowProps }) => (
                      <TableContainer>
                        <Table {...getTableProps()} size="md">
                          <TableHead>
                            <TableRow>
                              {headers.map((h) => (
                                <TableHeader
                                  {...getHeaderProps({ header: h })}
                                  {...sortHeaderProps(searched?.sort, h.key, onSort)}
                                  key={h.key}
                                >
                                  {h.header}
                                </TableHeader>
                              ))}
                            </TableRow>
                          </TableHead>
                          <TableBody>
                            {dtRows.map((row) => (
                              <TableRow {...getRowProps({ row })} key={row.id}>
                                {row.cells.map((cell) => {
                                  const value = cell.value as string | null | undefined;
                                  return cell.info.header === 'expiryDate' ? (
                                    <TableCell key={cell.id} className="fsp-search__cell--nowrap">
                                      {formatCellText(formatDate(value))}
                                    </TableCell>
                                  ) : (
                                    <TableCell key={cell.id}>{formatCellText(value)}</TableCell>
                                  );
                                })}
                              </TableRow>
                            ))}
                          </TableBody>
                        </Table>
                      </TableContainer>
                    )}
                  </DataTable>
                </div>

                <Pagination
                  page={page + 1}
                  pageSize={pageSize}
                  pageSizes={PAGE_SIZES}
                  totalItems={totalElements}
                  onChange={onPaginate}
                  size="md"
                />
              </>
            ) : (
              rows !== null &&
              !error && (
                <EmptyState
                  title="No management units found"
                  body={
                    <>
                      No records match your search criteria.
                      <br />
                      Try adjusting your filters and searching again.
                    </>
                  }
                />
              )
            )}
          </div>
        </div>
      )}
    </PageLayout>
  );
};

export default ManagementUnitSearch;
