# Harvest Authorities: role matrix

What each role can do with harvest authorizations (cutting permits and cut
blocks), and what else in FTA it can reach. This describes the application as
it is built, not legacy. Where the application follows a legacy rule, the rule
is named in the notes.

See also [Harvest Authorities: workflows and test cases](harvest-authorities-test-cases.md).

## Contents

1. [Roles](#roles)
2. [How access is enforced](#how-access-is-enforced)
3. [Cutting permits](#cutting-permits)
4. [Cut blocks](#cut-blocks)
5. [Screens and other areas](#screens-and-other-areas)
6. [Notes](#notes)
7. [Where the rules live](#where-the-rules-live)

## Roles

| Column | Role | CSS / FAM role |
|---|---|---|
| Admin | Administrator | `FTA_ADMIN` |
| Senior | Harvest Authorization Senior Administrator | `FTA_HARVEST_AUTH_SENIOR_ADMIN` |
| District | Harvest Authorization District Administrator | `FTA_HARVEST_AUTH_DISTRICT_ADMIN` |
| Viewer | Viewer, shown for comparison | `FTA_VIEWER` |

- All three roles that can edit harvest authorizations work in **any
  district**. "District" in the role name is legacy's organization level,
  not a limit on where the user can act.
- On screen, a user has **one effective role**: the highest one they hold, in
  the order Admin, Senior, District, then the timber mark roles, then Viewer.
  The exceptions are the Apportionment and Range roles, which a user keeps
  alongside any other role.
- Senior can do everything District can. Senior also has legacy's Senior
  Admin and Feature Admin rights: terms after issue, postponements,
  conditions, suspensions, relabel and delete.

Legend: ✅ allowed · ❌ not allowed · 🔒 field is read-only · 👁 read-only ·
— no access to the screen.

## How access is enforced

| Layer | What it does |
|---|---|
| Menu and page guard | Hides menu entries and refuses pages the role can't use. Pages that exist only to make a change (assign marks, suspend blocks, relabel, edit suspension) answer **Forbidden** rather than opening read-only. |
| Screen controls | Each permit and cut block comes with a rules object from the server that says which buttons and fields are enabled for this user and record. |
| API endpoint rules | Each endpoint lists the roles allowed to call it. Any other role gets **403**, even if it skips the screen. |
| Save rules | When a save reaches the server, it checks the user's role and the record's status again. A refused change gets **400** (a message) or **409** (the record changed or its status doesn't allow it). |
| Legacy database packages | The cutting permit and cut block saves still run legacy's packages, which apply their own status-change rules. |

Test the API directly as well as the screen. The server must refuse what the
screen hides.

## Cutting permits

All edits apply to A-type tenures only. Oil and gas (A11) permits are
read-only for every role.

| Action | Admin | Senior | District | Viewer |
|---|:-:|:-:|:-:|:-:|
| View a permit and its tabs | ✅ | ✅ | ✅ | 👁 |
| Add a cutting permit to a tenure | ✅ | ✅ | ✅ | — |
| Edit and save a permit (not in EE or PE status) | ✅ | ✅ | ✅ | — |
| Change status, other than into or out of HP (see note 1) | ✅ | ✅ | ✅ | — |
| Change terms after issue: issue date, term, expiry, extension count, once status is H* other than HN | ✅ | ✅ | 🔒 | — |
| Change terms while the permit is HP | 🔒 | 🔒 | 🔒 | — |
| Extended date and reason (H* status, not HP) | ✅ | ✅ | ✅ | — |
| Area (no spatial yet, status PP, PL or PI) | ✅ | ✅ | ✅ | — |
| Purpose (A18 tenures only) | ✅ | ✅ | ✅ | — |
| Marking method and instrument (not FSJ permits) | ✅ | ✅ | ✅ | — |
| Retire (HC or HRS, no application in progress) | ✅ | ✅ | ✅ | — |
| Assign marks to blocks (FSJ permits) | ✅ | ✅ | ✅ | — |
| Specify a **new** timber mark when assigning | ✅ | ✅ | ❌ | — |
| Add or delete permit conditions | ✅ | ✅ | ❌ | — |
| Add a postponement (HI → HP) | ✅ | ✅ | ❌ | — |
| Edit or delete a postponement | ✅ any status | ✅ only while HP | ❌ | — |
| Rescind a postponement outside its term | ✅ | ❌ only within the term | ❌ | — |
| Move HP → HI (only once the postponement has expired) | ✅ | ✅ | ❌ | — |
| Suspend blocks (from the permit) | ✅ | ✅ | ❌ | — |
| Delete a permit (EE only) | ✅ | ✅ | ❌ | — |

## Cut blocks

Edits need the block's administration record, and are refused while the
block or the tenure file is PE. Oil and gas (A11) blocks are read-only.

| Action | Admin | Senior | District | Viewer |
|---|:-:|:-:|:-:|:-:|
| View a cut block | ✅ | ✅ | ✅ | 👁 |
| Add a cut block | ✅ | ✅ | ✅ | — |
| Edit and save a block | ✅ | ✅ | ✅ | — |
| Change block status (locked if the block is PE or the file is HX or HC) | ✅ | ✅ | ✅ | — |
| Rollback, suspension or cancellation status change | ✅ with District Override Reason | ✅ with District Override Reason | see note 2 | — |
| Planned gross area and start (locked once a map feature exists) | ✅ | ✅ | ✅ | — |
| Logged area, dates and SP Exempt (locked once an opening exists) | ✅ | ✅ | ✅ | — |
| Relabel (permit not retired) | ✅ | ✅ | ❌ | — |
| Suspend a block (HB, PP or PE, with no current suspension) | ✅ | ✅ | ❌ | — |
| Edit, end or delete a suspension (block in HS) | ✅ | ✅ | ❌ | — |
| Delete a block | ✅ | ✅ | ❌ | — |

## Screens and other areas

| Area | Admin | Senior | District | Viewer |
|---|:-:|:-:|:-:|:-:|
| Tenure, Harvesting Authority, Cut Block and Timber Mark searches, and their detail pages | ✅ | ✅ | ✅ | ✅ |
| Application Metrics search and export | ✅ | ✅ | ✅ | ❌ |
| Generate reports | ✅ | ✅ | ✅ | ✅ |
| Add a tenure note | ✅ | ✅ | ✅ | ❌ |
| Edit tenure details, add a tenure, or change the mark designate | ✅ | ❌ | ❌ | ❌ |
| Private marks (applications and amendments) | ✅ | 👁 | 👁 | 👁 |
| Range tenures and range units | ✅ | 👁 | 👁 | 👁 |
| Apportionment (see note 3) | ✅ | ❌ | ❌ | ❌ |
| Administration menu (audit, billing, zones, rates, mark transfer, org units) | ✅ | ❌ | ❌ | ❌ |
| Upload Submission (in development) | ✅ | ❌ | ❌ | ❌ |

## Notes

1. **HP changes.** Moving a permit into or out of HP needs Senior or Admin. A
   District user who tries gets: "Status cannot be changed from X to Y without
   Forest Senior Admin Role or BCTS Role." Even Senior can't save HP directly.
   They must use **Add postponement**, or they get "You must use the 'Add
   Postponement' button to create a new postponement."
2. **Cut block rollbacks by District.** The server asks for a District
   Override Reason only from Senior and Admin. For a District user it passes
   the change to legacy's cut block package with the senior flag set to "N",
   and that package decides whether to allow it. Its behaviour in that case
   hasn't been traced yet.
3. **Apportionment.** Only Admin and the two Apportionment roles (Apportionment
   Administrator, Apportionment Viewer) can open it. Only Admin and
   Apportionment Administrator can change records. This matches legacy: APT2
   was a separate application that only `APT_VIEWER` and `APT_EDITOR` could
   open, and legacy FTA had no Apportionment screens. A harvest user who also
   holds an Apportionment role keeps that role's access.
4. **Timber mark roles.** Timber Mark Headquarters and District
   Administrators can't change harvest authorizations. They can open the
   tenure and cutting permit detail pages that Timber Mark Search leads to,
   read-only.

## Where the rules live

| Rule | Source |
|---|---|
| Endpoint roles | `backend/src/main/java/ca/bc/gov/nrs/fta/security/ApiAuthorizationCustomizer.java` |
| Senior vs. editor checks on saves | `backend/src/main/java/ca/bc/gov/nrs/fta/security/HarvestAccess.java` |
| Cutting permit controls and status rules | `backend/src/main/java/ca/bc/gov/nrs/fta/tenure/dto/CuttingPermitRules.java` |
| Cut block controls and save checks | `backend/src/main/java/ca/bc/gov/nrs/fta/tenure/service/CutBlockRules.java` |
| New timber mark on assign | `backend/src/main/java/ca/bc/gov/nrs/fta/tenure/service/AssignMarksRules.java` |
| Pages and menu by role | `frontend/src/routes/access.ts` |
| Role display names | `frontend/src/components/Layout/HeaderPanelProfile/index.tsx` |
| Tests pinning the endpoint rules | `backend/src/test/java/ca/bc/gov/nrs/fta/security/*AuthorizationRulesTest.java`, `frontend/e2e/role-access.spec.ts` |

When any of these change, update this page in the same change.
