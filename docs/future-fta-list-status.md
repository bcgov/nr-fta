# Future FTA list: request tracker

Status of the client's "Future FTA list" requests (first tab, "REQUESTED CHANGES").
Row numbers are the spreadsheet's. Last updated 2026-12-16.

**Status key:**
🟢 Done ·
🔵 Built (works once configured) or Scripted (needs the DBA) ·
🟡 Partly done ·
⚪ Not started, or waiting on the client ·
🔴 Pushed back or deferred

DBA scripts are in [`db-changes/`](db-changes/):
- `2026-12-future-fta-list.sql`: code tables, EX rows, postponement and note-edit grants
- `2026-12-fta-520-cancel-mark-ex.sql`: batch package change for EX
- `2026-12-aac-effective-date.sql`: AAC package/function changes

| # | Request | Status | Notes / what's left |
|---|---|---|---|
| 2 | A04 renewal shows only Schedule A | ⚪ Not started | Needs a real submission or file ID to trace |
| 3 | Retire Safekeeping Agreement (S) | 🔵 Scripted | Dropdowns keep S on records that already have it. Client to confirm S leaving every deposit list is OK |
| 4 | Remove Generate Draft Permit | 🟢 Done | |
| 5 | Range: delete incorrect clients | ⚪ Not started | Decide what "delete" means |
| 6 | Marking req./instrument before issuance; drop mandatory fields | 🟡 Partly done | Zone, Compliance Method and Instrument are only required while editable. Choosing them before issuance needs somewhere to store them |
| 7 | Keep super user | 🟢 Agreed | |
| 8 | B10 without ESF: manual FUP and client | 🔴 Pushed back | Large shared-rule change |
| 9 | FUP types AG, SI | 🟢 Done | Already on TEST |
| 10 | FA 52 / FRPA 52 as file types | 🟡 Partly done | Already FUP types FA and FR. New file type pushed back |
| 11 | Cash Sale file type; retire payment methods A/M | 🔴 Pushed back | Client to say what replaces A (Sale info save defaults to A) |
| 12 | HP→HI when the postponement expires | 🔵 Built | Batch job is off by default. Needs DBA EXECUTE grant and `FTA_BATCH_CP_POSTPONEMENT_CRON`. Legacy's regional email isn't sent, only logged |
| 13 | Notes at CP/block level, any status, editable | 🟡 Partly done | Notes allowed at any status, including PE. Author or Administrator can edit once the DBA grants UPDATE on the notes table (until then an edit gives a 500). CP and block notes need new tables |
| 14 | Quota type full description | 🟢 Done | Retiring old quota types is data, once the foresters confirm |
| 22 | New status PC (Pending Closure) | ⚪ Not started | Needs a closure model (pair with 36) |
| 23 | Retire spatial per cut block | ⚪ Not started | Needs the spatial layer owner |
| 24 | B20: no effective date needed at HA | 🟢 Done | Effective date and term required at HI, not HA. Test in a deployed env: an HA tenure saved without dates gives its mark HI with blank dates |
| 25 | AAC by effective date, future-dated allowed | 🟡 Partly done | AAC tab tags "In effect" and "Future"; our lookups ignore future rows. DBA to apply the AAC script (billing, rent, Details totals). Open: require an AAC in effect before an issued status? |
| 26 | Show who submitted/rejected/issued | 🟡 Partly done | **Submitted by** and **Rejected / issued by** columns. SNC decisions show its service account; ~48 of 163 issued rows show "—". A read grant on the audit table would fill these |
| 27 | District renames | 🟢 Done | Already on TEST |
| 28 | Deposits vs GENTAX / FIT TACS | 🔴 Deferred | External integration |
| 29 | Exhibit A upload when none exists | 🔵 Built | Upload Exhibit A ported (tenure application tab). Legacy's package already creates the image row; the upload now also flags the application as having an Exhibit A, which legacy never did, so the uploaded image can be opened. Regenerate Exhibit A (legacy FTA306 and its render agent) is ported too: it redraws the Exhibit A and each feature's map through the ArcGIS print service and stores them where legacy did. It needs `FTA_EXHIBIT_A_MAP_SERVICE_URL` and `FTA_EXHIBIT_A_ARCGIS_SERVERS` set per environment. Neither has been tried against the database |
| 30 | "Sold BCTS Cat." → "Advertised BCTS Cat" | 🟢 Done | |
| 31 | B05 Payment Method | ⚪ Not started | Which code, and what it drives |
| 32 | B05/B06 waste toggle / B06 needs a block | ⚪ Not started | Needs the waste system's input |
| 33 | S01/S02 Location edits don't stick | 🟢 Done | Read-only for S01/S02 |
| 34 | Cruise Based → blocks' Waste Assessment "No" | 🟢 Done | Open blocks with no waste assessment. Un-ticking changes nothing. The save message gives a count |
| 35 | Super user changes CP district | 🟢 Done | Administrator only. Old and new district are only in an audit table we can't read; a readable trail needs a schema decision |
| 36 | Yearly batch to close finished CPs | ⚪ Not started | Needs closure criteria (pair with 22) |
| 37 | Deceased client note | ⚪ Business process | Optional Deceased tag |
| 38 | Remove the "term doesn't fit" error | 🟢 Done | Entered term kept |
| 39 | Super user: rescinded postponements, HI→HP | 🟢 Done | Administrator can add a postponement after a rescind, update a rescinded one, and save HI as HP. When the unreleased 5.10.01 package is deployed, one parameter in our call must change |
| 40 | Bill 28 volume (AAC) | ⚪ Can't assess | Need the email it refers to |
| 41 | New EX status for expired PTMs; HX reason "Contravention of the Forest Act" | 🟡 Partly done | EX: app side done; DBA adds the code rows and changes the batch package. Client to confirm cancel date and tag colour. HX reason not started |
| 42 | Link to Client system | 🔵 Built | Icon on Associated clients and mark Clients. Set `VITE_CLIENT_URL`; client to give the deep-link format |
| 43 | Owned/managed by after transfers | ⚪ Not started | Needs a definition of "resolved" |
| 44 | Retire 8 map notations | 🔵 Scripted | |
| 45 | SPECTREE description | 🔵 Scripted | "Specified Tree - Legal". Client to confirm "add to" means replace |
| 46 | Add WEATHER, COMM_SITE, HELIPAD | 🔵 Scripted | |
| 49–52 | Add RRS / BCER file sources | 🔵 Scripted | Codes are one letter: T (RRS) and G (BCER). Client to confirm the letters |
| 53–59 | Rename 6 file sources | 🔵 Scripted | In-app messages already say "Forest Tenure Administration" |

## Open questions for the client

- 3: OK for Safekeeping to leave every deposit list?
- 11: What replaces payment method A?
- 25: Require an AAC already in effect before an issued status?
- 41: Should expired marks get a cancel date? Red "cancelled" or brown "expired" tag?
- 42: Client system deep-link format, per environment?
- 45: Replace the SPECTREE description, or append to it?
- 49–52: Letters T (RRS) and G (BCER) OK?
