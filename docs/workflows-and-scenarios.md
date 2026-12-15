# FTA workflows and scenarios

The regular business flows that run through Forest Tenure Administration (FTA),
grouped by the part of the application they live in, with the scenarios each
one has to handle. Use it to check coverage, to plan testing and to talk
through a flow with the business.

**Sources**

| Key | Source |
|---|---|
| RAM | *Resource Administration Manual*, v2.6+ (last updated November 2026). Page numbers are the manual's footers. |
| SUP | *SUP Administration Guide – Issuance*, v3.08 (July 2026). |
| Help | Legacy FTA online help, `fta-archive/fta/source/ear/src/main/webapp/help/FTA_Online_Help/Online_Help/` (screen ids such as FTA902). |
| Guide | This app's user guides in [`docs/manual/`](manual/README.md). |

**How to read a flow**

- **Where** says where each step happens: a screen in this app (**Area ›
  Screen › Tab**), **SNC** (spatial clearance and approval, which replaced
  legacy's Inbox), **ESF** (electronic submission), or **off-system** (letters,
  signatures, EDRMS, GenTax, GBMS, CLIENT, SharePoint).
- **Scenarios** lists the normal path first (✓), then the variants and edge
  cases a tester or analyst should walk through.
- Steps marked *off-system* are listed only so the flow reads end to end; FTA
  doesn't do them.
- Status codes are listed in [Appendix A](#appendix-a-status-codes).

**Not covered here, on purpose:** the legacy Inbox (FTA300 series; approvals
are in SNC), Recreation (moved to a separate application), road sections
(FTA131/133/906/907, no screens in this app) and the help's retired "Print CP
approval".

---

## Contents

1. [Cross-cutting checks](#1-cross-cutting-checks)
2. [Searches](#2-searches)
3. [Tenure records](#3-tenure-records)
4. [Electronic submissions and tenure applications](#4-electronic-submissions-and-tenure-applications)
5. [Cutting permits and cut blocks](#5-cutting-permits-and-cut-blocks)
6. [Licences to cut (B05, B06, B07)](#6-licences-to-cut-b05-b06-b07)
7. [Special Use Permits (S01, S02)](#7-special-use-permits-s01-s02)
8. [Other permits: Christmas tree, free use, woodlot](#8-other-permits-christmas-tree-free-use-woodlot)
9. [Timber sales: sale info](#9-timber-sales-sale-info)
10. [AAC](#10-aac)
11. [Associated clients and associated files](#11-associated-clients-and-associated-files)
12. [Timber marks and private marks](#12-timber-marks-and-private-marks)
13. [Annual rent and billing](#13-annual-rent-and-billing)
14. [Deposits and closure](#14-deposits-and-closure)
15. [Transfers and deceased clients](#15-transfers-and-deceased-clients)
16. [Range](#16-range)
17. [Apportionment (APT)](#17-apportionment-apt)
18. [Oil and gas (A11)](#18-oil-and-gas-a11)
19. [Administration and reports](#19-administration-and-reports)
- [Appendix A: status codes](#appendix-a-status-codes)
- [Appendix B: gaps and open questions](#appendix-b-gaps-and-open-questions)

---

## 1. Cross-cutting checks

These run inside many of the flows below. They are written once here.

### 1.1 Check the client is in good standing

**When:** before any issue, amendment, extension or transfer. **Who:** district
or region admin. **Source:** RAM pp.45, 48–49, 87–88.

1. *Off-system, CLIENT:* the client exists and is not suspended; the address is
   current. Not registered: send the Client Information Form (FS1377), then add
   them.
2. *Off-system, BC Registry:* a company is in good standing, with no overdue
   annual report.
3. *Off-system, GenTax:* Forestry › Account Standing shows nothing 31+ days
   overdue. Check GenTax as well as CLIENT, because CLIENT may not be suspended
   yet.
4. Not in good standing: notify the client and hold the application.

**Where in FTA:** **Search › Clients** shows the client's status.

**Scenarios**
- ✓ Client active, no debt → continue.
- Client suspended in CLIENT → stop.
- Client active in CLIENT, but overdue in GenTax → stop.
- Client suspended in error → Finance clears it; retry.
- Company officers listed in the registry without signing authority → a signing
  matrix is needed.

### 1.2 Add a note

**When:** after every amendment, rent change, transfer, deposit release,
closure, surrender, rescindment and deceased-client update. **Where:**
**Tenures › Tenure › Notes**. **Source:** RAM p.16; Help `Tenure/fta970.htm`.

- The user and timestamp are captured. Notes can't be edited or deleted once
  saved.
- The tenure shows that notes are attached.

### 1.3 Sign and distribute a document (off-system)

Template from SharePoint → licensee signature (witnessed) where the document is
dually signed → DDM/DM signature → distribute (licensee, First Nations, Tenures
Forester, BC Assessment for SUPs) → file in EDRMS. The FS3 is the amendment form
for dually signed documents; a letter is enough for Ministry-only documents or
client-requested changes (RAM pp.56–60).

---

## 2. Searches

**Where:** **Search ›** Tenures, Harvesting Authorities, Cut Blocks, Timber
Marks, Clients, Management Units, Range Tenures, Application
Metrics. **Source:** Help `Search/fta001`–`fta007`; Guide (each guide's "Find…"
tasks).

| Flow | Typical scenario |
|---|---|
| Find a tenure | Org unit + file type + status, e.g. all HI A20s in a district. Wildcards on File ID and client name. |
| Find expiring permits to close | Timber Mark Search and Tenure Search filtered by status and an Expiry Date "To" (RAM pp.101–103; see 5.8). |
| Find a client's active tenures | Client number + status HI (deceased-client and transfer flows). |
| Find a cutting permit or mark | A full timber mark on its own is enough; other criteria are then ignored. |
| Find a cut block | District + licensee or file. |
| Find private marks only | Any private-mark criterion (certificate, land district, primary detail) limits results to private marks. |
| Export results | Every search has an export. |
| Application metrics | Hold and turnaround figures on tenure applications. |

**Scenarios**
- ✓ A narrow search returns rows; Details opens the record, and Back returns to
  the same results.
- Broad search (only an org unit) → large result set; paging and sort still
  work.
- Region-administered types (A01, A02, A06, A27–A31) found by a district
  search: they belong to the region, as in legacy.
- Status pills read `CODE - Description` in every table.

---

## 3. Tenure records

### 3.1 Add a tenure manually (non-ESF)

**Where:** **Tenures › Add tenure**, then the tenure's **Details** tab. **Who:**
Administrator. **Source:** Help `Tenure/fta010.htm` and `File_Type/*`; RAM
pp.113–115 (B07).

1. Choose the file type; the form shows that type's fields.
2. Enter mandatory fields. For B07: Zone, Submit Spatial Later, Purpose, Quota
   Type, Compliance Method and Instrument, Payment Method (A automatic invoice,
   C cash, M manual invoice).
3. Save → status PA (or as entered). Record the file number on the paper
   application (off-system).

**Scenarios**
- ✓ B07 non-ESF: add → PI → HI by hand once the document is signed (6.1).
- Cash sale B07 → file number starts with **D**; normally ≤ 50 m³.
- Region-only types (A01, A41, A02, A03, A06, A25, A28, A29, A30) and BCTS-only
  types (U1, U2): in legacy only those org levels could create them.
- B05 → Geographic Location is mandatory.
- F05 (recreation) can't be created here; ESF only.

### 3.2 Update tenure details and status

**Where:** **Tenures › Tenure › Details**. **Source:** Help `File_Type/*`; RAM
pp.16–27.

1. Edit → change fields allowed for the type and status → Save.
2. Status moves follow Appendix A. ESF-submitted files change status
   automatically; FTA-only files are changed by hand.

**Rules and scenarios**
- ✓ Correct a zone or purpose on an HI tenure.
- Moving to HI or HA needs spatial data and a main licensee.
- PE (electronic submission pending): status is locked.
- HI/HA: effective date, term and expiry are protected. A district override
  (senior role) can change them, with a mandatory override reason, and is
  audited (see 19.2).
- HX, HC, EE: Save is off.
- PE status: nothing can be saved.
- Road SUP (special use code 19): read-only; "update in Resource Road System".
- F types other than F05: read-only; F05 only in PI/HI.
- Geographic Location: editable on B02, B04–B07, B20–B23, private-mark types and
  S01/S02 without spatial; read-only on S01/S02 with a spatial map feature;
  hidden in status PA.
- HC: add a note giving the reason (amalgamation, transfer, no logging).
- Dates on the record: **Effective** (original term start), **As of** (DDM
  signature date, may be entered by hand), **Initial Expiry**, **Current
  Expiry**, **Replaced Date**.

### 3.3 Correct or remove a record entered in error

**Where:** **Tenures › Tenure › Details** (status EE) and delete. **Source:**
RAM pp.17–27.

- ✓ A file created but not needed → EE → delete.
- Disallowed application whose information must be kept → DD (district), DR
  (region), DV (Victoria, private marks) instead of EE.
- Pending information kept for later → PD.

### 3.4 Put a tenure on hold for a dispute

**Where:** Details status. AP (appeal pending) while the legal appeal,
litigation or trespass dispute runs → back to HI/HC when resolved. **Source:**
RAM p.17.

### 3.5 Retire a tenure or permit

**Where:** Retire action on the tenure or cutting permit. Sets a retirement date
so the spatial layer no longer shows it as active (BCGW). **Source:** RAM
pp.101–104.

- ✓ After HC.
- After HRS: if Retire refuses, set HC → Retire → set back to HRS (RAM p.104).

---

## 4. Electronic submissions and tenure applications

### 4.1 Process an ESF submission through to issue

**Where:** ESF → SNC (clearance, conflicts, approval) → **Tenures › Tenure ›
Tenure application** (Issue). **Who:** district authorizations staff, Geomatics.
**Source:** RAM pp.16, 93; Help `Tenure/fta950/952`, `Inbox/*` (legacy rules).

1. The client submits through ESF → tenure number generated, status PE.
2. Geomatics clears the Exhibit A and resolves conflicts in SNC.
3. Approved in SNC.
4. Issue on the **Tenure application** tab → status HI automatically. HI links
   the CP or mark to scaling and billing.

**Scenarios**
- ✓ New CP or licence: issued → HI. A new block arrives as PP.
- Amendment submission: approved → amendment status APP; area changes applied.
- SUP road: approval sets Schedule B area = Σ(length × width).
- Exhibit A needs regenerating → Geomatics regenerates; replace the printed map.
- Exhibit A not cleared → approval blocked.
- Rejected district pre-created file → back to PA, same file ID.
- Application on hold → appears in **Search › Application Metrics** hold figures.

### 4.2 Upload a submission (BCeID submitters)

**Where:** **Submissions › Upload**. Check mode validates without saving.
**Source:** this app (ESF/FTASVC port).

- ✓ Valid file → accepted, number returned.
- Check mode → validation messages only.
- Invalid XML or business rule failure → rejected with messages.

### 4.3 Approve and print an Exhibit A

**Where:** SNC (approve); **Tenure application** tab (view or download).
Off-system: attach it to the document. **Source:** RAM p.93.

- Rule: the document's expiry can't go past an associated document's expiry
  (e.g. its SUP).

---

## 5. Cutting permits and cut blocks

**Where:** **Tenures › Tenure › Cutting permit / mark** and **Cut block** tabs,
the cutting permit and cut block pages, **Search › Harvesting Authorities** and
**Cut Blocks**. **Roles:** Harvest Senior or District Administrator,
Administrator. Step-by-step screens are in the
[senior](manual/harvest-authorities-senior.md) and
[district](manual/harvest-authorities-district.md) guides.

### 5.1 Issue a cutting permit (ESF)

**Source:** RAM pp.94–96; Help `Tenure/fta902.htm`.

1. The licensee submits CP and block spatial through ESF.
2. Exhibit A cleared and approved in SNC → issued → CP HI, blocks PP.
3. *Off-system:* CP template, DM signature (Ministry-only), distribute.

**Rules and scenarios**
- ✓ New CP on a forest licence, with its own timber mark.
- Term on the document, at most 4 years (5 for A11 after 2003-11-03).
- Issue and expiry dates must fall within the licence term. An issue date
  before the licence's award date gives a warning.
- Status H* needs an expiry date or a term.
- Mark Designate missing on A01, A41, A03, A02, A25–A29 → error.
- Applies to CFA, forest licences, FLTC, TL, TFL and woodlots.
- Pre-existing CP without a manual Exhibit A → enter location and area to reach
  HI.

### 5.2 Add a cutting permit or cut block by hand

**Where:** **Cutting permit / mark** tab › Add; **Cut block** tab › Add.
**Source:** Guide.

- ✓ Add a block to a ONE CP from a Notice of Commencement (5.3).
- Single-mark tenures have no CP list.

### 5.3 Record a Notice of Commencement block on a woodlot ONE CP

**Source:** RAM pp.96–99.

1. Close any active CPs on the woodlot first; the ONE CP covers the whole area.
   Choose the pre- or post-2003-11-04 CP template.
2. For each Notice of Commencement:
   - Check the CP's salvage type is SSS (small scale salvage).
   - **Cut block** tab › Add, using the exact block name from the notice.
   - Planned gross and net 0.6 ha; start date from the notice; SP exempt No.
   - Description: `SSS WL 1 CP CB Net=…, Gross=… [location]`.
   - Save → status PP → HB → Save.

**Scenarios**
- ✓ A new notice adds one block.
- Notice ticked "do not add to FTA" → no block.
- Restart after more than 3 months idle → restart date only.

### 5.4 Extend a cutting permit

**Where:** cutting permit page › Edit: **Extended Date** and **Reason**.
**Source:** RAM pp.100, 107–108; Help `fta902`.

1. Written application and fee (or fee-waiver request) → good standing (1.1) →
   DM decides.
2. Approved: letter, DDM signs. Enter the Extended Date and Reason → Save.
3. Refused: letter; start closure (5.8).

**Rules and scenarios**
- ✓ One extension, at most 1 year.
- Can't exceed the licence term or 4 years in total.
- Fee waived by the Regional Executive Director only if the cause was beyond the
  holder's control; the waiver is requested within 30 days.
- Licensee owes the Crown → no extension.
- Extended Date only in an issued (H*) status; not before the issue or expiry
  date; Reason only with an Extended Date.
- A11: limited to the master licence's term and 5 years from issue.

### 5.5 Amend a cutting permit

**Where:** cutting permit page; **AAC** tab if the AAC changes; Notes.
**Source:** RAM pp.101, 108–109; Help `fta905`.

1. *Off-system:* amendment letter (DM/DDM). No FS3, because the CP is
   Ministry-signed. Revised page or Exhibit A as needed.
2. Update the CP; add a note.
3. AAC change → enter the new AAC with **Save** (not Update) so history is kept
   (10.1).

**Scenarios**
- ✓ Revised page with an effective date.
- Remove blocks from a CP (spatial or non-spatial) → separate procedure, not in
  the manual (Appendix B).
- Electronic amendment → shows in **CP/CB amendments** with its map link.

### 5.6 Postpone a cutting permit

**Where:** cutting permit page › Postponements › Add. **Source:** RAM pp.104,
106, 109–110; Guide (senior).

1. Licensee's request letter → recommendation → postponement letter (Forest Act
   s.52.11(1)).
2. Status **HP**; postponement start date (letter's effective date) and **either**
   term **or** expiry (up to 2 years) → Save. The other value and the new
   expiry are calculated.

**Calculation scenarios to test**
- Postponement expiry = start + term − 1 day. The month part of the term is
  estimated: 1 y 3 m 10 d shows as 1 y 4 m. Postponement count +1.
- **CP never extended:** mark term = old term + postponement term; expiry =
  issue date + new term; original mark term unchanged.
- **CP already extended:** mark term and expiry unchanged; original mark term =
  term + extensions; extended date = issue + (original term − 1 day) +
  postponement term; extension count unchanged.
- Second postponement on the same CP.
- Issued before 2003-11-04 → can't be postponed.
- HP only from HI, or if never deferred; HP → HI only after the postponement
  expires; a rescinded postponement blocks a new HP.

### 5.7 Rescind a postponement

**Where:** cutting permit page › the current postponement › update.
**Source:** RAM pp.105, 110.

1. Tick **Rescind**; clear the term; postponement expiry = rescind date → Save.
   The CP expiry recalculates.
2. Note: "CP xxx Postponement Rescinded effective …". *Off-system:* letter
   (s.52.11(6)); tell the region the new expiry, for rates.

**Scenarios**
- ✓ Rescind date = letter date, today or earlier, and not before the
  postponement start.
- Rescinding outside the postponement's term → only the super-user override.
- Several postponements → the new expiry builds on the previous one, not the
  original.

### 5.8 Close an expired cutting permit

**Source:** RAM pp.101–103; Help `fta902`, `fta903`.

1. Find expired permits (Section 2).
2. Waste: each block's waste assessment status is **BIS** (billing issued).
   Otherwise report to Timber Pricing.
3. Blocks: each block is **LC** or **S**. Otherwise ask the licensee to update
   RESULTS, or force the block: status LC, logged area 0, complete date today.
4. CP status **HC** → Save → **Retire**.

**Rules and scenarios**
- ✓ All blocks S → CP HC → retired.
- HI → LC only when all blocks are LC; → HC only when all blocks are S.
- Harvest Date Complete needs block status LC; it is the silviculture handover
  date.
- A block forced by hand is overwritten by the licensee's later RESULTS update.
- Optional closure letter; it must not suggest obligations are finished.

### 5.9 Surrender a cutting permit

**Source:** RAM pp.103–104, 109.

1. *Off-system:* surrender letter (DDM).
2. Each block → **HRS**, logged area 0, complete date today.
3. CP → **HRS** → Save → **Retire**. Note the reason and blocks.

**Scenarios**
- ✓ No harvesting started.
- Harvesting started → take-or-pay and cut-control charges still apply.
- Retire refused on HRS → HC, Retire, then back to HRS.
- Cancelled for a Forest Act violation → **HX**, not HRS.

### 5.10 Suspend blocks

**Where:** cut block page › Suspension; cutting permit page › Suspend blocks
(several at once). **Source:** Guide (senior).

- ✓ Suspend one block, record the reason → HS; lift it → previous status.
- Suspend several blocks on a CP at once.
- Deferral for protesters or priority salvage → **HD**.

### 5.11 Assign timber marks to blocks

**Where:** cutting permit page › Assign marks. **Source:** Help
`Tenure/fta908.htm`; Guide.

- ✓ Assign a valid mark, linked to the licensee, to blocks on an approved
  harvest authorization.
- Unassigning the last reference to a mark → refused (would orphan the mark).
- In legacy only FSJ permits offered this.

### 5.12 Re-label or delete a cut block

**Where:** cut block page › Re-label; delete (senior). **Source:** Guide
(senior).

- ✓ Fix a mistyped block ID; the change is audited.

### 5.13 Manage permit issuance conditions

**Where:** cutting permit page › Conditions (senior). **Source:** Guide.

### 5.14 Review amendments and harvest history

**Where:** **CP/CB amendments** tab and **Harvest history** tab (read-only).
**Source:** Help `fta905`, `fta990`.

- ✓ CP roll-up, then drill into block amendments.
- Harvest history by mark (data from HBS, ECAS and SCS).

---

## 6. Licences to cut (B05, B06, B07)

### 6.1 Issue a Forestry Licence to Cut (B07)

**Source:** RAM pp.113–116.

**Through ESF:** the ESF number is the tenure number →
review → approved in SNC → *off-system:* cover letters, licensee signs and pays
or deposits → enter **Sale info**, **Associated clients**, **Associated files**
(related FL, TFL, road permit, SUP, OLTC, Lands) and Details → issue → HI.

**Not through ESF:** add the tenure by hand (3.1) → same signing steps → status
PI → Save → HI → Save.

**Rules and scenarios**
- ✓ Automatic-invoice B07 (number starts with A).
- Cash sale (number starts with D, ≤ 50 m³, payment C): estimated volume and
  total dollars must be entered before HA/HI (9.1).
- Purpose SS → sale type S1 or S2 (≤ 500 m³).
- Offer lapses after 30 days unsigned → delete or EE.
- Refused → DD or EE.
- Deposit by letter of credit → Evergreen Clause verbatim; no personal cheques.

### 6.2 Amend or extend a licence to cut

**Where:** Details; Notes. **Source:** RAM pp.116–117, 122, 125–127.

- ✓ Client asks for an extension: a letter is enough.
- Ministry-initiated change to a dually signed licence → FS3.
- No extension clause in the licence → FS3 replacing the term paragraph.
- FLTC: original term + extension ≤ 5 years; the licence must still be in
  effect when the application is made.
- OLTC: the extension can't go past the occupational tenure.
- Revised page carries an effective date; e-mail appraisal changes to the region
  (OLTC).

### 6.3 Close a licence to cut

**Source:** RAM pp.118–119, 122, 127–129.

1. Get the post-harvest report (professional salvage) or the surrendered
   licence (early end).
2. Blocks → LC/S (as in 5.8).
3. Tenure → **LC** (obligations outstanding) or **HC** (done); **NLG** if never
   logged; **HX** only for cancellation.
4. Associated files closed if they have no other parent; notes ("FS45E sent");
   **Retire**.
5. Deposit → FS45E (14.2).

**Scenarios**
- ✓ Harvest complete, waste billed → HC → retired → deposit released.
- Early termination with logging done → LC first.
- Deposit by letter of credit → Finance notified rather than FS45E.
- OLTC ends at the earlier of the licence expiry and the end of the
  occupational right.

### 6.4 Issue an Occupant Licence to Cut (B05, B06)

**Source:** RAM pp.124–125.

- B05 full appraisal (Coast); B06 short-form tabular rates (Interior and North).
- The applicant must match the occupational tenure holder; joint holders all
  sign. The term and area must sit inside the occupational tenure.
- Hard-copy application → returned, or Geomatics makes the ESF submission.
- Mineral title not in production → FUP or OLTC; in production → OLTC.
- Refused → DD/EE. Issued → associated clients, associated files, Details, issue
  → HI.

---

## 7. Special Use Permits (S01, S02)

S01 is a forest SUP and S02 non-forest. Road SUPs (special use code 19) are
managed in the Resource Road System and are read-only in FTA.

### 7.1 Issue a Special Use Permit

**Where:** ESF → SNC → **Tenures › Tenure › Details**, **Associated files**,
**Tenure application** (Issue permit). **Source:** SUP §3, Appendices A–C; RAM
pp.130–133.

1. Eligibility (SUP §2): a permitted purpose (road, pit, communications site,
   camp, log dump, debris, processing, lookout, weather station, airstrip or
   helipad, weigh scale; also education, research, wildlife habitat,
   silviculture) on Crown land in a provincial forest or licence area. Anything
   else is referred to FrontCounter BC.
2. ESF submission → clearance and status checks in SNC → First Nations
   consultation → evaluation (plan, referrals, rent, deposit, term).
3. DM decision (not delegable) → both parties sign.
4. On the tenure's **Details** tab: effective date, term or expiry, zone,
   purpose, security deposit type and amount, **Annual Rent Fee** (first-year
   charge) → Save.
5. **Associated files:** BC Assessment roll (area, jurisdiction, roll number).
6. **Tenure application** tab: status HN → **Issue permit**: e-mail entered
   twice, upload the signed document → **Upload and Issue** → status HI.
7. *Off-system:* record the deposit (14.1); manual invoice for the first year's
   rent; cover letter and Exhibit A to BC Assessment.

**Scenarios**
- ✓ Single-purpose road SUP in a provincial forest.
- Multi-purpose SUP → the term follows the purpose with the shortest limit; rent
  uses the highest rate; deposits add up.
- An OLTC is needed for timber removal → apply for it alongside.
- No use plan → application held.
- Offer not signed in 30 days → withdrawal letter; file closed after 5 business
  days.
- Refused → DD or EE.
- Deposit linked to a major licence's deposit.
- Government holder → no rent.

### 7.2 Set or change the annual rent

**Where:** **Details** › Annual Rent Fee; Notes. **Source:** SUP App B; RAM
pp.64–66.

- First year: hectares × zone value × rate. Later years: BC Assessment land
  value × rate. Charge the greater of that and the minimum.
- Minimums and rates: road $850, 7.5% of 2 × zone value, up to $20,000; pits,
  communications, camps, dumps, debris, processing, scales $850, 7.5%; lookout
  and weather station $500, 4.5%; airstrip and helipad $500, 7.5%; education,
  research and associated facilities $500 flat; silviculture and wildlife
  treatments $0.
- Term or remaining term under 6 months → flat rate or minimum.

**Scenarios**
- ✓ Worked example: $6,300 × 7.5% = $472.50, which is under the minimum, so
  charge $850.
- New roll number missing → ask BC Assessment and record it in associated files.

### 7.3 Send an expiry notice

*Off-system:* letter 15–18 months before expiry asking whether the holder will
extend, replace or clean up (RAM p.134).

### 7.4 Extend, amend or replace a SUP

**Where:** **Details** (Extended Date, reason, rent), Notes. **Source:** SUP
§3.4; RAM pp.134–135.

**Term limits to test**
- Logging camps and processing: up to 4 years + one 2-year extension (6 total).
- Log dumps, debris, weather stations, airstrips, scales, silviculture,
  wildlife: up to 5 years + two 5-year extensions (15 total).
- Roads, pits, communications, lookouts, mining airports, education: up to 10
  years, no limit on extensions.

**Scenarios**
- ✓ Extension by letter or FS3; rent applies; deposit re-assessed.
- Replacement (purpose changes or new conditions) → Extended Date holds the
  replacement date, with a reason.
- At the maximum term → Land Act tenure, or the DM agrees to a replacement.
- Remove one purpose by amendment so the others continue.
- Two SUPs merged → keep one number, close the other.
- Update Geographic Location (editable unless the SUP has a spatial map
  feature).

### 7.5 Close or cancel a SUP

**Source:** RAM pp.135–136; SUP §4.

1. *Off-system:* site inspection for clean-up; closure letter; copy and Exhibit
   A to BC Assessment (not for road rights-of-way).
2. Deposit → FS45E (14.2). Rent → mark the SUP **D** on the next rent run.
3. Status **HC** → **Retire**; check associated files; note.

**Scenarios**
- ✓ Clean-up accepted → full deposit release.
- Clean-up incomplete → partial release with holdback, or forfeit.
- Deposit linked to a major licence → not returned.

---

## 8. Other permits: Christmas tree, free use, woodlot

### 8.1 Commercial Christmas tree permit (B02)

**Source:** RAM pp.142–147.

- Issue: find the submission, print the Exhibit A, deposit **$50**, sign,
  enter **Sale info**, **Associated clients**, **Associated files**, Details →
  issue → HI. Mark format **C#####**; 10-year term.
- Amend: letter or FS3; note.
- Replace (never extend): application after the 4th anniversary and 6–12 months
  before expiry → handled like a new issue.
- Close: closure letter, FS45E, status HC → Retire.
- Rule: one active B02 per licensee (associated clients).

### 8.2 Free use permit (B10)

**Source:** RAM pp.141–142.

- Sub-types: blank (scientific, agriculture < 50 m³), **MN** mining, **FN** First
  Nations, **FA** Forest Act s.52, **FR** FRPA s.52.
- FN shows the usage, cedar species and treaty-purpose fields.
- No FTA steps given in the manual (Appendix B).

### 8.3 Woodlot: remove private (Schedule A) land

**Where:** **Associated files**, **AAC**, Notes. **Source:** RAM pp.148–152.

1. *Off-system:* Geomatics ESF submission retiring the parcel; FS3 signed by
   both parties.
2. Remove the private timber mark(s) from associated files.
3. **AAC:** don't delete history. Add Schedule A again at **0**, and re-add
   Schedule B, because a new date starts a new AAC period.
4. Note. The tenure application can stay approved.
5. *Off-system:* registrar renews the private mark for 5 years without the
   woodlot reference; LTSA notation removed; RESULTS updated.

**Scenarios**
- ✓ One parcel removed.
- Woodlot transferred → its private mark transfers too (the only time that's
  allowed).
- Woodlot extended → the private mark expiry must match.

---

## 9. Timber sales: sale info

**Where:** **Tenures › Tenure › Sale info** › Edit. **Who:** Administrator.
**Source:** Help `Tenure/fta940.htm`; legacy `FTA_940_SALE_INFO`.

### 9.1 Record sale information

1. Edit → sale method, sale type, payment method, deposits, tender date, BCTS
   categories, admin area → Save.

**Rules and scenarios**
- ✓ Sealed-tender A20: sale method A or T, tender date set.
- Sale method allowed values: A or T for B20/A20; D for B21; T for A23, A24,
  B23.
- Cash sale (A21/B21/B07, payment C): estimated volume and total dollars
  required before HA/HI.
- Tender date mandatory for non-cash sales in H* when the file ID starts with D.
- Admin area: only in PP/PI/PL; must be an existing C01 file.
- Minor processing facility: A04 and A44 only.
- BCTS category 3 refused on A23, A25, A26, A27, B23.
- BCTS file: bonus bid and offer come from the awarded bidder (read-only).
- Edit not available:
  - Private-mark file types (e.g. B08), E/H/F types, S01 → "invalid for this
    screen".
  - Status PE.
  - File type with no Headquarters file-level authority (e.g. A20, A21, B20,
    B21). This is an open question (Appendix B).

---

## 10. AAC

**Where:** **Tenures › Tenure › AAC**. **Source:** Help `Tenure/fta930.htm`; RAM
pp.9, 68, 108.

### 10.1 Change a tenure's AAC

1. Enter the new AAC as a new period and **Save**, so history is kept. Never
   overwrite (legacy's Update), except to correct an error.
2. Note. For woodlots and CFAs, rent uses the AAC: wait for it to reach the
   invoice (13.2).

**Rules and scenarios**
- ✓ A determination raises a forest licence's AAC from a new date.
- Schedule A (private) editable only for A02, A04, A44; Section 59 increase only
  A01, A41, A03.
- Region maintains A01, A41, A02, A03, A25, A28, A29; district A03, A04, A44,
  A26, A27; A10 is view-only.
- Direct award (FRA, Bill 28) → AAC moved between licences.
- Removing private land from a woodlot → Schedule A to 0 (8.3).

---

## 11. Associated clients and associated files

### 11.1 Maintain associated clients

**Where:** **Tenures › Tenure › Associated clients**. **Source:** Help
`Tenure/fta920.htm`; RAM p.96.

**Scenarios**
- ✓ Add a client at file level (no CP, no block).
- CP level (A types), or block level (CP and block for A types; CP blank for B
  types).
- **Billing S-link:** role "S – Appraisals and Billing Mail" with a start date.
  To stop it, **delete** it (an end date doesn't stop billing) and note why.
- Only one licensee (A) per file; adding a new licensee makes the old one a
  previous licensee.
- Historical licensee rows (A, B, C) are never deleted.
- Dates can't overlap for the same file, mark and block.
- RESULTS obligation code (associated client for obligations).

### 11.2 Maintain associated files

**Where:** **Tenures › Tenure › Associated files**. **Source:** Help
`Tenure/fta910.htm`.

- ✓ Link a B07 to its road permit, SUP and OLTC; link a SUP to its BC
  Assessment roll.
- FTA-sourced links open the other tenure.
- P01 pulpwood agreement: creating B21, A21 or B01 files links them both ways.
- Before a transfer, list every associated file (15.1).

---

## 12. Timber marks and private marks

**Where:** **Private marks**, mark page, **Search › Timber Marks**,
**Admin › Mark transfer**. Step-by-step screens are in the
[headquarters](manual/timber-marks-headquarters.md) and
[district](manual/timber-marks-district.md) guides. **Source:** Help
`Private_Mark/*`.

### 12.1 Private mark application to certificate

1. District: new application (PA) → main licensee and clients → **Submit to
   HQ** (PI).
2. HQ: review → land index → issue (HN) or disallow (DV).
3. District: print the certificate → HI.

**Scenarios**
- ✓ PA → PI → HN → HI.
- Submit without a main licensee → refused.
- District edits only in PA; after PI only HQ edits.
- Disallowed → DV → district acknowledges → DD.
- A second main licensee replaces the first (old one becomes previous
  licensee).
- Duplicate land index (index + primary ID + detail) → refused.

### 12.2 Amend a private mark

- ✓ District requests (mark must be HI) → HQ approves (HN → print) or disallows.
- Only one outstanding amendment per mark; amendments can't be edited or
  deleted.

### 12.3 Cancel, expire and reinstate

- HI → HX: client request, new property owner, wrong exportability, or
  automatically 3 months (90 days) after expiry with land indexes deactivated.
- Reinstate a cancelled mark.

### 12.4 Transfer a timber mark

**Where:** **Admin › Mark transfer**. Woodlot transfer is the only case where a
private mark's ownership transfers (8.3).

### 12.5 Snapshot and notes

Snapshot report of a mark; notes on the mark (Guide).

---

## 13. Annual rent and billing

### 13.1 Monthly annual rent run (SUP, woodlot, CFA)

**Where:** **Admin › Rents and fees**; tenure **Details** for the amount.
**Who:** district (Southern Interior bills at region level). **Source:** RAM
pp.62–69; Help `Admin/fta670.htm`.

1. Start of the month: open the preparation list for the org unit; print the
   preparation report.
2. For each tenure: check or recalculate the rent (7.2, 13.2); update the
   **Annual Rent Fee**; note.
3. Month end: mark each row **R** (release, creates the invoice) or **D**
   (delete, no invoice). **Print the list before Prepare**, because deleted rows
   vanish.
4. **Prepare** → "Prepare successful". Invoices print overnight and mail the
   next business day.

**Eligibility to test:** types A01, A41, A02, A03, A06, A04, A44, A25, A28, A29,
S01, S02; status HA, HI, LC or HS; anniversary or expiry between today and the
end of next month, or on last month's list and neither released nor deleted.

**Scenarios**
- ✓ Release this month's SUPs.
- Rows from earlier months still listed → bill only the current month (known
  legacy display issue).
- Government holder or SUP being cancelled → D.
- Undo a release before Prepare runs → remove the R, Prepare again.
- Unreleased rows carry over; the period shifts to the oldest pending item.
- Region or HQ user → roll-up across districts.

### 13.2 Woodlot and CFA rent

- Rent = AAC × $0.60/m³ (woodlot) or × $0.37/m³ (CFA).
- AAC changed → new AAC period (10.1) → wait 24 hours → Woodlot Forester
  clearance → release.

### 13.3 Billing: pre-billing to post-billing

**Where:** **Admin › Billing** (pre-billing, tenure billing, approval, invoice
preview, post-billing). **Source:** this app; RAM pp.69–71 (GBMS manual
invoices, off-system).

- ✓ Pre-billing → review → approve → post.
- The approver can't be the person who entered the invoice (GBMS rule).
- Credit invoice (refund) can cover several years or part-years; rent isn't
  refunded on transfer.

### 13.4 Overdue rent

*Off-system, Finance:* billing notice → overdue notice (30 days) → legal demand
(14 days) → client may be suspended. Finance may apply a cash deposit to debt
on a release (RAM p.70).

### 13.5 Maintain rates and fees

**Where:** **Admin › Rates and fees**. Woodlot/CFA rates, SUP zone values,
minimums.

---

## 14. Deposits and closure

### 14.1 Receive a security deposit (off-system)

FIT-TACS SharePoint "Security Deposit Tracking" → cheque mailed to Finance, or
cash deposited at the bank first. The deposit type and amount go on the
tenure's **Details** or **Sale info**; the GenTax item number goes in a note.
Rules: no personal cheques or safekeeping agreements; a letter of credit uses
the Evergreen Clause and covers one licence (RAM pp.40–46).

### 14.2 Close a tenure and release its deposit (FS45E)

**Source:** RAM pp.83–86.

1. Check the deposit balance in GenTax.
2. FS45E Section B from FTA: every block **LC** or **S**; tenure **LC**
   (obligations outstanding) or **HC** (complete) with a completion date; note
   "FS45E initiated".
3. Sign and send to Finance; Finance completes Section E and returns it.
4. On return: status **HC**; note "security deposit released".

**Scenarios**
- ✓ Full release.
- Partial release with holdback.
- Transfer of a deposit to another tenure (note "deposit transferred from A… to
  A…").
- Forfeit.
- Finance applies a cash deposit to overdue debt.
- Deceased holder → release in the deceased's name.

---

## 15. Transfers and deceased clients

### 15.1 Transfer a tenure (Forest Act s.54–54.7)

**Where:** **Associated clients**, **Associated files**, **Sale info**, Notes.
**Source:** RAM pp.75–80.

1. Exempt under s.54.3? If not, $100 fee per tenure (*off-system*).
2. Both clients in good standing (1.1).
3. List every associated file (road permits, SUPs, RUPs, FLTCs).
4. Letter: "cannot proceed" (money owing) or "notice to proceed"; the parties
   confirm within 21 days.
5. For every tenure: new licensee on **Associated clients**; update associated
   files and S-links; **Sale info** if the deposit changed; note "transferred
   from X to Y".
6. Deposits: new deposit (14.1); old deposit → FS45E transfer (14.2).

**Rules and scenarios**
- ✓ Licence and its road permits and SUPs move together.
- **Don't change the file status.**
- Affiliated-corporation transfer (s.54.3(1)(d)): cash deposits transfer; a
  letter of credit must be replaced; FRPA s.29.1 obligations transfer.
- Change of control (s.54.5) → acknowledgement letter only.
- Road use permits can't be transferred.
- Rent isn't refunded.
- Consolidation of agreements: the manual says it is under review (Appendix B).

### 15.2 Record a deceased client

**Source:** RAM pp.72–74.

1. Verify the death certificate, will and probate.
2. **Search › Tenures** by client number, status HI → list active tenures.
3. *Off-system:* CLIENT location name "The Estate of …", address "C/O
   executor"; Finance sets status DEC (billing continues).
4. **Don't change the licensee name in FTA.** Note "[client] is deceased…".
5. Each active tenure → transfer (15.1) or surrender, decided by the Tenures
   Forester.
6. Close-out: tenures transferred or closed; deposits released in the
   deceased's name; client deactivated.

---

## 16. Range

**Where:** **Range ›** Range tenures, Manage zone, range billing
screens; range tenure page tabs. **Source:** Help
`Admin/Range_Tenure_Administration/*`.

| Flow | Key steps and scenarios |
|---|---|
| Create a range tenure | Add tenure or ESF; RAN number; PA → spatial → PE → approved → P → legal documents → A. |
| Update a range tenure | Own district only; start date plus term **or** expiry (the other is calculated); replacement section for E01/H01 only. |
| Record usage | Per year: authorized, temporary increase, non-use (agreement number, non-billable reason); copy to remaining years. |
| Grazing and hay schedules | No duplicate animal + period + unit in a year; hay authorized + non-use = authorized tonnes exactly. |
| Land base | Land type required; PID without hyphens; lease start before end; remove = inactive. |
| Change licensee | New licensee from a start date; old one ends the day before; partners listed. |
| Manage zones | Senior role; unique 4-character code; contact must hold the district range role. |
| Invoice preview and billing | Preview a year's invoice; range billing batch. |
| Archive expired tenures | By region or district + expiry year → counts → archive. |
| Export | Search export for mail-merge (replacement agreements, non-use letters). |
| Statuses | Surrendered → RRS; cancelled → CA; suspended → SU; expired or replacement not accepted → AR. |

---

## 17. Apportionment (APT)

**Where:** **APT ›** Management units, Licences, Linkages, Reports. Full steps in
the [Apportionment guide](manual/apportionment.md).

- ✓ Create a management unit → AAC determination → partitions → apportionments
  → commitments.
- Review a unit's history.
- Edit a licence's apportionment details.
- Create or delete a corporate linkage (parent and subsidiary).
- Run apportionment reports.

---

## 18. Oil and gas (A11)

**Source:** RAM p.95; Help `O_G/fta909.htm`, `fta945.htm`.

- ✓ BCER creates the master licence (A11) and its CPs directly; no ESF or
  spatial.
- CP term ≤ 5 years after 2003-11-03; extensions capped at 5 years from issue
  and the master licence's term.
- Status PP/PI/PL → HI/HA moves PP blocks to HB. Retiring needs HC.
- Billing: area-based → billed in GBMS; scale-based → ECAS.
- Annual spatial update by ESF amendment.
- Legacy generated one invoice per CP (FTA945); this app keeps A11 permits
  read-only (Appendix B).

---

## 19. Administration and reports

| Flow | Where | Notes |
|---|---|---|
| Archive tenures | **Admin › Archive tenures** | Expired files by org and year. |
| Audit report | **Admin › Audit report** | District override and delete audits; HQ any org, region its districts, district its own. Up to 5 file types. |
| Rates and fees | **Admin › Rates and fees** | 13.5. |
| Rents and fees | **Admin › Rents and fees** | 13.1. |
| Billing | **Admin › Billing** | 13.3. |
| Mark transfer | **Admin › Mark transfer** | 12.4. |
| Range zones | **Admin › Range zone** | 16. |
| Expiring permits report | *Off-system:* FTARPT/Jaspersoft "TP00 Cutting Permit Listing" | Filter by region, district, unit, type, status, expiry month; export to Excel. |
| Mark report | Harvest history | Rates for a mark. |
| Data fix request | *Off-system* | See [the data-fix analysis](analysis-data-fix-root-causes.md) for the flows that most often end in one. |

---

## Appendix A: status codes

From RAM pp.17–26. "Use" is the main entity type the code applies to.

| Code | Meaning | Use and when |
|---|---|---|
| PA | Pending application | Entered, not submitted (ESF auto, FTA manual); range RAN before spatial; private mark before Submit to HQ. |
| PE | Pending electronic | ESF submission accepted; awaiting approval. Locked. |
| PP | Proposed | New block from ESF; planning. |
| PI | Pending issuance | Ready to issue; private mark submitted to HQ; O&G returned for signature. |
| PD | Pending deferred | Information kept, not issued. |
| HN | Issued, not printed | Private mark or amendment approved; SUP awaiting Issue permit. |
| HA | Awarded | Tender awarded, subject to approval; WL/FLTC sent for signature. |
| HI | Issued | Active; links the CP or mark to scaling and billing. |
| HB | Approved for harvesting | Block harvest started. |
| HD | Harvesting deferred | Block on hold (protest, priority salvage). |
| HP | Harvesting postponed | CP postponed (5.6). |
| HS | Suspended | Obligations not met or account outstanding. |
| LC | Logging complete | Logs out; obligations (waste, billing) outstanding. |
| S | Silviculture | Block handed to silviculture; starts free-to-grow. |
| NLG | No logging to date | Closed without harvesting. |
| HC | Closed | Done; ready to retire. Note the reason. |
| HRS | Harvesting rights surrendered | Voluntary surrender (5.9). |
| HX | Cancelled | Forest Act violation only; private mark expiry or cancellation. |
| AP | Appeal pending | Dispute; back to HI/HC when resolved. |
| DD / DR / DV | Disallowed by district / region / Victoria | Refused, information kept. |
| EE | Entered in error | Then delete. |
| A, P, CA, SU, RRS, AR | Range: active, pending, cancelled, suspended, rights surrendered, archived | Section 16. |
| BIS | Waste assessment: billing issued | Required before closing a CP (5.8). |

Retired codes, kept for history only: ACT, AH, AN, AS, AT, AY, CL, D, DE, HH,
HOC, I, IC, ID, IH, IX, NC, PHC, PL, PLI, PR, PS, SP, TC, TU.

**Normal sequences:** tenure or CP PE → HN → HI → LC → HC; block PE/PP → HB →
LC → S.

---

## Appendix B: gaps and open questions

| Topic | Gap |
|---|---|
| Sale info on A20, A21, B20, B21 and 23 other types | Legacy let only district or BCTS users save these; this app treats administrators as Headquarters, so nobody can. Needs a decision. |
| Removing blocks from a CP (spatial and non-spatial) | The manual points to a separate document that wasn't provided. |
| Free use permits (B10) | The manual gives types but no FTA steps. |
| Consolidation of agreements | The manual says "under review". |
| SUP clean-up and closure | Refers to a "Permit Administration & Clean Up" guide that wasn't provided. |
| SUP flow chart (SUP App. A) | An image; the flow in 7.1 is rebuilt from the text. |
| Legacy help for FTA100 and FTA904 | Both pages hold the private-mark amendment text by mistake, so tenure and cut block screen rules come from the file-type pages and the code. |
| B07, OLTC and Christmas tree sections of the manual | Still say "Inbox › APP"; that step is now SNC. |
| A11 (oil and gas) | Read-only in this app; legacy let BCER edit and invoice. Confirm BCER's use. |
