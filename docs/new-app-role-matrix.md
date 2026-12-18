# New FTA: role and permission matrix

What each role can do in the new FTA application, by screen and by action.
This describes the application as built. For legacy, see
[Legacy FTA: role and permission matrix](legacy-role-matrix.md). For harvest
authorizations in more detail (fields, statuses), see
[Harvest Authorities: role matrix](harvest-authorities-role-matrix.md).

## Contents

1. [Roles](#1-roles)
2. [How access is enforced](#2-how-access-is-enforced)
3. [Menu](#3-menu)
4. [Functions by area](#4-functions-by-area)
5. [Legacy profile → new role](#5-legacy-profile--new-role)
6. [Tests that pin the matrix](#6-tests-that-pin-the-matrix)
7. [Gaps and open questions](#7-gaps-and-open-questions)

## 1. Roles

| Column | Role (on screen) | CSS / FAM role | Scope |
|---|---|---|---|
| Admin | Administrator | `FTA_ADMIN` | Everything. Can be granted for a district (`FTA_ADMIN_DISTRICT-DCC`); the district limits only range, range billing, rents and fees, and the audit report (see G7) |
| HA Sr | Harvesting Authority Senior Administrator | `FTA_HARVEST_AUTH_SENIOR_ADMIN` | Any district |
| HA Dist | Harvesting Authority District Administrator | `FTA_HARVEST_AUTH_DISTRICT_ADMIN` | Any district ("District" is legacy's org level, not a limit) |
| TM HQ | Timber Mark Headquarters Administrator | `FTA_TIMBER_MARK_HEADQUARTERS_ADMIN` | Any district |
| TM Dist | Timber Mark District Administrator | `FTA_TIMBER_MARK_DISTRICT_ADMIN` | Any district |
| Rng HQ | Range Headquarters Administrator | `FTA_RANGE_HEADQUARTERS_ADMIN` | Every district |
| Rng Dist | Range District Administrator | `FTA_RANGE_DISTRICT_ADMIN` | Edits range files in its FAM districts; unscoped = every district |
| APT Adm | Apportionment Administrator | `FTA_APT_ADMIN` | Apportionment only, any org unit |
| APT View | Apportionment Viewer | `FTA_APT_VIEWER` | Apportionment only, read |
| Viewer | Viewer | `FTA_VIEWER` | Read only |

Roles are defined in `backend/…/security/RoleConstants.java`, `dto/Role.java`,
`frontend/src/context/auth/types.ts` and the display names in
`components/Layout/HeaderPanelProfile/index.tsx`.

**One effective role on screen.** A user who holds several roles sees the
screens of the highest one only, in this order: Admin, HA Sr, HA Dist, TM HQ,
TM Dist, Viewer, Rng HQ, Rng Dist, APT Adm, APT View
(`frontend/src/context/auth/authUtils.ts:157-176`). The exceptions are the
**Range** and **Apportionment** roles, which are kept alongside any other
role. The backend has no such rule: it honours every role the user holds (see G2).

Legend: ✅ allowed · ❌ not allowed · 👁 view only · ⚠️ allowed with conditions (see notes)

## 2. How access is enforced

- **Backend URL rules** decide which roles may call each endpoint, by path and
  HTTP method: `backend/…/security/ApiAuthorizationCustomizer.java`. The first
  matching rule wins. All reads not otherwise listed are for Admin, Viewer,
  HA Sr and HA Dist; all writes not otherwise listed are for **Admin only**.
- **Record rules** decide what's possible on a given record (status, file type,
  senior vs district, author). The backend computes them, the screen reads them
  to enable buttons and fields, and the write service checks them again
  (`CuttingPermitRules`, `CutBlockRules`, `CutBlocksRules`, `SuspensionRules`,
  `MarkEditRules`, `NotesRules`, `RangeFileAccess`, and others).
- **Frontend pages and menu** come from `frontend/src/routes/access.ts` and
  `routePaths.ts`. A page the role can't open is not in the menu, and typing its
  address shows Forbidden.
- **Unlike legacy**, buttons the user can't use are **disabled**, not
  error-on-click. There is no org-level (H/R/D/T) or "own district" rule except
  for range and the Admin district grant.

## 3. Menu

| Menu item | Admin | HA Sr | HA Dist | TM HQ | TM Dist | Rng HQ | Rng Dist | APT Adm | APT View | Viewer |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| **Search** › Tenures | ✅ | ✅ | ✅ | ✅ | ✅ | ❌ | ❌ | ❌ | ❌ | ✅ |
| Search › Harvesting Authorities | ✅ | ✅ | ✅ | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | ✅ |
| Search › Timber Marks | ✅ | ✅ | ✅ | ✅ | ✅ | ❌ | ❌ | ❌ | ❌ | ✅ |
| Search › Cut Blocks | ✅ | ✅ | ✅ | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | ✅ |
| Search › Application Metrics Export | ✅ | ✅ | ✅ | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ |
| Search › Clients, Management Units | ✅ | ✅ | ✅ | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | ✅ |
| **Tenures** › Tenure List | ✅ | ✅ | ✅ | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | ✅ |
| Tenures › Upload Submission | ✅ | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ |
| **Private Marks** › Application List | ✅ | ✅ | ✅ | ✅ | ✅ | ❌ | ❌ | ❌ | ❌ | ✅ |
| **Range** › Range Tenure Search | ✅ | ✅ | ✅ | ❌ | ❌ | ✅ | ✅ | ❌ | ❌ | ✅ |
| Range › Manage Zone, billing (680, 685, 686, 690, 695), Rates and Fees, Archive Tenures | ✅ | ❌ | ❌ | ❌ | ❌ | ✅ | ❌ | ❌ | ❌ | ❌ |
| **Apportionment** › Management Units, Licences, Linkages, Reports | ✅ | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | ✅ | ✅ | ❌ |
| **Administration** › Audit Report, Annual Rents and Fees, Timber Mark Transfer | ✅ | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ |

Pinned by `frontend/e2e/role-access.spec.ts:83-168`.

## 4. Functions by area

### 4.1 Searches and exports

| Function | Admin | HA Sr | HA Dist | TM HQ | TM Dist | Rng HQ | Rng Dist | APT | Viewer |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| Tenure search and export | ✅ | ✅ | ✅ | ✅ | ✅ | ❌ | ❌ | ❌ | ✅ |
| Timber mark search and export | ✅ | ✅ | ✅ | ✅ | ✅ | ❌ | ❌ | ❌ | ✅ |
| Harvesting authority, cut block, client, management unit search and export | ✅ | ✅ | ✅ | ❌ | ❌ | ❌ | ❌ | ❌ | ✅ |
| Range tenure search and export | ✅ | ✅ | ✅ | ❌ | ❌ | ✅ | ✅ | ❌ | ✅ |
| Application Metrics Export | ✅ | ✅ | ✅ | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ |

### 4.2 Tenure and its tabs

Range roles open only the tabs a range file shares (associated files, clients,
applications, notes); the APT roles open none.

| Function | Admin | HA Sr | HA Dist | TM HQ | TM Dist | Rng HQ / Dist | Viewer | Record rule |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|---|
| View tenure and tabs | ✅ | ✅ | ✅ | ✅ | ✅ | 👁 shared tabs | ✅ | — |
| Add new tenure | ✅ | ❌ | ❌ | ❌ | ❌ | ✅ range types | ❌ | Range: district must be one the role edits |
| Details: Save, Retire, Delete | ✅ | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | Status and file type (`TenureDetailsRules`) |
| Change / assign mark designate | ✅ | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | `ChangeMarkDesignateRules` |
| Associated files: add, delete | ✅ | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | `AssocFilesRules` |
| Associated clients: add, update, delete | ✅ | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | Not PA/PE, not private mark, file-level authority (`AssocClientsRules`) |
| AAC: add, update, delete | ✅ | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | Timber tenure file types (`AacRules`) |
| Sale info: save | ✅ | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | `SaleInfoRules` |
| Tenure application: Issue Permit | ✅ | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | `TenureAppRules.canIssue` |
| Tenure application: details and metrics (FTA952), Export | 👁 | 👁 | 👁 | 👁 | 👁 | 👁 | 👁 | — |
| Tenure application: metrics Save, Place on hold, Edit / End / Delete hold (FTA952/953) | ✅ | ✅ | ✅ | ❌ | ❌ | ❌ | ❌ | `TenureAppMetricsRules` (hold gates); packages check overlaps |
| Tenure application: View Exhibit A | ✅ | ✅ | ✅ | ✅ | ✅ | ⚠️ Dist only | ✅ | An image of type PDF or JPG (`TenureAppRules.canViewExhibitA`) |
| Tenure application: Upload Exhibit A | ✅ | ✅ | ❌ | ❌ | ❌ | ❌ | ❌ | Not REJ, not regenerating; not assigned to MSRM; no unresolved conflicts (`TenureAppRules`) |
| Tenure application: Regenerate Exhibit A | ✅ | ✅ | ❌ | ❌ | ❌ | ❌ | ❌ | Legacy FTA306: the same roles and conditions as Upload, plus every feature having a shape; not map notations. Rendered in the background; needs `FTA_EXHIBIT_A_MAP_SERVICE_URL` / `FTA_EXHIBIT_A_ARCGIS_SERVERS` (`TenureAppExhibitARegenService`) |
| Tenure application: Map view | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | Legacy's Map View (FTA950 row, FTA952 feature row): opens MapView zoomed to the application's extent (a C01 file's chart feature's; on Details/Metrics, the feature's). Disabled when `VITE_MAPVIEW_URL` is not set |
| Tenure application: Feature image (FTA305), from Details/Metrics' Submission details and CP/CB amendments' block view | ✅ | ✅ | ✅ | ✅ | ✅ | ⚠️ Dist only | ✅ | Legacy's FTA305 row is FTA304's. A stored image of type PDF (downloaded) or JPG (shown). Range District reaches it through Details/Metrics only (no CP/CB amendments tab) |
| Tenure application: Download Final Permit, Adjudication Report | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | Final permit: ISS only. Only documents in this app's store; DMS links are refused with a message |
| TL blocks: retire, unretire | ✅ | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | `TlBlockRules` |
| Notes: add | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ❌ | — |
| Notes: edit | ✅ any | ⚠️ own | ⚠️ own | ⚠️ own | ⚠️ own | ⚠️ own | ❌ | Author only, or Admin (`NotesRules`) |
| Harvest history, CP/CB amendments, Print Mark Report | 👁 | 👁 | 👁 | 👁 | 👁 | ❌ | 👁 | — |
| Upload submission (check) | ✅ | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | — |

### 4.3 Cutting permits (harvesting authorities)

Record rules: `CuttingPermitRules`. Nothing is editable on oil and gas (A11)
or non-A file types. "Senior" = Admin or HA Sr.

| Function | Admin | HA Sr | HA Dist | TM HQ / Dist | Viewer | Record rule |
|---|:-:|:-:|:-:|:-:|:-:|---|
| View permit | ✅ | ✅ | ✅ | 👁 (no conditions, postponements, blocks) | ✅ | — |
| Add permit (from the tenure) | ✅ | ✅ | ✅ | ❌ | ❌ | Timber tenure |
| Save | ✅ | ✅ | ⚠️ | ❌ | ❌ | Not EE/PE. Issued terms (H*, not HN) only for senior; HP locked for everyone |
| Status to or from HP | ✅ | ✅ | ❌ | ❌ | ❌ | Saving HP directly: Admin only, from HI, issued on or after 2003-11-04 |
| Change district | ✅ | ❌ | ❌ | ❌ | ❌ | Where Save is allowed |
| Delete | ✅ | ✅ | ❌ | ❌ | ❌ | Status EE |
| Retire | ✅ | ✅ | ✅ | ❌ | ❌ | HC/HRS, not retired, no application in progress |
| Conditions: add, delete | ✅ | ✅ | ❌ | ❌ | ❌ | Where Save is allowed |
| Postponement: add | ✅ | ✅ | ❌ | ❌ | ❌ | HI/HP, issued on or after 2003-11-04; after a rescind, Admin only |
| Postponement: update, delete | ✅ | ⚠️ | ❌ | ❌ | ❌ | HA Sr only while HP; Admin any status |
| Rescind outside the postponement's term | ✅ | ❌ | ❌ | ❌ | ❌ | — |
| Assign marks to blocks | ✅ | ✅ | ⚠️ | ❌ | ❌ | FSJ permits only; specifying a new timber mark is senior only |
| Cut block suspensions (many blocks) | ✅ | ✅ | ❌ | ❌ | ❌ | Blocks HB/PE/PI/PP with no suspension; any permit status |

### 4.4 Cut blocks

Record rules: `CutBlockRules`, `CutBlocksRules`, `SuspensionRules`.

| Function | Admin | HA Sr | HA Dist | TM | Viewer | Record rule |
|---|:-:|:-:|:-:|:-:|:-:|---|
| View block | ✅ | ✅ | ✅ | ❌ | ✅ | — |
| Add block (tenure's cut block tab) | ✅ | ✅ | ✅ | ❌ | ❌ | File not PE; a permit that takes it (salvage or B05–B07, not PE, has a primary timber mark) |
| Save | ✅ | ✅ | ⚠️ | ❌ | ❌ | Has its admin row, block not PE, not A11, file not PE. Status rollback: senior, with a reason |
| Delete | ✅ | ✅ | ❌ | ❌ | ❌ | Block not PE, permit not retired |
| Relabel | ✅ | ✅ | ❌ | ❌ | ❌ | Permit not retired |
| Suspend block | ✅ | ✅ | ❌ | ❌ | ❌ | Block HB/PP, no suspension |
| Edit, end, delete suspension | ✅ | ✅ | ❌ | ❌ | ❌ | Block HS |

### 4.5 Private marks

Record rules: `MarkEditRules`. Headquarters rules apply to Admin and TM HQ;
district rules to TM Dist (when the user holds neither of the other two).

| Function | Admin / TM HQ | TM Dist | HA Sr / HA Dist | Viewer | Notes |
|---|:-:|:-:|:-:|:-:|---|
| View list and marks, snapshot PDF | ✅ | ✅ | 👁 | 👁 | — |
| New application | ✅ (starts PI) | ✅ (starts PA) | ❌ | ❌ | — |
| Save | ⚠️ | ⚠️ | ❌ | ❌ | HQ: HI/HX/EX/PI/PA/HN; B15/B16 view only. District: own PA application, marking codes, or HX/EX → HI |
| Land index: add, update, delete | ⚠️ | ❌ | ❌ | ❌ | Not at HX/EX/DV/DD |
| Clients: add, update, delete | ⚠️ | ⚠️ | ❌ | ❌ | HQ at HI/PI/PA; district on its own PA application |
| Request amendment | ⚠️ | ⚠️ | ❌ | ❌ | HI, has a timber mark, none outstanding |
| Approve or disallow amendment | ⚠️ | ❌ | ❌ | ❌ | An amendment is outstanding |
| Submit to HQ | ❌ | ⚠️ | ❌ | ❌ | PA with a main licensee |
| Add note | ✅ | ❌ | ❌ | ❌ | — |
| Print certificate | ⚠️ | ⚠️ | ❌ | ❌ | Status H* or EX. District print also issues HN → HI. Signed by the approver of the last accepted amendment, else the activating user |
| Timber Mark Transfer | Admin only | ❌ | ❌ | ❌ | Administration menu |

A user who holds HA Sr or HA Dist **and** a timber mark role gets the harvest
role on screen, so private mark editing is hidden from them, though the backend
would accept it (G2).

### 4.6 Range

"Editable" = `RangeFileAccess`: Admin (unscoped, or scoped to the file's
district), Rng HQ, or Rng Dist for its districts.

| Function | Admin | Rng HQ | Rng Dist | HA Sr / Dist | Viewer | Record rule |
|---|:-:|:-:|:-:|:-:|:-:|---|
| Search, view range tenure and history | ✅ | ✅ | ✅ | 👁 | 👁 | — |
| Add range tenure | ✅ | ✅ | ⚠️ | ❌ | ❌ | District must be editable |
| Tenure tab: Save, Retire, Cancel Replacement, special conditions | ✅ | ✅ | ⚠️ | ❌ | ❌ | Editable. File type: senior any time, Rng Dist only at P/PA. District field: Admin only |
| Clients: assign, transfer | ✅ | ✅ | ⚠️ | ❌ | ❌ | Editable, no pending application |
| Usage: save, copy | ✅ | ✅ | ⚠️ | ❌ | ❌ | Editable; not while an application is pending |
| Land base: add, update, remove | ✅ | ✅ | ⚠️ | ❌ | ❌ | Editable |
| Shared tabs: files, clients (FTA920), applications | ✅ | 👁 | 👁 | 👁 | 👁 | — |
| Notes | ✅ | ✅ | ✅ | ✅ | ❌ | As tenure notes |
| Manage Zone: view, add | ✅ | ✅ | ❌ | ❌ | ❌ | Add: administers the district |
| Archive Tenures | ✅ | ✅ | ❌ | ❌ | ❌ | Every affected district administered |
| Billing 680, 685, 686, 690 | ✅ | ✅ | ❌ | ❌ | ❌ | Scoped Admin: own districts only |
| Billing 695 Invoice Preview | ✅ | ✅ | ❌ | ❌ | ❌ | No district check (G8) |
| Rates and Fees: view / save | ✅ | ✅ | ❌ | ❌ | ❌ | Save: unscoped Admin or Rng HQ |

### 4.7 Apportionment

| Function | Admin | APT Adm | APT View | Others |
|---|:-:|:-:|:-:|:-:|
| View management units, licences, commitments, partitions, linkages; reports (CSV/ZIP) | ✅ | ✅ | ✅ | ❌ |
| Add, change, delete any of them | ✅ | ✅ | ❌ | ❌ |

No org-unit scoping.

### 4.8 Administration

| Function | Admin | Others | Notes |
|---|:-:|:-:|---|
| Audit Report | ✅ | ❌ | District-scoped Admin: its districts only |
| Annual Rents and Fees Preparation | ✅ | ❌ | Scoped to the Admin grant; rollup only unscoped |
| Timber Mark Transfer | ✅ | ❌ | — |
| Batch jobs (no screen) | ✅ | ❌ | API only |

## 5. Legacy profile → new role

The suggested mapping for moving users. Legacy decided headquarters vs
district by the user's org level, which the new app has no equivalent of, so
the timber mark roles depend on where the person works.

| Legacy profile | New role | Notes |
|---|---|---|
| `FTA_SUPER_USER` | Administrator | Unscoped |
| `FTA_RTEB_HEADQUARTERS` | Administrator | Headquarters timber tenure staff |
| `FTA_SENIOR_ADMIN_STAFF`, `FTA_FEATURE_ADMIN` | Harvesting Authority Senior Administrator | Plus a timber mark role if they did private marks |
| `FTA_ADMIN_STAFF`, `FTA_DIST_FOREST_TECH` | Harvesting Authority District Administrator | Tenure tab edits are Admin only in the new app |
| Private marks at HQ (org level H) | Timber Mark Headquarters Administrator | — |
| Private marks at a district (org level D) | Timber Mark District Administrator | — |
| `FTA_FPB_HEADQUARTERS` | Range Headquarters Administrator | — |
| `FTA_DIST_RANGE_TECH` | Range District Administrator | Scope to their districts in FAM |
| `FTA_VIEW_ONLY` | Viewer | — |
| `FTA_BCTS_OFFICE` | *To decide* | No BCTS rules in the new app |
| `FTA_DIST_MAP_TECH`, `FTA_MSRM_STAFF` | *To decide* (likely Viewer) | Their inbox and Exhibit A work is retired |
| `FTA_OIL_GAS_COMMISION`, `FTA_REC_HEADQUARTERS`, `FTA_REC_STAFF` | *None* | Oil and gas and recreation are not in the new app |
| `FTA_XML`, `FTA_WEB_SERVICE` | *None* | Service accounts |
| APT2 `APT_EDITOR` / `APT_VIEWER` | Apportionment Administrator / Viewer | — |

## 6. Tests that pin the matrix

- **URL rules (MockMvc):** `backend/src/test/java/ca/bc/gov/nrs/fta/security/`:
  `HarvestAuthorizationRulesTest`, `AptAuthorizationRulesTest`,
  `RangeAuthorizationRulesTest`, `RangeClientsAuthorizationRulesTest`,
  `RangeTenureTabAuthorizationRulesTest`, `TenureNotesAuthorizationRulesTest`,
  `MarkReportDesignateAuthorizationRulesTest`,
  `ApplicationMetricsAuthorizationRulesTest`, `TenureAppMetricsAuthorizationRulesTest`,
  `TenureAppDocumentsAuthorizationRulesTest`, `MapFeatureImageAuthorizationRulesTest`,
  `BatchAdminAuthorizationRulesTest`,
  `OrgUnitDefaultAuthorizationRulesTest`.
- **Scopes:** `RangeAccessTest`, `TokenRolesTest`,
  `RoleScopeScopedDistrictsTest`, `RangeFileAccessTest`.
- **Record rules:** `CuttingPermitRulesTest`, `CutBlockRulesTest`,
  `MarkEditRulesTest`, `NotesRulesTest`, `MarkDetailControllerDistrictUserTest`.
- **End to end:** `frontend/e2e/role-access.spec.ts` (menus, route guards,
  harvest actions, single effective role).

## 7. Gaps and open questions

- **G1. Timber mark writes are untested by role.** No test checks
  TM HQ / TM Dist against the `/api/fta/marks/*` write rules.
- **G2. The screen shows less than the API allows.** The screen uses one
  effective role, but the backend honours every role held. For example, a user
  with HA Sr and TM HQ sees no private mark editing, though the backend
  would accept it. This is by design, but it's worth knowing when assigning
  several roles.
- **G3. Two permit writes may not re-check their record rule.** Assign marks
  (FSJ only) and Cut block suspensions appear to rely on the button and the URL
  role, not a server-side `CuttingPermitRules` check. Needs confirming.
- **G4/G5. Stale comments.** `ApiAuthorizationCustomizer`'s Javadoc omits the
  range roles' note rights; `access.ts` `canEditMarks` and `MarkEditRules`
  Javadoc understate TM Dist's rights. The code is right.
- **G7. A district-scoped Admin is limited only in range, billing, rents and
  fees and audit.** Tenure, permit, block, mark and APT writes ignore the
  district.
- **G8. Invoice Preview (695) has no district check**, unlike 680/685/686/690.
- **G9. `POST /api/reports/**` is allowed but nothing serves it.**
- **G10. Batch jobs have no screen.**
- **Open: BCTS, map tech and MSRM users** (section 5) need a decision.
- **Open: legacy own-district rules are gone.** Legacy limited many saves to
  the user's own district or region (legacy matrix section 6). The new app
  limits by district only for range and the Admin district grant.

---

*Compiled 2026-12-08 from `ApiAuthorizationCustomizer.java`, `access.ts`,
`routePaths.ts` and the record rule classes.*
