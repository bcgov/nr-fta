# Harvest Authorities: workflows and test cases

Five workflows that Harvest Authorization administrators perform in FTA, with
the validation each one applies and test cases that exercise it. The messages
quoted are the ones the application returns today.

Examples use tenure `A12345` and cutting permit `12`. Substitute real TEST data
when you run them.

## Contents

1. [Add a cutting permit to a tenure](#1-add-a-cutting-permit-to-a-tenure)
2. [Edit a cutting permit through its lifecycle](#2-edit-a-cutting-permit-through-its-lifecycle)
3. [Postpone a cutting permit (HI ↔ HP)](#3-postpone-a-cutting-permit-hi--hp)
4. [Add a cut block, then report it logged complete (LC)](#4-add-a-cut-block-then-report-it-logged-complete-lc)
5. [Suspend blocks under a partition order, then end the suspension](#5-suspend-blocks-under-a-partition-order-then-end-the-suspension)
6. [More workflows to cover](#more-workflows-to-cover)

## Roles

| Role | Short name used below |
|---|---|
| Harvest Authorization District Administrator | District Admin |
| Harvest Authorization Senior Administrator | Senior Admin |
| Administrator (`FTA_ADMIN`) | Administrator |

Senior Admins and Administrators can do everything a District Admin can, in
any district. The role table in each workflow shows where they differ. The
full list is in the [role matrix](harvest-authorities-role-matrix.md).

## How validation is applied

Every workflow validates in the same four layers. A test case may exercise any
of them.

| Layer | Where | What happens |
|---|---|---|
| 1. Availability | Screen | Buttons and fields the user's role or the record's status doesn't allow are hidden or read-only. |
| 2. Field checks | Form | Required fields, lengths and number ranges are checked as the user types or saves. |
| 3. Server rules | Backend | Every rule is checked again. All problems come back together in one message (HTTP 400). Role or status refusals come back as "not allowed" (HTTP 403 or 409). |
| 4. Legacy rules | Database | Legacy PL/SQL rules run last (for example the CP ID format and timber mark generation). Some saves succeed with **warnings**, shown in the confirmation message. |

When testing layer 3, call the API directly as well as through the screen.
The server must refuse what the screen hides.

---

## 1. Add a cutting permit to a tenure

| | |
|---|---|
| **Who** | District Admin, Senior Admin, Administrator |
| **Where** | Tenure › **Cutting permit / mark** tab › **Add cutting permit** |
| **Result** | Permit created in status **PE**; FTA generates its timber mark |

**Steps**

1. Open the tenure from **Search › Tenures** or **Tenures › Tenure List**.
2. Select the **Cutting permit / mark** tab, then **Add cutting permit**.
3. Complete the dialog and select **Add cutting permit**.

**Validation**

- The button shows only on timber tenures (file type starting with A). The
  server refuses any other: "Cutting permits can be added only to a timber
  tenure (file type A…)."
- Required:
  - **Cutting Permit ID** (up to 3 characters);
  - **District**;
  - **Term**;
  - **Compliance Method**;
  - **Marking Instrument**, except for method E.
- **Term:** 1–48 months, or 1–60 for an A11.
- **Area:** optional, 0 to 9,999,999.9999 hectares.
- **Codes:** must be current.
- **CP ID format:** checked by the legacy database procedure `FTA_EDIT_CP_ID`. What it allows depends on the tenure type.
- **Salvage type:** an A31 is always SSS. A salvage forest licence must use SSS.

**Test cases**

| ID | Scenario | Expected result |
|---|---|---|
| HA-1.1 | Valid: CP `12`, district DCK, term 24, full standard marking, hammer | Saved; the message names the new timber mark; status **PE** |
| HA-1.2 | CP ID blank | "Cutting Permit ID is mandatory." |
| HA-1.3 | CP ID `ABCD` | "Cutting Permit ID can be at most 3 characters." |
| HA-1.4 | CP ID containing I or O, on a tenure type that takes letters | "Cutting Permit ID cannot contain I or O." |
| HA-1.5 | CP ID already used on the tenure | Refused by the database check (ID in use) |
| HA-1.6 | Term 49 on a non-A11 tenure | "Term must be 1 to 48 months — a cutting permit's term cannot be more than 4 years." |
| HA-1.7 | Term 60 on an A11 tenure | Saved |
| HA-1.8 | Compliance Method E, Marking Instrument blank | Saved (instrument optional for E) |
| HA-1.9 | Compliance Method other than E, Marking Instrument blank | "Marking Instrument is mandatory." |
| HA-1.10 | Salvage forest licence, Salvage Type blank | "Salvage type for this CP must be SSS if the Forest Licence is for salvage (SNRFL)." |
| HA-1.11 | Area 10,000,000 | "Area must be between 0 and 9,999,999.9999 hectares." |
| HA-1.12 | Several errors at once (blank CP ID and term 0) | All messages shown together |
| HA-1.13 | Tenure with no mark designate | "Mark Designate missing — the tenure needs a mark designate before a CP can be added." |
| HA-1.14 | Non-timber tenure (for example a B-type), API called directly | "Cutting permits can be added only to a timber tenure (file type A…)." |

---

## 2. Edit a cutting permit through its lifecycle

| | |
|---|---|
| **Who** | District Admin (limited), Senior Admin, Administrator |
| **Where** | Cutting permit › **Edit permit** |
| **Result** | Permit saved; warnings, if any, in the confirmation message |

**Steps**

1. Open the permit from **Search › Harvesting Authorities**, the tenure's
   **Cutting permit / mark** tab, or a cut block.
2. Select **Edit permit**, change what you need, and select **Save**.

**Validation:** what is locked depends on the permit's **status** and the
user's **role**.

| Field or action | Rule |
|---|---|
| **Status** and **As of** | Always editable, except moving into **HP** (use **Add postponement**) or out of it before the postponement expires |
| **Issue Date**, **Expires**, **Mark Term**, **Extension Count** | Locked while **HP**. A District Admin can't change them once the permit is past **HN**; a Senior Admin can |
| **Extended Date**, **Extension Reason** | Only on an issued permit (status starting with H) that isn't **HP** |
| **Schedule B (ha)** / **Area (ha)** | Only while **PP**, **PL** or **PI**, and the permit has no mapped area |
| **Catastrophic** | Required on tenures awarded before April 1, 2006, unless saving as **EE** or **HX** |
| Blank **Expires** | Calculated from the **Issue Date** and mark term on save |
| Whole permit | Not editable when **EE** or **PE**, or for oil and gas (A11) permits |

**Test cases**

| ID | Scenario | Expected result |
|---|---|---|
| HA-2.1 | District Admin moves a permit **PP → PI → HN** | Each save succeeds |
| HA-2.2 | District Admin edits the term on an **HN** permit | Saved |
| HA-2.3 | District Admin on an **HI** permit | Term fields read-only; a direct API call gets "You may not change … on this permit." |
| HA-2.4 | Senior Admin changes **Expires** on an **HI** permit | Saved |
| HA-2.5 | **Issue Date** before the tenure's award date | Saved with warning "Issue Date precedes file issue/award date." |
| HA-2.6 | **Expires** cleared, Issue Date 2026-01-01, mark term 2 years | **Expires** calculated as 2028-01-01 |
| HA-2.7 | **Extended Date** on a **PI** permit | Field not available |
| HA-2.8 | New **Extended Date** on an **HI** permit | Saved; both CP Extension Application Fee answers reset to blank |
| HA-2.9 | Extension fee **Waived** set to **Yes** | **Paid** becomes **No** |
| HA-2.10 | **PP** permit with a mapped area | Area read-only |
| HA-2.11 | Pre-2006 tenure, **Catastrophic** blank, saved as **HI** | "Catastrophic is mandatory." |
| HA-2.12 | Same tenure, saved as **HX** | Saved |
| HA-2.13 | Open an **EE** or **PE** permit | No **Edit permit** button |
| HA-2.14 | Open an A11 (oil and gas) permit | Read-only for every role |
| HA-2.15 | **HP** chosen in the status list | "You must use the 'Add Postponement' button to create a new postponement." |

---

## 3. Postpone a cutting permit (HI ↔ HP)

| | |
|---|---|
| **Who** | Senior Admin, Administrator (not District Admin) |
| **Where** | Cutting permit › **Postponements** tab |
| **Result** | Permit moves to **HP**; its expiry is pushed out |

**Steps**

1. On the permit, open the **Postponements** tab and select **Add postponement**.
2. Enter **Start** and either an **Expiry** date or a term (**Term (years)**,
   **Term (months)**).
3. Select **Save**, then **Save** again to confirm.
4. Later, use the row's edit or delete icon to update, rescind or delete it.

**Validation**

- **Add postponement** is available only when all of these hold:
  - the permit is **HI** or **HP**;
  - it was issued on or after November 4, 2003;
  - its latest postponement was not rescinded.
- **Start** is required, plus either **Expiry** or a term.
- With an existing postponement, **Start** defaults to the day after the latest one expires. With more than one, **Start** is locked.
- FTA asks for confirmation: "You are about to CREATE a NEW postponement
  period. Are you sure?" (or "…UPDATE a postponement period…").
- **Rescinding:** a Senior Admin can rescind only during the postponement's term. An Administrator can rescind at any time.
- **Back to HI:** the permit can return to **HI** only after the postponement has expired.

**Test cases**

| ID | Scenario | Expected result |
|---|---|---|
| HA-3.1 | Senior Admin, **HI** permit issued 2015, start today, term 1 year, confirmed | Status **HP**; expiry pushed out; the row shows **Previous CP Expiry** |
| HA-3.2 | District Admin opens the tab | No **Add postponement** button |
| HA-3.3 | Permit issued 2002-06-01 | "Harvesting Postponed can only be applied to Cutting Permit applications issued on or after Nov 4, 2003." |
| HA-3.4 | Permit in **HN** | Not available: "A Cutting Permit status can only be changed to HP if it is currently in HI status or has not been previously deferred." |
| HA-3.5 | **Start** blank | "Postponement start date is mandatory." |
| HA-3.6 | **Start** given, no **Expiry** and no term | "Postponement expiry date or term is mandatory." |
| HA-3.7 | Second postponement | **Start** pre-filled with the day after the first ends |
| HA-3.8 | Senior Admin rescinds after the term has ended | "A postponement can only be rescinded during its term." |
| HA-3.9 | Administrator rescinds after the term has ended | Allowed |
| HA-3.10 | Latest postponement was rescinded; add another | "A Cutting Permit status can only be changed to HP if a previous postponement has not been rescinded." |
| HA-3.11 | **HP → HI** while the postponement is still running | "The Cutting Permit can not be placed into the HI status until the postponement period has expired." |
| HA-3.12 | **HP** permit whose postponement has ended | Details tab shows "The Postponement Period has expired."; **HP → HI** allowed |

---

## 4. Add a cut block, then report it logged complete (LC)

| | |
|---|---|
| **Who** | Add and edit: District Admin, Senior Admin, Administrator. Delete and re-label: Senior Admin, Administrator |
| **Where** | Tenure › **Cut block** tab › **Add cut block**; then the block's **Details** tab |
| **Result** | Block created in **PP** under the permit's timber mark; later moved to **LC** |

**Steps**

1. Open the tenure, select the **Cut block** tab, then **Add cut block**.
2. Choose the **Cutting permit**, enter the block details, and select
   **Add cut block**.
3. Later, open the block and use **Edit block** or **Edit areas and dates**
   to set the logged area and dates and move it to **LC**.

**Validation when adding**

- **Where blocks can be added:**
  - any permit on a B05, B06 or B07 tenure;
  - on a B04, only a permit with purpose SS or a salvage type;
  - on other tenures, only a salvage permit.
- **Not while:** the permit or its file is **PE**, or its mark is in the Inbox.
- **Required:**
  - **Cut Block** (up to 10 characters);
  - **Planned Gross Area (ha)**;
  - **Planned Net Area (ha)**;
  - **SP Exempt**;
  - **Waste Assessment Required**, but only on B05, B06 and B07 tenures.
- **Areas:** planned net area can't exceed planned gross area. Salvage blocks need both planned areas under one hectare.

**Validation when editing**

- **Planned Gross** and **Planned Start** lock when the block has a mapped
  area. The logged fields and **SP Exempt** lock when it has an opening.
- **LC** needs a logged area and a **Logged Complete** date. The start must be
  before the complete date.
- Moving the status backwards, or suspending or cancelling, needs a **District
  Override Reason** (up to 60 characters).
- Changed codes must still be current.
- No editing while the block or its file is **PE**. The status can't change while the file is **HX** or **HC**.

**Test cases**

| ID | Scenario | Expected result |
|---|---|---|
| HA-4.1 | B07 tenure, block `1`, gross 10, net 9.5, SP Exempt No, waste Yes | Saved; block **PP** under the permit's mark |
| HA-4.2 | Non-salvage permit on an A-type tenure | "Blocks may only be added to the salvage cp(s) or to B04s and B07s with a purpose of SS." |
| HA-4.3 | Permit in **PE** | "No updates can be performed on this file when the status is PE." |
| HA-4.4 | Permit's mark in the Inbox | "You cannot add blocks to a mark that is currently in the Inbox." |
| HA-4.5 | Net 11, gross 10 | "Planned net area must be less than or equal to planned gross area." |
| HA-4.6 | Salvage permit, gross 1.5 | "For salvage blocks the planned gross area must be less than one hectare." |
| HA-4.7 | B05 tenure, **Waste Assessment Required** blank | "Waste Assessment Required is mandatory." |
| HA-4.8 | **Cut Block** of 11 characters | "Cut Block must not exceed 10 characters." |
| HA-4.9 | Edit to **LC** with no logged area | "Actual Logged Area (ha) is required if status is LC." |
| HA-4.10 | Edit to **LC** with no complete date | "Complete Date is mandatory." |
| HA-4.11 | Logged start after logged complete | "Start Date must be less than Complete Date." |
| HA-4.12 | Status moved backwards (HB → PP), no reason | **District Override Reason** appears; blank gives "District Override Reason is mandatory." |
| HA-4.13 | Block with a mapped area | **Planned Gross** and **Planned Start** read-only |
| HA-4.14 | District Admin opens a block's row menu | No **Delete**; a Senior Admin sees **Delete**, which needs a **Deletion comment** |
| HA-4.15 | Senior Admin deletes a block in **PE** | "A block in status PE cannot be deleted." |
| HA-4.16 | Senior Admin deletes a block whose permit is retired | "The block's cutting permit is retired." |
| HA-4.17 | Senior Admin re-labels block `1` to `1A` | Saved; the message reminds to regenerate the Exhibit A and send it to the licensee |

---

## 5. Suspend blocks under a partition order, then end the suspension

| | |
|---|---|
| **Who** | Senior Admin, Administrator (not District Admin) |
| **Where** | Cutting permit › **Suspend blocks**; then the block's **Edit suspension** |
| **Result** | Chosen blocks move to **HS**; later the suspension is ended or deleted |

**Steps**

1. On the permit, select **Suspend blocks**.
2. Enter the **Suspension Partition Code**, **Suspension Order Number**,
   **Suspension Start Date** and **Suspension End Date**.
3. Tick **Suspend** on each block, or tick **Suspend all eligible blocks**,
   and select **Suspend blocks**.
4. Later, on a suspended block, select **Edit suspension**, then:
   - **Save suspension** to save changes;
   - **End suspension** with a post-suspension status;
   - **Delete suspension** to remove it.

**Validation**

- **Eligible blocks:** status **HB**, **PE**, **PI** or **PP**, never suspended before.
- **Suspension details:**
  - all four are required;
  - the order number is digits only, up to 10;
  - the partition code must be current.
- **On save:**
  - at least one block must be chosen;
  - the server re-checks that each chosen block is on this permit and still eligible.
- **Ending:** ending needs a post-suspension status. Ending for every block under an order needs the new order number saved first.
- **Deleting:** the block returns to its status from before the suspension.

**Test cases**

| ID | Scenario | Expected result |
|---|---|---|
| HA-5.1 | Senior Admin suspends two **HB** blocks, order `12345`, valid dates | Both **HS**; back on the permit, the Details tab warns "There have been suspended blocks in this cutting permit. Ensure that the Expiry Date is correct." |
| HA-5.2 | District Admin opens the permit | No **Suspend blocks** button |
| HA-5.3 | Order number `12A` | "Suspension Order Number must be a number of at most 10 digits." |
| HA-5.4 | Partition code blank | "Suspension Partition Code is mandatory." |
| HA-5.5 | End date blank | "Suspension End Date is mandatory." |
| HA-5.6 | No blocks ticked | "No changes made." |
| HA-5.7 | Block suspended before | Not offered in the list |
| HA-5.8 | Another user suspended the block first (stale page) | "A selected block is not on this permit or can no longer be suspended." |
| HA-5.9 | **End suspension** with no post-suspension status | "Post Suspension Status is mandatory." |
| HA-5.10 | **End suspension** → **HB** | Block back to **HB** |
| HA-5.11 | **Delete suspension** on a block suspended from **PP** | Block back to **PP** |
| HA-5.12 | "Change all blocks within tenure …, CP … and order …" ticked with an unsaved new order number, then **End suspension** | "Save the new order number before ending the suspension for all blocks." |

---

## More workflows to cover

Candidates for a second batch:

- **Permit issuance conditions.** Senior Admin and Administrator. OTHER needs a description, and expired codes are refused: "Permit Issuance Condition (…) is an expired code."
- **Retire or delete a permit.**
  - **Retire:** permit in **HC** or **HRS**, with no application in progress.
  - **Delete:** **EE** only, by a Senior Admin.
- **Assign timber marks to blocks.** Fort St. John authorizations only. A District Admin can use existing marks; a Senior Admin can also create new ones (up to 6 characters).
- **Harvesting Authorities and Cut Blocks search.** The criteria rules:
  - a timber mark alone;
  - **File ID** with **Cutting permit** or **HVA ID** (not both);
  - otherwise two criteria including **District**.

The user guides describe each screen in full:

- [Harvest Authorities guide for District Administrators](manual/harvest-authorities-district.md)
- [Harvest Authorities guide for Senior Administrators](manual/harvest-authorities-senior.md)
