import { ComboBox, Select, SelectItem, type ComboBoxProps } from '@carbon/react';
import { useEffect, useLayoutEffect, useMemo, useRef, useState } from 'react';
import { createPortal } from 'react-dom';

import { clientStatus } from '@/components/StatusTag/clientStatus';
import { statusLabel } from '@/components/StatusTag/statusCodes';
import StatusTag from '@/components/StatusTag/StatusTag';
import {
  getClientLocations,
  suggestClients,
  type ClientLocation,
  type ClientSearchResult,
} from '@/services/client_search';

import './ClientComboBox.css';

import type { FC } from 'react';

/** Characters typed before the first request — shorter text matches far too much. */
const MIN_CHARS = 3;

/** Idle time before the request goes out, so a fast typist makes one call, not eight. */
const DEBOUNCE_MS = 350;

type ClientOption = {
  id: string;
  clientNumber: string;
  label: string;
  /** FOREST_CLIENT.CLIENT_STATUS_CODE; absent on a pin rebuilt from the criteria. */
  statusCode?: string;
};

const optionFrom = (c: ClientSearchResult): ClientOption => ({
  id: c.clientNumber ?? '',
  clientNumber: c.clientNumber ?? '',
  label: `${c.clientNumber ?? ''} — ${c.clientName ?? ''}${
    c.clientAcronym ? ` (${c.clientAcronym})` : ''
  }`,
  statusCode: c.clientStatusCode ?? undefined,
});

/** A location as the location field lists it: "00 — NAME, CITY", flagged when expired. */
const locationLabel = (l: ClientLocation): string => {
  const place = [l.clientLocnName, l.city].filter((v) => v && v.trim()).join(', ');
  return `${l.clientLocnCode}${place ? ` — ${place}` : ''}${l.expired ? ' (expired)' : ''}`;
};

/**
 * How the location field behaves:
 * - `optional` (searches): blank is "Any location", so a client alone matches every location;
 * - `required` (forms): a location must be chosen; a client with one location gets it;
 * - `none`: no location field, for a form that links clients rather than locations.
 */
export type ClientLocationMode = 'optional' | 'required' | 'none';

/** A suggestion in the open list: its label, then the client's status pill. */
const OptionRow: FC<{ item: ClientOption }> = ({ item }) => {
  const status = clientStatus(item.statusCode);
  return (
    <span className="client-combo__option">
      <span className="client-combo__label">{item.label}</span>
      {status && (
        <StatusTag status={statusLabel(item.statusCode, status.label)} variant={status.variant} />
      )}
    </span>
  );
};

interface ClientComboBoxProps {
  /** Unique per screen — several search screens render this field. The location is `${id}-locn`. */
  id: string;
  /** Client number criterion, as held in the search form. */
  clientNumber?: string;
  /** Client location criterion, as held in the search form. */
  clientLocnCode?: string;
  /** Client name criterion — what a typed-but-unpicked value becomes. */
  clientName?: string;
  onChange: (next: { clientNumber: string; clientLocnCode: string; clientName: string }) => void;
  /** Overrides the default hint where a screen needs to say something else. */
  helperText?: string;
  /** Overrides the "Client" label — a form may name the field for its role. */
  titleText?: string;
  invalid?: boolean;
  invalidText?: string;
  /** Disables both fields. */
  disabled?: boolean;
  /** Disables the client only, leaving the location open — a client that may not change. */
  clientDisabled?: boolean;
  /** See {@link ClientLocationMode}; `optional` by default. */
  location?: ClientLocationMode;
  /** Overrides the "Client location" label. */
  locationTitleText?: string;
  locationInvalidText?: string;
  /** Grid classes for the two cells, e.g. a search's wide cell for the client. */
  clientClassName?: string;
  locationClassName?: string;
  /**
   * The field sits in a dialog: the suggestions float over the page (Carbon's autoAlign,
   * fixed positioning) instead of opening inside the dialog's content, which would clip
   * them at its bottom edge and make it scroll.
   */
  inDialog?: boolean;
}

/**
 * Two fields in place of the client number, location and name inputs: the client, then its
 * location. The location is disabled until a client is picked and lists only that client's
 * locations.
 *
 * Two ways to use the client field, because both are real:
 *
 * <ul>
 *   <li>Pick a suggestion — that client becomes the criterion, and the name
 *       criterion is cleared so it cannot contradict it. The location field then
 *       narrows it to one location, or (in a search) leaves every location.</li>
 *   <li>Type and search without picking — the text becomes the client-name
 *       criterion, matched anywhere in the name. Searching every client whose
 *       name contains "canfor" stays possible.</li>
 * </ul>
 *
 * Suggestions come from the server: {@code FOREST_CLIENT} is far too large to
 * load into the browser, unlike the code lists behind the other dropdowns. The
 * client number or name is matched anywhere (those starting with the text come
 * first), after {@link MIN_CHARS} characters and {@link DEBOUNCE_MS} of quiet.
 */
const ClientComboBox: FC<ClientComboBoxProps> = ({
  id,
  clientNumber,
  clientLocnCode,
  clientName,
  onChange,
  helperText = 'Pick a client, or type part of a name to search every client containing it',
  titleText = 'Client',
  invalid,
  invalidText,
  disabled,
  clientDisabled,
  location = 'optional',
  locationTitleText = 'Client location',
  locationInvalidText,
  clientClassName,
  locationClassName,
  inDialog = false,
}) => {
  const [options, setOptions] = useState<ClientOption[]>([]);
  const [locations, setLocations] = useState<ClientLocation[]>([]);
  // The client the loaded locations belong to; the list is stale while it differs.
  const [locationsFor, setLocationsFor] = useState('');
  const [typed, setTyped] = useState('');
  // Bumped to remount Carbon's ComboBox, the only way to empty its text from outside.
  const [generation, setGeneration] = useState(0);
  // The picked client's status, kept for when its suggestion list is gone.
  const [picked, setPicked] = useState<{ clientNumber: string; statusCode?: string }>();
  // The pinned client's full suggestion (name, acronym, status), fetched when the field was
  // filled from saved criteria — a search restored on coming back from a record — rather than
  // by a pick, which leaves only the number.
  const [restored, setRestored] = useState<ClientOption>();
  // Guards against an earlier, slower response overwriting a later one.
  const latest = useRef(0);
  // The labels currently on offer. Carbon reports the label it writes into the
  // input after a selection through onInputChange too, and — for a click — it
  // does so BEFORE onChange, so a flag set in onChange cannot guard against it.
  // Recognising the text as one of the offered labels is order-independent.
  const offeredLabels = useMemo(() => new Set(options.map((o) => o.label)), [options]);

  // Enter picks the first suggestion, as on FSP's search. Carbon highlights a row only
  // as a key is pressed, before these suggestions have arrived, and with nothing
  // highlighted its Enter keeps the typed text as a name search instead. So the first
  // suggestion is highlighted whenever a fresh list arrives for typed text.
  const actions: ComboBoxProps<ClientOption>['downshiftActions'] = useRef(undefined);
  useEffect(() => {
    if (typed.trim().length >= MIN_CHARS && options.length > 0) {
      actions.current?.setHighlightedIndex(0);
    }
  }, [options, typed]);

  useEffect(() => {
    const text = typed.trim();
    if (text.length < MIN_CHARS) {
      setOptions([]);
      return;
    }
    const ticket = ++latest.current;
    const timer = setTimeout(() => {
      suggestClients(text)
        .then((rows) => {
          if (latest.current === ticket) setOptions(rows.map(optionFrom));
        })
        .catch(() => {
          // A failed suggest is not worth a toast — the user is mid-word, and
          // the field still works as a name search.
          if (latest.current === ticket) setOptions([]);
        });
    }, DEBOUNCE_MS);
    return () => clearTimeout(timer);
  }, [typed]);

  // The picked client's locations. A newer pick wins over a slower, older response.
  const latestLocations = useRef(0);
  useEffect(() => {
    if (!clientNumber || location === 'none') return;
    const ticket = ++latestLocations.current;
    getClientLocations(clientNumber)
      .then((rows) => {
        if (latestLocations.current !== ticket) return;
        setLocations(rows);
        setLocationsFor(clientNumber);
      })
      .catch(() => {
        if (latestLocations.current !== ticket) return;
        setLocations([]);
        setLocationsFor(clientNumber);
      });
  }, [clientNumber, location]);

  const loaded = !!clientNumber && locationsFor === clientNumber;
  const clientLocations = useMemo(() => (loaded ? locations : []), [loaded, locations]);

  // A form's only location needs no choosing: a client with one location gets it.
  useEffect(() => {
    if (
      location === 'required' &&
      loaded &&
      !clientLocnCode &&
      clientLocations.length === 1 &&
      clientNumber
    ) {
      onChange({
        clientNumber,
        clientLocnCode: clientLocations[0].clientLocnCode,
        clientName: clientName ?? '',
      });
    }
  }, [location, loaded, clientLocnCode, clientLocations, clientNumber, clientName, onChange]);

  // A client number with no suggestion to show it by: look it up once, so the field reads
  // "number — name" with its status pill, as it did when the client was picked.
  const known =
    !clientNumber ||
    options.some((o) => o.clientNumber === clientNumber) ||
    restored?.clientNumber === clientNumber;
  useEffect(() => {
    if (known || !clientNumber) return;
    let current = true;
    suggestClients(clientNumber)
      .then((rows) => {
        const match = rows.find((r) => r.clientNumber === clientNumber);
        if (current && match) setRestored(optionFrom(match));
      })
      .catch(() => {
        // The number alone still works as the criterion.
      });
    return () => {
      current = false;
    };
  }, [known, clientNumber]);

  // A pinned client shows as a selection; otherwise the field carries the name
  // criterion as plain text. Derived from the criteria, so the screen's "Clear
  // all" empties the field without this component tracking it.
  const selectedItem = useMemo(() => {
    if (!clientNumber) return null;
    return (
      options.find((o) => o.clientNumber === clientNumber) ??
      (restored?.clientNumber === clientNumber ? restored : undefined) ?? {
        id: clientNumber,
        clientNumber,
        // A pick clears the name, so a name alongside a pinned client is one a
        // form preset (updating a row) and is worth showing.
        label: `${clientNumber}${clientName ? ` — ${clientName}` : ''}`,
      }
    );
  }, [options, restored, clientNumber, clientName]);

  // Carbon owns the input's text (its ComboBox takes no value prop), so the box
  // cannot be emptied by passing empty criteria in; remounting it does. That is
  // done once, here, when the criteria are emptied from outside while this field
  // still holds text — a screen's "Clear all". The field's own clear button and
  // the user deleting their text reset `typed` in the same event, so they never
  // land here. (The key used to flip back on the next keystroke, remounting a
  // second time: the field lost focus and that first character.)
  if (!clientNumber && !clientName && typed !== '') {
    setTyped('');
    setGeneration((g) => g + 1);
  }

  // The picked client's status pill sits inside the field, beside its clear button.
  const statusCode =
    selectedItem?.statusCode ??
    (picked && picked.clientNumber === clientNumber ? picked.statusCode : undefined);
  const status = clientNumber ? clientStatus(statusCode) : undefined;
  const [field, setField] = useState<Element | null>(null);
  useLayoutEffect(() => {
    setField(document.getElementById(id)?.closest('.cds--list-box') ?? null);
  }, [id, generation]);

  const combo = (
    <ComboBox
      key={generation}
      id={id}
      titleText={titleText}
      placeholder="Client number or name"
      helperText={helperText}
      invalid={invalid}
      invalidText={invalidText}
      disabled={disabled || clientDisabled}
      autoAlign={inDialog}
      className={inDialog ? 'client-combo--floating' : undefined}
      items={options}
      downshiftActions={actions}
      itemToString={(item) => item?.label ?? ''}
      itemToElement={(item) => <OptionRow item={item} />}
      selectedItem={selectedItem}
      // The server has already filtered; filtering again would hide matches
      // whose label is composed differently from the typed text.
      shouldFilterItem={() => true}
      // Keeps text that matches no suggestion, which is what makes the
      // name-search half of this field work: without it Carbon discards the
      // typed value and the criterion would vanish on blur.
      allowCustomValue
      onInputChange={(value) => {
        const text = value ?? '';
        // Carbon reports the label it writes into the input here as well as real
        // typing, so both echoes have to be recognised and ignored:
        //   - a click reports the label BEFORE the selection handler runs, so
        //     the pin is not set yet — the text matching a suggestion on offer
        //     is what identifies it;
        //   - later echoes (blur, re-render) arrive once the pin is set, and
        //     match its label.
        // Returning before `setTyped` matters: querying for a full label would
        // come back empty, drop every suggestion, and leave the next echo
        // looking like typing — which cleared the selection a moment after it
        // was made.
        if (offeredLabels.has(text) || text === selectedItem?.label) {
          return;
        }
        setTyped(text);
        // Typing after a pick releases it: the text is a name search again.
        onChange({ clientNumber: '', clientLocnCode: '', clientName: text });
      }}
      onChange={({ selectedItem: item }) => {
        // The clear button: the text goes with the pick, without a remount.
        if (!item) setTyped('');
        setPicked(
          item ? { clientNumber: item.clientNumber, statusCode: item.statusCode } : undefined,
        );
        onChange({
          clientNumber: item?.clientNumber ?? '',
          // A new client's locations are not the old one's.
          clientLocnCode: item?.clientNumber === clientNumber ? (clientLocnCode ?? '') : '',
          clientName: '',
        });
      }}
    />
  );
  const pill =
    status && field
      ? createPortal(
          <span className="client-combo__status">
            <StatusTag status={statusLabel(statusCode, status.label)} variant={status.variant} />
          </span>,
          field,
        )
      : null;

  if (location === 'none') {
    return (
      <div className={clientClassName}>
        {combo}
        {pill}
      </div>
    );
  }

  // A preset location (a row being edited, a restored search) shows before, or even without,
  // the list that holds it.
  const current = clientLocnCode ?? '';
  const listed = clientLocations.some((l) => l.clientLocnCode === current);
  const blankText =
    location === 'optional' ? 'Any location' : clientNumber ? 'Choose a location' : '';

  return (
    <>
      <div className={clientClassName}>
        {combo}
        {pill}
      </div>
      <div className={locationClassName}>
        <Select
          id={`${id}-locn`}
          labelText={locationTitleText}
          value={current}
          disabled={disabled || !clientNumber}
          invalid={!!locationInvalidText}
          invalidText={locationInvalidText}
          onChange={(e) =>
            onChange({
              clientNumber: clientNumber ?? '',
              clientLocnCode: e.target.value,
              clientName: clientName ?? '',
            })
          }
        >
          {(location === 'optional' || !current) && <SelectItem value="" text={blankText} />}
          {current && !listed && <SelectItem value={current} text={current} />}
          {clientLocations.map((l) => (
            <SelectItem key={l.clientLocnCode} value={l.clientLocnCode} text={locationLabel(l)} />
          ))}
        </Select>
      </div>
    </>
  );
};

export default ClientComboBox;
