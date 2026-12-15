import { Search as SearchIcon } from '@carbon/icons-react';
import {
  Accordion,
  AccordionItem,
  Button,
  Checkbox,
  DataTable,
  DataTableSkeleton,
  DatePicker,
  DatePickerInput,
  Loading,
  Pagination,
  RadioButton,
  RadioButtonGroup,
  Select,
  SelectItem,
  Table,
  TableBody,
  TableCell,
  TableContainer,
  TableHead,
  TableHeader,
  TableRow,
  TextInput,
  Tile,
} from '@carbon/react';
import { useCallback, useEffect, useRef, useState, type FC, type FormEvent } from 'react';
import { useNavigate } from 'react-router-dom';

import ClientComboBox from '@/components/ClientComboBox';
import { EmptyState } from '@/components/EmptyState/EmptyState';
import ExportCsvButton from '@/components/ExportCsvButton';
import ManagementUnitComboBox from '@/components/ManagementUnitComboBox';
import { statusCodeVariant, statusLabel } from '@/components/StatusTag/statusCodes';
import { StatusTag } from '@/components/StatusTag/StatusTag';
import { useNotification } from '@/context/notification/useNotification';
import { useFormDistrictDefault } from '@/hooks/useDefaultOrgUnit';
import { useSessionState, type LastSearch } from '@/hooks/useSessionState';
import { nextColumnSort, sortHeaderProps } from '@/lib/columnSort';
import { safeErrorMessage } from '@/lib/errorMessage';
import { originState, TIMBER_MARK_SEARCH_ORIGIN } from '@/lib/navOrigin';
import PageLayout from '@/pages/PageLayout';
import {
  getManagementUnits,
  getFileClientTypes,
  getFileTypes,
  getHarvestAuthStatuses,
  getLandDistricts,
  getDistrictOrgUnits,
  getPrimaryIds,
  getPrivateMarkAmendStatuses,
  getPrivateMarkStatuses,
  getSalvageTypes,
  type CodeOption,
} from '@/services/codeLists';
import type { ManagementUnit } from '@/services/codeLists';
import { markDetailPath } from '@/services/mark_detail';
import { DEFAULT_PAGE_SIZE, PAGE_SIZES } from '@/services/paging';
import {
  searchTimbermarks,
  timbermarkSearchExportPath,
  type TimbermarkSearchParams,
  type TimbermarkSummary,
} from '@/services/timbermark_search';
import { formatDate } from '@/utils/formatDate';
import { parseTypedDate, TYPED_DATE_PATTERN } from '@/utils/typedDate';

// Column order follows the legacy FTA002 results grid.
const HEADERS = [
  { key: 'orgUnitCode', header: 'District' },
  { key: 'clientName', header: 'Client name' },
  { key: 'clientNumber', header: 'Client number' },
  { key: 'fileTypeCode', header: 'File type' },
  { key: 'forestFileId', header: 'File ID' },
  { key: 'cuttingPermitId', header: 'Cutting permit' },
  { key: 'timberMark', header: 'Timber mark' },
  { key: 'salvageInd', header: 'Salvage type' },
  { key: 'certificate', header: 'Certificate' },
  { key: 'markStatusSt', header: 'Timber mark status' },
  { key: 'amendStatusSt', header: 'Amendment status' },
  { key: 'markIssueDate', header: 'Issue date' },
  { key: 'markExpiryDate', header: 'Expiry date' },
];

/**
 * The columns for a search: a private-marks-only search drops Cutting permit and Salvage type,
 * which a private mark never has.
 */
const PRIVATE_MARK_HIDDEN = new Set(['cuttingPermitId', 'salvageInd']);
const headersFor = (criteria: TimbermarkSearchParams | null | undefined) =>
  criteria?.privateMarkOnlyInd === 'Y'
    ? HEADERS.filter((h) => !PRIVATE_MARK_HIDDEN.has(h.key))
    : HEADERS;

/** A result row carrying the id Carbon's DataTable requires. */
type Row = TimbermarkSummary & { id: string };

const SearchingIcon = () => <Loading small withOverlay={false} description="" />;

const formatCellText = (value: string | null | undefined) =>
  value && value.trim().length > 0 ? value.trim() : '—';

const EMPTY_FORM: TimbermarkSearchParams = { sortBy: 'district' };

/**
 * FTA002 — Timber Mark Search.
 *
 * <p>Criteria match the legacy screen, including its boxed Private Mark panel
 * (certificate, private-marks-only, land district, primary ID, primary detail).
 *
 * <p>Three legacy behaviours are implemented in the backend SQL rather than
 * here, and are surfaced to the user as helper text: a valid timber mark is a
 * key search that ignores every other criterion; the salvage value "ALL" means
 * "has any salvage type"; and the land-index fields select certificates rather
 * than filtering marks directly.
 *
 * <p>Layout and class names are the shared search-screen treatment in
 * `styles/_search.scss`; see TenureSearch for the pattern.
 */
const TimberMarkSearch: FC = () => {
  const navigate = useNavigate();
  const { display, clear } = useNotification();

  // Criteria and the last search are kept for the browser tab, so coming back
  // (e.g. via a detail page's back link) shows the same search again.
  const [form, setForm] = useSessionState<TimbermarkSearchParams>(
    'fta.search.timberMark.form',
    EMPTY_FORM,
  );
  // The private mark criteria start folded, unless a restored search already uses them.
  const [privateOpen, setPrivateOpen] = useState(
    () =>
      !!(
        form.landDistrict ||
        form.primaryId ||
        form.primaryDetail ||
        form.amendDateFrom ||
        form.amendDateTo
      ),
  );
  const [lastSearch, setLastSearch] = useSessionState<LastSearch<TimbermarkSearchParams> | null>(
    'fta.search.timberMark.last',
    null,
  );
  const [rows, setRows] = useState<Row[] | null>(null);
  // The criteria the rows on screen came from. The export must use these, not
  // `form` — the user may have edited a field since searching, and exporting
  // criteria that were never searched would hand back a different result set.
  const [searched, setSearched] = useState<TimbermarkSearchParams | null>(null);
  const [totalElements, setTotalElements] = useState(0);
  const [page, setPage] = useState(0);
  const [pageSize, setPageSize] = useState(DEFAULT_PAGE_SIZE);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const [orgUnits, setOrgUnits] = useState<CodeOption[]>([]);
  // Legacy started a new or cleared search at the user's default org unit
  // (here: its FAM district scope).
  const startForm = useFormDistrictDefault(form, setForm, EMPTY_FORM, 'adminOrgUnitNo', orgUnits);
  const [fileTypes, setFileTypes] = useState<CodeOption[]>([]);
  const [markStatuses, setMarkStatuses] = useState<CodeOption[]>([]);
  const [clientTypes, setClientTypes] = useState<CodeOption[]>([]);
  const [salvageTypes, setSalvageTypes] = useState<CodeOption[]>([]);
  const [landDistricts, setLandDistricts] = useState<CodeOption[]>([]);
  const [primaryIds, setPrimaryIds] = useState<CodeOption[]>([]);
  const [mgmtUnits, setMgmtUnits] = useState<ManagementUnit[]>([]);
  const [amendStatuses, setAmendStatuses] = useState<CodeOption[]>([]);
  const [codeListsLoading, setCodeListsLoading] = useState(true);

  useEffect(() => {
    let cancelled = false;
    Promise.allSettled([
      getDistrictOrgUnits(),
      getFileTypes(),
      // EX (Expired, FTA_520's stand-in for HX on a private mark) is only in the private
      // mark status list, not the harvest authority one behind this filter: take it from there.
      getHarvestAuthStatuses().then(async (ha) => {
        const pm = await getPrivateMarkStatuses().catch((): CodeOption[] => []);
        return [...ha, ...pm.filter((o) => o.code === 'EX' && !ha.some((h) => h.code === 'EX'))];
      }),
      getFileClientTypes(),
      getSalvageTypes(),
      getLandDistricts(),
      getPrimaryIds(),
      getManagementUnits(),
      getPrivateMarkAmendStatuses(),
    ]).then((settled) => {
      if (cancelled) return;
      const setters = [
        setOrgUnits,
        setFileTypes,
        setMarkStatuses,
        setClientTypes,
        setSalvageTypes,
        setLandDistricts,
        setPrimaryIds,
        setMgmtUnits,
        setAmendStatuses,
      ];
      const names = [
        'districts',
        'file types',
        'mark statuses',
        'client types',
        'salvage types',
        'land districts',
        'primary IDs',
        'management units',
        'amendment statuses',
      ];
      const failed: string[] = [];
      settled.forEach((r, i) => {
        // Each setter takes the shape its own list returns; the array is
        // parallel to the promises above, so index i lines them up.
        if (r.status === 'fulfilled') (setters[i] as (v: unknown) => void)(r.value);
        else failed.push(names[i]);
      });
      if (failed.length > 0) setError(`Could not load ${failed.join(', ')}`);
      setCodeListsLoading(false);
    });
    return () => {
      cancelled = true;
    };
  }, []);

  useEffect(() => {
    if (error) {
      display({ kind: 'error', title: 'Search failed.', subtitle: error, timeout: 6000 });
    }
  }, [error, display]);

  const set = <K extends keyof TimbermarkSearchParams>(key: K, value: TimbermarkSearchParams[K]) =>
    setForm((prev) => ({ ...prev, [key]: value }));

  // Once a search the user ran (or a page change) finishes, bring the table into view.
  // Not for the search re-run on coming back to the page, which shouldn't jump.
  const resultsRef = useRef<HTMLDivElement>(null);
  const scrollPending = useRef(false);
  useEffect(() => {
    if (loading || !scrollPending.current) return;
    scrollPending.current = false;
    const reduceMotion = window.matchMedia('(prefers-reduced-motion: reduce)').matches;
    resultsRef.current?.scrollIntoView({
      behavior: reduceMotion ? 'auto' : 'smooth',
      block: 'start',
    });
  }, [loading]);

  const runSearch = useCallback(
    async (
      nextPage: number,
      nextSize: number,
      criteria: TimbermarkSearchParams = form,
      scrollToResults = true,
    ) => {
      if (
        criteria.issueDateFrom &&
        criteria.issueDateTo &&
        criteria.issueDateFrom > criteria.issueDateTo
      ) {
        setError('Issue date from must be on or before issue date to.');
        return;
      }
      if (
        criteria.expiryDateFrom &&
        criteria.expiryDateTo &&
        criteria.expiryDateFrom > criteria.expiryDateTo
      ) {
        setError('Expiry date from must be on or before expiry date to.');
        return;
      }
      if (
        criteria.amendDateFrom &&
        criteria.amendDateTo &&
        criteria.amendDateFrom > criteria.amendDateTo
      ) {
        setError('Amended date from must be on or before amended date to.');
        return;
      }
      scrollPending.current = scrollToResults;
      clear();
      setLoading(true);
      setError(null);
      try {
        const data = await searchTimbermarks({ ...criteria, page: nextPage, size: nextSize });
        setSearched({ ...criteria });
        setLastSearch({ criteria, page: data.page.number, size: data.page.size });
        setRows(
          data.content.map((r, i) => ({
            ...r,
            id: `${r.timberMark ?? r.certificate ?? 'row'}-${r.cuttingPermitId ?? ''}-${i}`,
          })),
        );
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
      void runSearch(0, pageSize, { ...searched, sort }, false);
    },
    [searched, setForm, runSearch, pageSize],
  );

  const onClear = useCallback(() => {
    setForm(startForm);
    setLastSearch(null);
    setRows(null);
    setTotalElements(0);
    setPage(0);
    setError(null);
  }, [setForm, setLastSearch, startForm]);

  // Back on the page with a search from earlier in this tab: run it again (fresh
  // results, same page), once the code lists — and so the form — are ready.
  const [restored, setRestored] = useState(false);
  useEffect(() => {
    if (codeListsLoading || restored) return;
    setRestored(true);
    if (lastSearch && rows === null) {
      void runSearch(lastSearch.page, lastSearch.size, lastSearch.criteria, false);
    }
  }, [codeListsLoading, restored, lastSearch, rows, runSearch]);

  const hasResults = rows !== null && rows.length > 0;
  // "HI - Issued" in the pill, as the other status columns show it.
  const markStatusNames = new Map(markStatuses.map((o) => [o.code, o.description]));
  const amendStatusNames = new Map(amendStatuses.map((o) => [o.code, o.description]));

  const codeItems = (options: CodeOption[]) =>
    options.map((o) => <SelectItem key={o.code} value={o.code} text={o.description || o.code} />);

  if (codeListsLoading) {
    return (
      <div className="fsp-search__loading" role="status" aria-live="polite">
        <Loading description="Loading…" withOverlay={false} />
      </div>
    );
  }

  return (
    <PageLayout
      title="Timber Mark Search"
      subtitle="Find a timber mark by district, file, client, status or private mark details"
    >
      <Tile className="fsp-search__tile">
        <form className="fsp-search__form" onSubmit={onSubmit}>
          <div className="fsp-search__field-grid">
            <Select
              id="tm-district"
              labelText="District"
              value={form.adminOrgUnitNo ?? ''}
              onChange={(e) => set('adminOrgUnitNo', e.target.value)}
            >
              <SelectItem value="" text="All districts" />
              {codeItems(orgUnits)}
            </Select>

            <div className="fsp-search__wide-cell">
              <ManagementUnitComboBox
                id="tm-mgmt-unit"
                units={mgmtUnits}
                typeCode={form.mgmtUnitType}
                unitId={form.mgmtUnitId}
                onChange={(next) => setForm((prev) => ({ ...prev, ...next }))}
              />
            </div>

            <TextInput
              id="tm-file"
              labelText="File ID"
              placeholder="e.g. A19201"
              value={form.forestFileId ?? ''}
              onChange={(e) => set('forestFileId', e.target.value)}
              maxLength={10}
              autoComplete="off"
            />

            <TextInput
              id="tm-cp"
              labelText="Cutting permit"
              value={form.cuttingPermitId ?? ''}
              onChange={(e) => set('cuttingPermitId', e.target.value)}
              maxLength={3}
              autoComplete="off"
            />

            <TextInput
              id="tm-mark"
              labelText="Timber mark"
              placeholder="e.g. 52/1234"
              helperText="A valid mark ignores all other criteria"
              value={form.timberMark ?? ''}
              onChange={(e) => set('timberMark', e.target.value.toUpperCase())}
              maxLength={6}
              autoComplete="off"
            />

            <Select
              id="tm-file-type"
              labelText="File type"
              value={form.fileTypeCode ?? ''}
              onChange={(e) => set('fileTypeCode', e.target.value)}
            >
              <SelectItem value="" text="All file types" />
              {codeItems(fileTypes)}
            </Select>

            <Select
              id="tm-status"
              labelText="Mark status"
              value={form.markStatusSt ?? ''}
              onChange={(e) => set('markStatusSt', e.target.value)}
            >
              <SelectItem value="" text="Any status" />
              {codeItems(markStatuses)}
            </Select>

            <ClientComboBox
              clientClassName="fsp-search__wide-cell"
              id="tm-client"
              clientNumber={form.clientNumber}
              clientLocnCode={form.clientLocnCode}
              clientName={form.clientName}
              onChange={(next) => setForm((prev) => ({ ...prev, ...next }))}
            />

            <Select
              id="tm-client-type"
              labelText="Client type"
              value={form.fileClientType ?? ''}
              onChange={(e) => set('fileClientType', e.target.value)}
            >
              <SelectItem value="" text="Main and secondary" />
              {codeItems(clientTypes)}
            </Select>

            <Select
              id="tm-salvage"
              labelText="Salvage type"
              value={form.salvageTypeCode ?? ''}
              onChange={(e) => set('salvageTypeCode', e.target.value)}
            >
              <SelectItem value="" text="Any" />
              <SelectItem value="ALL" text="All — has any salvage type" />
              {codeItems(salvageTypes)}
            </Select>

            <TextInput
              id="tm-zone"
              labelText="Zone"
              value={form.districtAdminZone ?? ''}
              onChange={(e) => set('districtAdminZone', e.target.value)}
              maxLength={4}
              autoComplete="off"
            />

            <h2 className="fsp-search__group-heading">Date ranges</h2>

            <DatePicker
              datePickerType="single"
              dateFormat="Y-m-d"
              className="fsp-search__row-start"
              value={form.issueDateFrom ? [form.issueDateFrom] : []}
              onChange={(dates) =>
                set('issueDateFrom', dates[0] ? dates[0].toISOString().slice(0, 10) : '')
              }
            >
              <DatePickerInput
                id="tm-issue-from"
                labelText="Issue date from"
                placeholder="YYYY-MM-DD"
                pattern={TYPED_DATE_PATTERN}
                onChange={(e) => {
                  const text = e.target.value;
                  if (text.trim() === '') set('issueDateFrom', '');
                  else {
                    const typed = parseTypedDate(text);
                    if (typed) set('issueDateFrom', typed);
                  }
                }}
              />
            </DatePicker>

            <DatePicker
              datePickerType="single"
              dateFormat="Y-m-d"
              value={form.issueDateTo ? [form.issueDateTo] : []}
              onChange={(dates) =>
                set('issueDateTo', dates[0] ? dates[0].toISOString().slice(0, 10) : '')
              }
            >
              <DatePickerInput
                id="tm-issue-to"
                labelText="Issue date to"
                placeholder="YYYY-MM-DD"
                pattern={TYPED_DATE_PATTERN}
                onChange={(e) => {
                  const text = e.target.value;
                  if (text.trim() === '') set('issueDateTo', '');
                  else {
                    const typed = parseTypedDate(text);
                    if (typed) set('issueDateTo', typed);
                  }
                }}
              />
            </DatePicker>

            <DatePicker
              datePickerType="single"
              dateFormat="Y-m-d"
              value={form.expiryDateFrom ? [form.expiryDateFrom] : []}
              onChange={(dates) =>
                set('expiryDateFrom', dates[0] ? dates[0].toISOString().slice(0, 10) : '')
              }
            >
              <DatePickerInput
                id="tm-expiry-from"
                labelText="Expiry date from"
                placeholder="YYYY-MM-DD"
                pattern={TYPED_DATE_PATTERN}
                onChange={(e) => {
                  const text = e.target.value;
                  if (text.trim() === '') set('expiryDateFrom', '');
                  else {
                    const typed = parseTypedDate(text);
                    if (typed) set('expiryDateFrom', typed);
                  }
                }}
              />
            </DatePicker>

            <DatePicker
              datePickerType="single"
              dateFormat="Y-m-d"
              value={form.expiryDateTo ? [form.expiryDateTo] : []}
              onChange={(dates) =>
                set('expiryDateTo', dates[0] ? dates[0].toISOString().slice(0, 10) : '')
              }
            >
              <DatePickerInput
                id="tm-expiry-to"
                labelText="Expiry date to"
                placeholder="YYYY-MM-DD"
                pattern={TYPED_DATE_PATTERN}
                onChange={(e) => {
                  const text = e.target.value;
                  if (text.trim() === '') set('expiryDateTo', '');
                  else {
                    const typed = parseTypedDate(text);
                    if (typed) set('expiryDateTo', typed);
                  }
                }}
              />
            </DatePicker>

            <TextInput
              id="tm-certificate"
              className="fsp-search__row-start"
              labelText="Certificate"
              value={form.certificate ?? ''}
              onChange={(e) => set('certificate', e.target.value)}
              maxLength={6}
              autoComplete="off"
            />

            <div className="fsp-search__check-cell">
              <Checkbox
                id="tm-private-only"
                labelText="Only private marks"
                checked={form.privateMarkOnlyInd === 'Y'}
                onChange={(_e, { checked }) => set('privateMarkOnlyInd', checked ? 'Y' : '')}
              />
            </div>

            {/* Legacy's Private Mark panel, folded away until wanted; opens on its own when a
                restored search uses it. */}
            <Accordion className="fsp-search__collapsible" align="start">
              <AccordionItem
                title="Private mark criteria"
                open={privateOpen}
                onHeadingClick={({ isOpen }) => setPrivateOpen(isOpen)}
              >
                <div className="fsp-search__field-grid">
                  <Select
                    id="tm-land-district"
                    labelText="Land district"
                    value={form.landDistrict ?? ''}
                    onChange={(e) => set('landDistrict', e.target.value)}
                  >
                    <SelectItem value="" text="Any" />
                    {codeItems(landDistricts)}
                  </Select>

                  <Select
                    id="tm-primary-id"
                    labelText="Primary ID"
                    value={form.primaryId ?? ''}
                    onChange={(e) => set('primaryId', e.target.value)}
                  >
                    <SelectItem value="" text="Any" />
                    {codeItems(primaryIds)}
                  </Select>

                  <TextInput
                    id="tm-primary-detail"
                    labelText="Primary detail"
                    value={form.primaryDetail ?? ''}
                    onChange={(e) => set('primaryDetail', e.target.value)}
                    maxLength={40}
                    autoComplete="off"
                  />

                  {/* Amended Date is stamped when an amendment such as a renewal is approved, so it
                    finds a mark renewed in a period without knowing when it was first issued. */}
                  <DatePicker
                    datePickerType="single"
                    dateFormat="Y-m-d"
                    className="fsp-search__row-start"
                    value={form.amendDateFrom ? [form.amendDateFrom] : []}
                    onChange={(dates) =>
                      set('amendDateFrom', dates[0] ? dates[0].toISOString().slice(0, 10) : '')
                    }
                  >
                    <DatePickerInput
                      id="tm-amend-from"
                      labelText="Amended date from"
                      placeholder="YYYY-MM-DD"
                      pattern={TYPED_DATE_PATTERN}
                      onChange={(e) => {
                        const text = e.target.value;
                        if (text.trim() === '') set('amendDateFrom', '');
                        else {
                          const typed = parseTypedDate(text);
                          if (typed) set('amendDateFrom', typed);
                        }
                      }}
                    />
                  </DatePicker>

                  <DatePicker
                    datePickerType="single"
                    dateFormat="Y-m-d"
                    value={form.amendDateTo ? [form.amendDateTo] : []}
                    onChange={(dates) =>
                      set('amendDateTo', dates[0] ? dates[0].toISOString().slice(0, 10) : '')
                    }
                  >
                    <DatePickerInput
                      id="tm-amend-to"
                      labelText="Amended date to"
                      placeholder="YYYY-MM-DD"
                      pattern={TYPED_DATE_PATTERN}
                      onChange={(e) => {
                        const text = e.target.value;
                        if (text.trim() === '') set('amendDateTo', '');
                        else {
                          const typed = parseTypedDate(text);
                          if (typed) set('amendDateTo', typed);
                        }
                      }}
                    />
                  </DatePicker>
                </div>
              </AccordionItem>
            </Accordion>

            <div className="fsp-search__sort-cell">
              <RadioButtonGroup
                legendText="Sort by"
                name="tm-sort-by"
                valueSelected={form.sortBy ?? 'district'}
                // Choosing an order here drops a column sort, which would otherwise win.
                onChange={(value) =>
                  setForm((prev) => ({ ...prev, sortBy: String(value), sort: undefined }))
                }
              >
                <RadioButton labelText="District" value="district" id="tm-sort-district" />
                <RadioButton labelText="Client name" value="client" id="tm-sort-client" />
                <RadioButton labelText="File type" value="fileType" id="tm-sort-filetype" />
              </RadioButtonGroup>
            </div>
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
        <div className="fsp-search__results-fullbleed" ref={resultsRef}>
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
                    headers={headersFor(form)}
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
                    {totalElements === 1 ? 'timber mark' : 'timber marks'} found
                  </span>
                  {searched && <ExportCsvButton path={timbermarkSearchExportPath(searched)} />}
                </div>

                <div className="fsp-search__table">
                  <DataTable rows={rows!} headers={headersFor(searched)}>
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
                            {dtRows.map((row) => {
                              const valueOf = (key: string) =>
                                (row.cells.find((c) => c.info.header === key)?.value as
                                  string | null | undefined) ?? null;
                              // A private mark (it has a certificate) opens its application,
                              // as legacy's Certificate link opened FTA510. Any other mark
                              // opens its tenure.
                              const fileId = valueOf('forestFileId');
                              const target = valueOf('certificate')
                                ? markDetailPath(valueOf('timberMark'), valueOf('certificate'))
                                : fileId
                                  ? `/tenures/${encodeURIComponent(fileId)}`
                                  : null;
                              const open = () => {
                                // The detail's back link returns here, not to its usual list.
                                if (target)
                                  navigate(target, {
                                    state: originState(TIMBER_MARK_SEARCH_ORIGIN),
                                  });
                              };
                              return (
                                <TableRow
                                  {...getRowProps({ row })}
                                  key={row.id}
                                  className="fsp-search__row--selectable"
                                  onClick={open}
                                  onKeyDown={(e) => {
                                    if (e.key === 'Enter' || e.key === ' ') {
                                      e.preventDefault();
                                      open();
                                    }
                                  }}
                                  tabIndex={0}
                                  role="link"
                                >
                                  {row.cells.map((cell) => {
                                    const value = cell.value as string | null | undefined;
                                    if (
                                      cell.info.header === 'markStatusSt' ||
                                      cell.info.header === 'amendStatusSt'
                                    ) {
                                      const names =
                                        cell.info.header === 'markStatusSt'
                                          ? markStatusNames
                                          : amendStatusNames;
                                      return (
                                        <TableCell key={cell.id}>
                                          {value ? (
                                            <StatusTag
                                              status={statusLabel(value, names.get(value))}
                                              variant={statusCodeVariant(value)}
                                            />
                                          ) : (
                                            '—'
                                          )}
                                        </TableCell>
                                      );
                                    }
                                    if (
                                      cell.info.header === 'markIssueDate' ||
                                      cell.info.header === 'markExpiryDate'
                                    ) {
                                      return (
                                        <TableCell
                                          key={cell.id}
                                          className="fsp-search__cell--nowrap"
                                        >
                                          {formatCellText(formatDate(value))}
                                        </TableCell>
                                      );
                                    }
                                    return (
                                      <TableCell key={cell.id}>{formatCellText(value)}</TableCell>
                                    );
                                  })}
                                </TableRow>
                              );
                            })}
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
                  title="No timber marks found"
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

export default TimberMarkSearch;
