# Harvest Authorities guide for Senior Administrators

For **Harvesting Authority Senior Administrators**, and for
**Administrators**, who have the same harvest abilities. Harvest authorities
are the cutting permits issued under a timber tenure and the cut blocks
harvested under them. You do everything a District Administrator does, plus
the senior changes: an issued permit's terms, postponements, conditions,
suspensions, new timber marks for blocks, and deleting or re-labelling. You
can work on permits and blocks in any district.

The day-to-day district work (finding permits and blocks, adding permits and
blocks, editing them) is described in full in the Harvest Authorities guide
for District Administrators; it is repeated here so this guide stands alone.

## Getting started

Open FTA and select **Log in with IDIR**. After you sign in, the
**Welcome** page opens. Use the menu on the left to get around: the harvest
screens are under **Search** (**Harvesting Authorities**, **Cut Blocks**,
**Tenures**) and **Tenures** (**Tenure List**). Your name and role are shown
in the profile panel at the top right.

## Screens

| Menu item | Use it to |
|---|---|
| **Search › Harvesting Authorities** | Find cutting permits by district, file, permit, timber mark, client, status, dates or oil and gas details. Select a row to open the permit. |
| **Search › Cut Blocks** | Find cut blocks by district, file, permit, timber mark, block, client, status or harvest dates. Select a row to open the block. |
| **Search › Tenures** | Find a tenure, then work with its permits and blocks on the **Cutting permit / mark**, **Cut block** and **CP/CB amendments** tabs. |
| **Tenures › Tenure List** | Open a tenure directly by its **Forest File ID**. |

## Common tasks

### Find a cutting permit

1. Select **Search › Harvesting Authorities**.
2. Enter your criteria. The page needs one of these:
   - a **Timber mark** on its own. A valid mark ignores every other
     criterion.
   - a **File ID** with a **Cutting permit**, or a **File ID** with an
     **HVA ID** (not both).
   - otherwise, at least two criteria, one of which is **District**.
3. Narrow the search further with **File type**, **Cutting permit status**,
   **Client**, **Client location**, **Client type**, **Management unit**,
   **Salvage type**, **Zone**, and the **Date ranges** (**Issue date
   from/to**, **Expiry date from/to**).
4. Choose a **Sort by** order (**District**, **Client name** or **File
   type**) and select **Search**.

**District** starts with your default district, if you have one.

**File ID**, **Cutting permit**, **HVA ID** and **Timber mark** match in upper
or lower case. In **Client**, type at least three characters of a client
number or name and pick from the list. It lists clients whose number contains
the text, or whose name contains every word you type. For a person, type the
first and last name in either order; names spelled alike are listed too.
Searching without picking matches every
client whose name contains the text. **Client location** opens once you've
picked a client and lists only that client's locations; leave it at **Any
location** to match all of them.

The results list each permit's **District**, **Client name**, **Client
number**, **File type**, **File ID**, **Cutting permit** and **Timber mark**.
Select a column heading to sort by it. Select **Export results to CSV** to
download every matching row. Select a row to open the cutting permit.

For oil and gas permits, use the **Oil and gas criteria** (**Invoice
number**, **App determination number**, **Geographic identifier**,
**Purpose**, and the NTS and mapsheet fields). Tick **Only oil and gas
(restricts to file type A11)** to see only those permits. The extra columns
(**OGC number**, **NTS**, **NTS mapsheet**, **Program number**,
**Geographic identifier**) appear when that box is ticked or the **File
type** is A11.

**Clear all** empties the form. FTA remembers your criteria and last search
while the browser tab stays open.

![Search › Harvesting Authorities with results](images/ha-harvesting-authority-search.png)

### Add a cutting permit to a tenure

1. Open the tenure from **Search › Tenures** or **Tenures › Tenure List**.
2. Select the **Cutting permit / mark** tab. It lists the tenure's permits
   with their **Timber Mark**, **District**, **Status**, **Issue Date**,
   **Expiry Date**, **Extend Date** and **Salvage**.
3. Select **Add cutting permit**. The button is available on timber tenures
   (file types starting with A). You can add only an A11 (BCER) permit or a
   small scale salvage (SSS) permit under 50 m³ with no spatial data. Other
   permits come in through a submission.
4. Complete the **Add cutting permit** dialog:
   - **Cutting Permit ID**: up to 3 characters. The tenure type may allow
     fewer, and the ID can't already be in use on the tenure.
   - **District**: starts as the tenure's own organization unit when that is a district; otherwise choose one.
   - **Term (months)**: 1 to 48 months (1 to 60 for an A11).
   - **Area (Hectares) (optional)**: up to 9,999,999.9999, with up to 4
     decimal places.
   - **Geographic Location (optional)**: up to 50 characters.
   - **Compliance Method** and **Marking Instrument**. They start as full
     standard marking with a hammer. The instrument is optional only for
     method E.
   - **Salvage Type**. On an A11 it is optional. On any other tenure it is
     always SSS and can't be changed.
   - **Cascade Split (optional)**. Leave it as **District's default** unless
     told otherwise.
   - **Deciduous**, **Catastrophic** and **Cruise Based**: **No** or **Yes**.
     They start as **No**.
   On any tenure other than an A11, FTA refuses the permit if a submission
   has already sent spatial data for that cutting permit ID.
5. Select **Add cutting permit**.

FTA generates the permit's timber mark from the tenure and confirms it in the
message. The new permit starts in status **PE**.

![The Add cutting permit dialog on a tenure's Cutting permit / mark tab](images/ha-add-cutting-permit.png)

### Work with a cutting permit

Open a permit from **Search › Harvesting Authorities**, from the tenure's
**Cutting permit / mark** tab, or from a cut block. The summary at the top shows the **Cutting
Permit**, **Timber Mark**, **Forest File** (a link to the tenure), **Admin
Organization**, **Status**, the area (**Schedule B (ha)** or **Area (ha)**), **Issued** and **Expires**.
The coloured bar on its left matches the status.

The tabs are:

| Tab | What it shows |
|---|---|
| **Details** | **Permit details** (including the area, **Zone**, **Land Region** and **Geographic Location**), **Issuance conditions** (including the fee, **Within Fibre Recovery Zone**, **Deciduous**, **Catastrophic** and **Cruise Based** answers), and **Term and status** (status and status date; issue date, tenure term and expiry; extension date, reason and count). The area is **Schedule B (ha)** on file types A02, A04, A44, A28 and A29, with **Schedule A (ha)** (private land) beside it, and **Area (ha)** on the rest. |
| **Cut blocks** | The permit's blocks with their status, salvage type, harvest dates and areas. Select a block to open it. Blocks are added on the tenure's **Cut block** tab. |
| **Harvest history** | What has been billed to the permit's timber mark, by calendar year. **Print Mark Report** downloads the mark's billing as a PDF, by species and billing type. |
| **Conditions** | The permit's issuance conditions. |
| **Postponements** | The permit's harvesting postponements. |

![A cutting permit's detail page](images/ha-cutting-permit.png)

The **Details** tab may open with a message:

- "There have been suspended blocks in this cutting permit. Ensure that the
  Expiry Date is correct." when any of the permit's blocks has been
  suspended.
- "The Postponement Period has expired." when the permit is **HP** and its
  latest postponement has ended.

The action buttons at the top depend on the permit's status (see
[Statuses](#statuses)):

| Button | What it does |
|---|---|
| **Edit permit** | Change the permit's status, dates, terms and other fields. |
| **Assign marks to blocks** | Give each block one of the permit's timber marks. Shown only on Fort St. John authorizations, which carry several marks, whatever the permit's status. |
| **Suspend blocks** | Suspend several of the permit's blocks under one partition order. |
| **Retire** | Retire a permit in status HC or HRS. |
| **Delete** | Delete a permit in status EE. |

### Edit a cutting permit

1. On the permit, select **Edit permit**.
2. Change what you need in the **Edit cutting permit** dialog and select
   **Save**.

FTA locks the fields that can't change for the permit's status or your role:

- **Status** and **As of**: always editable. To postpone a permit, use **Add postponement**
  on the **Postponements** tab rather than choosing HP. A permit returns to
  **HI** only after its postponement has expired. An Administrator can also
  save an **HI** permit as **HP**.
- **District**: shown only to an Administrator, who can move the permit to
  another district (and back), for example to bill it with coastal grades.
- **Issue Date**, **Expires**, **Mark Term (years)**, **Mark Term (months)**
  and **Extension Count**: locked while the permit is **HP**. You can change
  them after the permit is issued; a District Administrator can't once it
  is past **HN**.
- **Extended Date** and **Extension Reason**: only on an issued permit (status
  starting with H) that is not **HP**. A new extended date resets the two
  **CP Extension Application Fee** answers to blank. Setting **Waived**
  to **Yes** sets **Paid** to **No**.
- **Schedule B (ha)** or **Area (ha)**: only while the permit is **PP**, **PL** or **PI** and
  has no mapped area.
- **Compliance Method** and **Marking Instrument**: not on Fort St. John
  authorizations.
- **Purpose**: shown only for file type A18.
- **Zone** takes up to 4 characters, **Management Unit Type** 1 and
  **Management Unit** 4. The area can be up to 9,999,999.9999 hectares, with
  up to 4 decimal places.
- If you leave **Expires** blank while it is open, FTA calculates it from the
  **Issue Date** and the mark term when you save.
- **Within Fibre Recovery Zone** shows **No** on a **PI** or **PE** permit
  when the answer isn't known.

The other fields (**Quota Type**, **Salvage Type**, **Zone**, **Geographic Location**,
**Land Region**, **Management Unit Type**, **Management Unit**,
**Deciduous**, **Catastrophic**, **Cruise Based** and **Within Fibre Recovery
Zone**) can be changed whenever the permit can be saved. **Catastrophic** is
required on a tenure awarded before April 1, 2006, unless you save the permit
as **EE** or **HX**. If FTA
saves the permit with warnings, they appear in the confirmation message. For
example, "Issue Date precedes file issue/award date." when the permit's
**Issue Date** is before the tenure's award date.

When you change **Cruise Based** to **Yes**, FTA sets **Waste Assessment
Required** to **No** on the permit's cut blocks that are still open and have
no waste assessment. The confirmation message says how many, for example
"Waste Assessment Required was set to No on 3 cut blocks of this
cruise-based permit." Changing it back to **No** leaves the blocks as they are.

![The Edit cutting permit dialog](images/ha-edit-cutting-permit.png)

### Add or remove a permit issuance condition

1. On the permit, open the **Conditions** tab.
2. Select **Add condition**.
3. Choose the **Permit Issuance Condition** (required; only current ones
   are listed). A **Condition Description** is
   required for OTHER and optional for the rest (up to the length shown by
   the counter).
4. Select **Add condition**.

To remove one, select its delete icon and confirm **Delete**.

### Postpone a cutting permit

1. On the permit, open the **Postponements** tab.
2. Select **Add postponement**. It is available on a permit in status **HI**
   or **HP**, issued on or after November 4, 2003, whose latest postponement
   was not rescinded. An Administrator can add one after a rescinded
   postponement too.
3. Enter the **Start** date and either an **Expiry** date or a term
   (**Term (years)**, **Term (months)**). When the permit already has a
   postponement, **Start** begins as the day after the latest one expires.
   Once the permit has more than one postponement, **Start** is locked.
4. Select **Save**, then **Save** again when FTA asks "You are about to
   CREATE a NEW postponement period. Are you sure?" (or, for a change, "You
   are about to UPDATE a postponement period. Are you sure?").

The permit moves to status **HP** and its expiry date is pushed out. The
table keeps each postponement's **Previous CP Expiry**, **Postponement Start**,
**Postponement Expiry**, **Term** and whether it was **Rescinded**.

To change or remove a postponement while the permit is **HP**, use the
**Update postponement** (edit) or **Delete postponement** icon on its row.
In **Update postponement**, tick **Rescinded** to rescind it. A Senior
Administrator can rescind a postponement only during its term; an
Administrator can rescind it at any time. An Administrator can also update
a postponement on an **HI** permit, including one that was rescinded:
clearing **Rescinded** puts the permit back in **HP**.

![A cutting permit's Postponements tab](images/ha-postponements.png)

### Retire or delete a cutting permit

- **Retire** is available when the permit is **HC** or **HRS**, is not
  already retired, and has no application in progress. Confirm **Retire**.
  The **Retired** date then shows on the **Details** tab.
- **Delete** is available on a permit in status **EE**. Confirm **Delete**.
  FTA returns you to the tenure.

### Assign timber marks to blocks

On a Fort St. John authorization:

1. On the permit, select **Assign marks to blocks**.
2. To give every block the same mark, choose it under **Assign mark to all
   blocks** and select **Assign mark to all**.
3. To set marks block by block, choose a **Timber Mark** on each row of the
   **Blocks** table and select **Save assignments**.

You can also type a mark in **Specify New Timber Mark** (up to 6
characters) to give a block a new mark.

### Suspend several blocks on a permit

1. On the permit, select **Suspend blocks**.
2. Under **Suspension details**, enter the **Suspension Partition Code**,
   **Suspension Order Number** (digits only, up to 10), **Suspension Start
   Date** and **Suspension End Date**. All four are required.
3. Under **Blocks**, tick **Suspend** on each block, or tick **Suspend all
   eligible blocks**. Blocks in status **HB**, **PE**, **PI** or **PP** that
   have never been suspended can be chosen.
4. Select **Suspend blocks**.

The blocks move to status **HS** and FTA returns you to the permit.

![The Suspend Blocks page for a cutting permit](images/ha-suspend-blocks.png)

### Find a cut block

1. Select **Search › Cut Blocks**.
2. Enter any of **District**, **Zone**, **File ID**, **Cutting permit**,
   **Timber mark**, **Cut block**, **Client**, **Client location**, **Block
   status**, **Managed by file**, **Managed by cutting permit** (needs a
   **Managed by file**), and **Harvest date from/to**.
3. Choose a **Sort by** order (**District**, **Client name** or **File ID**)
   and select **Search**.

The results list each block's **District**, **Client name**, **Client
number**, **File ID**, **Cutting permit**, **Timber mark**, **Cut block**,
**Block status**, **Start date** and **End date**. Select **Export results to
CSV** to download them, and select a row to open the block.

![Search › Cut Blocks with results](images/ha-cut-block-search.png)

### Add or delete a cut block on a tenure

1. Open the tenure and select the **Cut block** tab. It lists every block on
   the tenure. When the tenure has several permits, filter the list by
   cutting permit. Any block suspensions are listed below the blocks under
   **Cut block suspensions**.
2. Select **Add cut block**. Blocks can be added to any cutting permit on a
   B05, B06 or B07 tenure. On a B04, the permit needs a purpose of SS or a
   salvage type; on other tenures, a salvage type. Blocks can't be added
   while the permit is **PE**.
3. In the **Add cut block** dialog, choose the **Cutting permit**, enter the
   **Cut Block** (up to 10 characters), **Planned Gross Area (ha)**,
   **Planned Net Area (ha)**, **SP Exempt** (starts as **No**) and **Waste
   Assessment Required**, plus any optional fields. **Waste Assessment
   Required** can be left blank, except on B05, B06 and B07 tenures, which
   need **Yes** or **No**.
4. Select **Add cut block**.

The block starts in status **PP** under the permit's timber mark. For
salvage blocks the planned areas must be under one hectare, and the planned
net area can't be more than the planned gross area.

To delete a block, open the actions menu at the end of its row, select
**Delete**, enter a **Deletion comment** and select **Delete cut block**.
A block can't be deleted while it is **PE**, when its permit is retired, or
when other systems refer to it. After deleting, regenerate the Exhibit A and
send a copy to the licensee, as the message reminds you.

### Review cut block amendments

On the tenure's **CP/CB amendments** tab, each amended block shows its
**Total Amend to Net (ha)**, **Total Amend to Gross (ha)** and **Total Amend
to Cruise (m³)**. Select **Amend details** to see the block's amendments,
and **All amended blocks** to go back. Where an amendment has a feature
image, select **View** in its **Feature Image** column to open it. The tab is
otherwise read-only. A block's own **Amendments** tab shows the same list.

### Work with a cut block

Open a block from **Search › Cut Blocks**, a permit's **Cut blocks** tab, or
the tenure's **Cut block** tab. The summary shows the **Block**, **Cutting
Permit** (a link to the permit), **Forest File**, **Timber Mark**,
**Status**, **Organization Unit**, **Gross Area** and **Net Area**.

The tabs are:

| Tab | What it shows |
|---|---|
| **Details** | The **Block** tile (status, opening, SP exempt, cut management, waste, partition order, fire details, approval and issue dates, description), the **Areas and dates** tile (planned and logged areas and dates) and the **Timber mark** tile. |
| **Amendments** | Each amendment of the block. Amendment 0 is the original. |
| **Suspensions** | The block's partition order suspensions. |

![A cut block's detail page](images/ha-cut-block.png)

### Edit a cut block

1. On the block's **Details** tab, select **Edit block** on the **Block**
   tile, or **Edit areas and dates** on the **Areas and dates** tile.
2. Make your changes and select **Save**.

The edit buttons are shown only when the block can be edited: not while the
block or its tenure file is **PE**.

Some fields lock depending on the block:

- **Status** can't change while the block is **PE**, or when its file is
  **HX** or **HC**.
- **District Override Reason** appears when you change the status in a way
  that needs one (for example, moving a block back to an earlier status,
  suspending it or cancelling it). It is then required, up to 60
  characters.
- **Planned Gross (ha)** and **Planned Start** are locked when the block has
  a mapped area.
- **Logged Area (ha)**, **Logged Start**, **Logged Complete** and **SP
  Exempt** are locked when the block has an opening.
- A block in status **LC** needs a logged area, and the **Logged Complete**
  date is required when you change the status to **LC**.
- **Waste Assessment Req'd** offers a blank choice, **Yes** and **No**.
- A code you change (such as **Status** or **Cut Management**) must still be
  current; FTA refuses an expired one.

### Re-label a cut block

1. On the block's **Block** tile, select **Re-label**.
2. Enter the **New Label** (up to 10 characters) and a **Relabel Reason**.
3. Select **Save**.

Re-label is not available while the file is **PE** or once the permit is
retired, and FTA refuses blocks that other systems refer to. After
re-labelling, create a new Exhibit A and send a copy to the licensee, as the
message reminds you.

### Suspend a cut block or change its suspension

1. On the block, select **Suspend**. It is shown for a block in status
   **HB** or **PP** that has never been suspended, when the block could
   otherwise be edited.
2. Enter the four **Suspension details** (as for [suspending several
   blocks](#suspend-several-blocks-on-a-permit)) and select **Suspend
   block**. The block moves to **HS**.

While the block is **HS**, select **Edit suspension** instead (shown on
the same condition). You can then:

- **Save suspension**: save changes to the suspension details.
- **End suspension**: choose the **Post-Suspension Cut Block Status** (**HS**
  included) and end the suspension.
- **Delete suspension**: remove it. The block returns to the status it had
  before it was suspended.

Tick **Change all blocks within tenure …, CP … and order …** to apply the
change to every block suspended under the same order.

## Statuses

The screens show each status as its code and description, for example
**HI - Issued**. The colour of the tag shows the status's stage. These are the
statuses that change what you can do:

| Status | Description | What it means in FTA |
|---|---|---|
| **PE** | Pending Electronic | Where a new cutting permit starts. Nothing on a PE permit or block, or on a block of a PE tenure file, can be edited, and blocks can't be added to it. A permit's blocks in PE can still be suspended with **Suspend blocks**. |
| **PP** | Proposed | A permit's area can still be changed. A new cut block starts here. A PP block can be suspended. |
| **PL** | Planned TSL | A permit's area can still be changed. |
| **PI** | Pending Issuance | A permit's area can still be changed. A permit's PI blocks can be suspended with **Suspend blocks**. |
| **HN** | Issued but Not Printed | A District Administrator can still change the permit's terms. |
| **HI** | Issued | Only you (not a District Administrator) can change the permit's terms. The permit can be postponed. |
| **HB** | Approved for Harvesting | A block in HB can be suspended. |
| **HS** | Suspended | The block's suspension can be edited, ended or deleted. |
| **HP** | Harvesting Postponement | Set by **Add postponement**. Terms and extensions are locked. The permit returns to **HI** after the postponement expires. |
| **LC** | Logging Complete | A block in LC needs a logged area. |
| **HC** | Closed | The permit can be retired. A block's status can't change while its file is HC. |
| **HRS** | Harvesting Rights Surrendered | The permit can be retired. |
| **HX** | Cancelled | A block's status can't change while its file is HX. |
| **EE** | Entered In Error | The permit can't be edited, but you can delete it. |

Issued permits (statuses starting with H) can have an **Extended Date**,
except while they are **HP**. Other codes, such as **DD** Disallowed by
District or **HD** Harvesting Deferred, appear in the status lists but don't
change what you can do on these screens.

Oil and gas permits (file type A11) are read-only for everyone.

## What you can do

You and Administrators can do everything below, on permits and blocks in any
district. The last column shows what a District Administrator can do, so you
know what they will ask you for.

| Task | Senior Administrator, Administrator | District Administrator |
|---|---|---|
| Search permits and cut blocks; open their details | Yes | Yes |
| Add a cutting permit; edit a permit | Yes | Yes |
| Change a permit's terms after issue; status changes into or out of HP | Yes | No |
| Retire a permit | Yes | Yes |
| Delete a permit | Yes | No |
| Add or delete conditions | Yes | No |
| Add, update or delete postponements | Yes | No |
| Rescind a postponement outside its term | Administrator only | No |
| Update a rescinded postponement, or add one after it; save HI as HP | Administrator only | No |
| Change a permit's district | Administrator only | No |
| Assign marks to blocks | Existing or new marks | Existing marks |
| Add a cut block; edit a cut block | Yes | Yes |
| Delete or re-label a cut block | Yes | No |
| Suspend blocks; edit, end or delete a suspension | Yes | No |
