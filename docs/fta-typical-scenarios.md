# FTA in practice: typical scenarios and the work behind them

This document describes the real-world situations that district, regional and headquarters staff handle with the Forest Tenure Administration system (FTA), and the work each one involves. Each scenario covers:

- what triggers it;
- who is involved;
- how it runs from start to finish;
- which steps happen in FTA and which happen in the systems around it;
- what FTA holds at the end;
- the variations and problems staff report.

It is a companion to [workflows-and-scenarios.md](workflows-and-scenarios.md), which is organized by screen and rule. This one is organized by what happens in the business.

**Sources.** The ministry's own material:

- business-process guides and manuals;
- training decks;
- interim guidance and bulletins;
- template letters and forms;
- the monthly Tenures Open House summaries (July 2025 to November 2026);
- newsletters and system alerts.

The table at the end lists them. Where the documents disagree, or say nothing, this document says so instead of filling the gap. Those points are collected under [Open questions](#open-questions). Screen numbers such as FTA902 refer to the legacy application.

**Out of scope here:**

- **Roads.** Road permits, road use permits and Forest Service Roads are administered in RRS, not FTA. They appear only where they touch FTA work.
- **Recreation.**
- **The retired FTA Inbox.** SNCSC replaced it in February 2021. Several guides still mention it.

---

## Contents

- [The people](#the-people)
- [The systems around FTA](#the-systems-around-fta)
- [The rhythm of the year](#the-rhythm-of-the-year)
- [1. Cutting permits](#1-cutting-permits)
- [2. Licences to cut and small authorizations](#2-licences-to-cut-and-small-authorizations)
- [3. Special Use Permits](#3-special-use-permits)
- [4. Area-based and major licences](#4-area-based-and-major-licences)
- [5. Private timber marks](#5-private-timber-marks)
- [6. Spatial and data stewardship](#6-spatial-and-data-stewardship)
- [7. Wildfire salvage: the seasonal cycle](#7-wildfire-salvage-the-seasonal-cycle)
- [8. Reporting and monitoring](#8-reporting-and-monitoring)
- [What staff struggle with](#what-staff-struggle-with)
- [Business changes 2024–2026 that shape the work](#business-changes-20242026-that-shape-the-work)
- [What this means for the new FTA (our reading)](#what-this-means-for-the-new-fta-our-reading)
- [Open questions](#open-questions)
- [Sources](#sources)

---

## The people

| Role | What they do with FTA |
|---|---|
| **District tenures / authorizations officer** | Owns the application from intake to decision. Builds the decision package, drafts permits and letters, and records holds, conditions and dates in FTA. |
| **Resource and contract administrator (resource admin)** | Sets up records, enters tenure and sale info, issues permits from FTA, closes and retires files, files in EDRMS, and prepares SUP invoices. |
| **District GIS / geomatics technician** | Gatekeeper of spatial data quality. Works the SNCSC Conflicts and Exhibit A tasks, creates ministry-side spatial (woodlot boundaries, map notations, some salvage licences), and retires and transfers spatial. |
| **District Manager (DM) / statutory decision maker (SDM)** | Decides: issue, issue with conditions, or refuse. Signs permits, letters and amendments. Some decisions can be sub-delegated; for example, the SUP issuance decision cannot. |
| **Woodlot forester, FN relations advisor, appraisal and pricing staff** | Specialist input: woodlot tenders and plans, First Nations consultation, ECAS appraisals and stumpage. |
| **Regional staff** | Enter certain major licence types and retire Timber Licences on the TL block summary. They also own regional billing contacts. |
| **Registrar of Timber Marks (Forest Tenures Branch)** | The only approver of private timber marks. |
| **Forest Tenures Branch (FTB) / Data Ops** | Policy, templates, the conditions repository, and data fixes through the Data Ops ticket portal. FTB is also custodian of the FTA data. |
| **BC Timber Sales (BCTS) office staff** | Issue timber sale licences (B20) and handle their own B07/U-type files. BCTS has its own procedures. |
| **BC Energy Regulator (BCER)** | Issues master licences to cut for oil and gas, and some occupant licences to cut, under delegation. BCER enters them in FTA, and the district checks them. |
| **Licensees, permit holders and applicants** | Submit spatial data through ESF, application forms by e-mail, and non-spatial changes through the NROS portal. |

Access is granted through ADAM. Every IDIR user gets view-only FTA by default. Typical FTA roles are:

- senior admin;
- admin;
- district forest tech (CP and block updates only);
- range tech;
- BCTS office;
- submitter;
- submit-on-behalf-of-client;
- Registrar (headquarters).

New GIS technicians are often under-permissioned. The usual advice is to copy a peer's roles.

## The systems around FTA

Most FTA work starts or finishes in another system.

```
Licensee ──XML──► ESF ──► FTA (tenure application: Lobby → Inbox)
                    └───► SNCSC: Conflicts → Exhibit A → Decision Package → APPROVED
                                                                │
                           FTA: file PI/PE → HN on approval ◄───┘ → "Issue Permit" → HI
Licensee ──smartform──► NROS portal ──staff accept──► FTA (smart form list; staff key the change)
Licensee ──e-mail──► district inbox (application form, letters, notices of commencement)
```

- **ESF** validates the XML and loads attributes into FTA, and spatial into the BC Geographic Warehouse (BCGW). Roads go to RRS instead.
- **SNCSC** (Status and Clearance) runs conflict checking, builds the Exhibit A map, and holds the decision package. Approval there cannot be undone.
- **NROS** carries non-spatial CP changes (extension, postponement, rescind, surrender, administrative amendment, professional declaration). It has done so since November 2021.
- **CLIENT, GenTax and BC OnLine** are used for good-standing checks before almost every decision.
- **ECAS** handles appraisals. **HBS** handles harvest billing and cut control. **GBS** handles invoices, adjustments and refunds for rents.
- **RRS** handles roads. It pulls road-permit file associations and timber marks from FTA, and pushes road SUP area and billing into FTA.
- **EDRMS** is the file of record for signed documents.
- **Off-system work** includes letters, the route card checklist, district tracking spreadsheets, and First Nations consultation tracking.

## The rhythm of the year

| When | Work |
|---|---|
| **Daily** | CP and licence applications arriving, intake checks, SNCSC tasks, issuing permits, NROS smartforms, notices of commencement for woodlot One CPs, private timber mark applications. |
| **Monthly** | SUP rent invoices, prepared no more than 28 days before each anniversary. A report of next month's anniversaries. |
| **Quarterly** | Districts check the Small Scale Salvage Levy report against what is actually happening. Regional performance reports on CP processing. |
| **Yearly** | A report of SUPs expiring within 2 years. Expiry notices go out 15–18 months ahead. Clean-up of expired CPs and legacy statuses. |
| **Every ~10 years per woodlot** | Woodlot replacement offer, after the 9th anniversary. |
| **Every 4 years per woodlot One CP** | The whole One CP process repeats. |
| **Seasonal** | Silviculture camp SUPs: sites needed by May; drop notices by Nov 30; additions by Jan 31. Wildfire salvage: readiness Nov–Apr; salvage applications in the months after a fire; burn severity maps by Nov 15. Snow delays clean-up inspections. |

---

## 1. Cutting permits

Cutting permits (CPs) are the core of district workload, and most open-house questions are about them. One rule change shapes all of this work: since **April 1, 2024** (Bill 41), CP issuance is **discretionary**. The decision maker may issue, issue with conditions, or refuse. Information can be requested, and FSP holders must first publish a Forest Operations Map (FOM). Applications submitted before that date keep the old rules, so staff check the submission date first.

### 1.1 A licensee applies for a new cutting permit

**The situation.** A forest licence, TFL, woodlot, community forest or similar licence holder wants to harvest specific blocks. They have published a FOM for 30 days and shared information with First Nations. They now send a spatial submission and an application form.

**Who.** Licensee and their forester; district intake (tenures officer or resource admin); district GIS; the DM.

**How it runs.**

1. **ESF.** The licensee submits the CP and its blocks as XML. ESF rejects bad XML. It also rejects a submission when the same CP already has an application pending or approved but not issued. The submission appears in FTA's tenure application list and in SNCSC. The CP and its new blocks show as **PE (Pending Electronic)**.
2. **E-mail.** The licensee e-mails the signed application form. It must:
   - be signed by an RPF or RFT;
   - include the ESF ID, ECAS ID and FOM ID;
   - include the First Nations information-sharing summary;
   - include the consistency declarations;
   - cover one CP per form.

   The two pieces arrive in either order.
3. **FTA.** Staff confirm that the ESF submission exists.
4. **CLIENT, GenTax, BC OnLine.** Staff check that the client is in good standing.
5. **FTA.** On the application details/metrics screen (FTA952), staff record the **e-mail received date**, which starts the clock. Once the application is complete, they record the **acceptance date**. The metrics use whichever of the e-mail and spatial dates is later.
6. **ECAS.** Staff "receive" the appraisal and confirm the timber mark.
7. **Off-system.** Staff log the application in the district ledger, open the EDRMS file, and start the route card checklist.

**FTA ends up holding.** The ESF submission, the received and accepted dates, NEW or AMEND, PE status on the CP and blocks, and the timber mark.

**Variations.**

- Woodlot licence-plan holders use their own form. For them a FOM is voluntary, and a stumpage form can stand in for a full appraisal.
- A FOM is not needed for safety hazards, seed collection, small pest-killed volumes or emergencies.
- A CP for heli-logging landings can include a 0 m³ "cut block".

**Where it goes wrong.**

- The spatial submission arrives with no form, or the reverse. Staff reject ESF-only submissions if no form follows within a reasonable time, which stops licensees from "holding" ground.
- Two applications for the same timber: the first complete, eligible application wins. The automatic conflict flag does not decide which came first.

### 1.2 The application is incomplete, or something outside the district's control holds it up

**The situation.** Something needed to decide is missing. Examples:

- the appraisal, or an assessment the SDM asked for (terrain, archaeology, visuals, old growth);
- a referral answer;
- a CP waiting for its road permit;
- a legal hold.

**How it runs.**

1. **Off-system.** Staff contact the licensee. The SDM may send a formal information-request letter with a deadline in calendar days.
2. **FTA.** Staff place the application **on hold**, with a start date, a reason and notes. There are four reasons:
   - client information request;
   - licensee request;
   - other agency request;
   - other, where a note is mandatory (for example "Pending RP issuance").
3. **FTA.** When the issue is resolved, staff **end** the hold; they do not delete it. Holds cannot overlap, and all must be ended before the permit can be issued.
4. **SNCSC.** If the application cannot go ahead, staff reject it with standard wording. The DM may refuse an incomplete application straight away, or after about 21 business days without progress.

**FTA ends up holding.** Each hold with its start, end, reason, note and creator. Also the totals: days in process, days on hold, and net days.

**Rules staff get wrong.**

- Never place a hold for First Nations consultation; that has its own dates (see [1.4](#14-first-nations-consultation-on-a-cp)).
- Never place a hold for staff capacity (vacancies, vacation).
- Only the most recent hold can be edited. Fixing older ones needs a data fix through the Deputy Minister's office.

### 1.3 Status, clearance and conflicts on a CP

**The situation.** Every new or amended CP is checked against existing rights before a decision. The checks cover private land, parks, other licensees' blocks, range, mineral claims, reserves, old-growth deferrals and so on.

**How it runs.** All of this is in **SNCSC**:

1. GIS picks up the "Resolve Map Report" task. They resolve or refer each conflict (exclusion, save-and-except, referral, or comment), then complete the task. The status becomes **RESOLVED**.
2. GIS checks or regenerates the Exhibit A map, clears it, and completes the task. The status becomes **CLEARED**.
3. Tenures staff review the adjudication report and the Exhibit A. Staff are encouraged to review the spatial early, before asking for the Exhibit A.

**Variations.**

- **New CP overlaps an existing cut block.** The submission still gets in. Only a person rejects it, after talking to the client. If the old block is mis-mapped, GIS can record that with a comment, a save-and-except, or a custom Exhibit A. GIS never edits a licensee's submission.
- **CP inside a BCTS operating area.** The Timber Sales Manager must be consulted. If the TSM does not consent, refusal is mandatory.
- **Old-growth deferral overlap.** The application is referred to the regional old-growth contact. If the licensee voluntarily defers, the block goes to **HD (Harvesting Deferred)**.

**FTA ends up holding.** Nothing during this stage. The adjudication report is not part of the permit and is never sent to the applicant.

### 1.4 First Nations consultation on a CP

**The situation.** Consultation happens on every CP issuance and postponement, and may happen on extensions, rescinds and amendments.

**How it runs.**

1. **Off-system.** The licensee supplies an information-sharing summary.
2. **Off-system.** Staff send the referral to FN advisors and track it in consultation-tracking tools or spreadsheets. Nations often ask for cultural heritage assessments at this point.
3. **FTA.** Staff record the **consultation start** and **completion dates**. FTA counts these days the way it counts hold days. If the licensee's information sharing was enough, both dates are the e-mail received date. The dates may be earlier than receipt when a batch was consulted in advance.
4. **Off-system.** After the decision, overlapping Nations are notified of the issuance, any conditions and the rationale.

**Where it goes wrong.** Since July 1, 2025 consultation has its own fields. Adding a hold as well counts the days twice.

### 1.5 The decision: issue, issue with conditions, or refuse

**The situation.** The application is complete and cleared. The SDM decides.

**How it runs.**

1. **Off-system.** Staff assemble the **decision package**:
   - the route card and application form;
   - the Exhibit A and adjudication report;
   - the FOM summary and public comments;
   - information requests and referrals;
   - the FN consultation summary;
   - the staff recommendation and the draft permit.
2. **CLIENT, GenTax.** Staff re-check good standing.
3. **Off-system.** The SDM weighs the statutory factors: forest resources, cultural heritage, public health and safety, and prescribed matters.
4. **Conditions.** These are discussed with the licensee first. Staff draw on the branch conditions repository. A licensee who will not accept the conditions can withdraw. Conditions that call for future studies are not acceptable.
5. **Refusal.** Mandatory refusal applies to:
   - an incomplete application;
   - an expired, suspended or surrendered licence;
   - no FSP or WLP;
   - no FOM, or one that doesn't match;
   - a designated area or special purpose area;
   - a BCTS objection;
   - a court order;
   - a term longer than 4 years.

   Discretionary grounds include debts to the Crown, missing deposits, another suspended CP, past non-compliance (including building roads before an RP), cut control, and unaccommodated Aboriginal interests. Every refusal gets a written rationale and an FN notification, and is rejected in SNCSC under one of three categories: incomplete, mandatory refusal, or SDM discretion.
6. **FTA.** Staff record **CP issuance conditions** from a preset list; "Other" needs a description.

**Where it goes wrong.** A rejection entered in SNCSC without a "reject message" does not appear in FTA's rejection list.

### 1.6 Preparing, signing and issuing the CP

**The situation.** The decision is to issue.

**How it runs.**

1. **Off-system.** Staff draft the permit from the current branch template. Since Bill 41 one consolidated template covers regular CPs, One CPs and blanket salvage CPs; separate templates cover private-land CPs and residual fibre permits. The permit has:
   - Schedule A (conditions);
   - Schedule B (reserved timber, matching the appraisal);
   - Schedule C;
   - the Exhibit A;
   - optionally an Exhibit B.

   FTA supplies the timber mark.
2. **Off-system.** The DM signs. An issuance letter is needed only when there are conditions.
3. **SNCSC.** **Only after signing**, staff upload the documents to the decision package and **approve**. In FTA the CP moves to **HN** and the blocks to **HB**.
4. **FTA.** Staff fill the tenure details and sale info: zone, effective date, term, payment method, and the scale or cruise flag.
5. **FTA.** Staff press **Issue Permit** on the tenure application, enter the recipients' e-mail addresses, and attach the signed PDF (32 MB or less). FTA e-mails the permit, and the CP moves to **HI**.
6. **FTA.** If the bills go to someone other than the holder, staff add an **S-link** (associated client for appraisals and billing mail). An end date does not stop an S-link; it has to be deleted.
7. **FTA.** Staff adjust the **decision** and **issued** dates to the real signing and sending dates; these are editable for that reason. Every metrics field must be complete before issuing.
8. **ECAS, EDRMS, off-system.** Staff update ECAS, file the documents, and distribute to the licensee, compliance and enforcement, revenue, the scaling supervisor and First Nations.
9. **FTA.** A final quality check covers status HI, the dates, the conditions, the fire harvesting reason, the cruise flag and the notes.

**Where it goes wrong.**

- If staff approve in SNCSC before signing and the decision then changes, rejecting it needs a data fix.
- The FTA950 issue error affects submissions made before February 2021.
- Permits over 32 MB have to be uploaded as a placeholder that points to EDRMS.

### 1.7 Amending an issued CP (adding area, changing reserves, adding burned timber)

**The situation.** Operations change. Examples:

- a tailed frog is found and a reserve is added;
- the layout changes;
- fire turns a selection cut into a clearcut;
- the licensee wants to add burned area to an active CP instead of applying for a new one.

**The first question staff face**, raised at six open houses in 2026: is this an **amendment**, a **reappraisal**, or nothing?

- **Amendment needed for:** any change to the permit text, the Exhibit A boundary, Schedule A conditions, Schedule B or Exhibit B reserves, or a whole block moving to reserve.
- **Reappraisal instead for:** in-block roads and riparian adjustments.
- **Nothing needed for:** very minor mapping slivers, as long as the rationale is documented.

An amendment must be approved before the CP expires and before the change is carried out. An expired CP cannot be "amended into compliance".

**How it runs.**

1. **ESF.** The licensee submits an AMEND and e-mails the form marked "CP Amendment".
2. **SNCSC.** Conflicts, Exhibit A and decision package run as for a new CP.
3. **Off-system.** The amendment is adjudicated like a new CP, including FOM consistency and First Nations consultation. The amendment letter or FS3 form, with the new Exhibit A, is signed by the DM.
4. **SNCSC, FTA.** Staff approve, then issue from the tenure application. The CP stays **HI**. Staff update the CP and add notes.
5. **ECAS.** A reappraisal may be needed.

### 1.8 Dropping a block, or part of one

**The situation.** A block will not be harvested. The documents give these cases:

1. a voluntary drop, such as an old-growth deferral;
2. burned too badly to salvage;
3. a First Nations, public or environmental concern;
4. the whole CP is being surrendered (see [1.10](#110-surrendering-a-cp)).

**How it runs.** There are two paths:

- **ESF re-submission.** An amendment submission regenerates the Exhibit A without the block. This is needed for partial drops.
- **Status only.** The block goes to **HRS (Harvesting Right Surrendered)** in FTA, and GIS makes a custom Exhibit A for the FS3. The spatial stays until the CP expires. This suits a CP close to expiry.

In both cases the block status in FTA depends on the case:

| Case | Whole block | Part of a block |
|---|---|---|
| Voluntary drop | LC with 0 ha logged | — |
| Burned beyond salvage | **ID (Inactive-Closed)**, 0 ha | LC with actual ha, fire harvesting reason "salvage of burned timber", salvage type **WFC** |
| FN, public or environmental concern | **HD (Harvesting Deferred)**, 0 ha | LC with actual ha |

The rationale always goes in Notes, and dropped blocks stay in FTA for history. Never "cancel" a block; cancellation is an enforcement action. The timber pricing officer is consulted on reappraisal and take-or-pay.

### 1.9 Non-spatial changes through the NROS portal: extension, postponement, rescind

**The situation.** The licensee needs more time, or has to stop work. These requests arrive as NROS smartforms and do not go through SNCSC.

**How it runs (all types).**

1. **NROS.** The licensee submits a smartform against an issued CP.
2. **NROS.** District staff assign it to themselves and choose one of: accept and send to FTA, return for more information, withdraw, or reject. Once sent to FTA it cannot be rejected.
3. **FTA.** The form appears in the CP's smart-form list. Staff make the change by hand (below).
4. **Off-system.** Staff prepare the letter, get it signed and distribute it.

**Extension.**

- The SDM *must* extend on application: up to 1 year, with a total term of no more than 4 years or the licence term.
- A fee applies, reduced by the volume harvested. It can be waived if the cause was outside the holder's control, but not for market reasons.
- In **FTA** staff enter the **extended date** and the **reason**, and the extension count goes up.
- CPs in effect on Nov 4, 2003 cannot be extended or postponed.

**Postponement.**

- Allowed for forest health, reforestation or fire hazard, access problems (wildfire, snow, slides, blockades), or events outside the holder's control. Not allowed for markets or old-growth deferral.
- Up to 2 years, for the **whole CP**, with no harvest while postponed.
- Best practice: get the DM's approval in principle, **enter the postponement in FTA first** so FTA works out the dates, then draft the letter.
- In **FTA** the CP goes to **HP**. Staff enter the start date and either the term or the end date, and FTA computes the other. On save FTA recalculates the CP expiry:
  - If the CP was never extended, the mark term and expiry grow by the postponement.
  - If it was extended, the extended date moves instead.
- Staff then tell the Region the new expiry, because it affects stumpage rates.

**Extending a postponement.**

- In **FTA** this goes on a new line above the previous postponement, consecutive with no gap. It never overwrites the old line.
- If the CP has already gone back to HI with no harvest, the new line is back-dated. Otherwise it needs a data fix.

**Rescinding a postponement.**

- In **FTA** staff tick Rescinded, clear the term, and set the end to the rescind date. On save the CP returns to **HI**.
- After a rescind the CP can **never be postponed again**.

**Where it goes wrong.** Postponement data-entry errors "require a costly data fix", and the editing rules are strict. Staff have asked to be able to edit postponements. NROS notifications once reached every district with the wrong district in the subject line.

### 1.10 Surrendering a CP

**The situation.** The licensee gives up an unharvested, or partly harvested, CP.

**How it runs.**

1. **NROS** or e-mail: the licensee requests the surrender.
2. **Off-system:** surrender letter.
3. **FTA:** every block must be LC or S first. Staff ask the licensee to update RESULTS, or set blocks to LC with 0 ha and today's date. If nothing was harvested, the blocks go to **HRS**.
4. **FTA:** the CP goes to **HRS**, or to LC/HC, and is retired once obligations are met.

**Rules.**

- Take-or-pay applies: once harvest has started, the standing timber is billed.
- A CP cannot be surrendered after harvest or in-block road building has started. Unharvested blocks can still be dropped by amendment before expiry.
- The sources disagree on whether road felling counts as "started".
- **HX** is used only for cancellation after a Forest Act violation.

**A known case: the licensee "trade".** Licensee A surrenders an unharvested CP and licensee B applies for the identical area. The district cancels A's CP and issues B's under a **new timber mark**.

### 1.11 Suspending blocks, and recording fire

**The situation.** An enforcement order suspends harvesting on some blocks. Or harvesting is driven by wildfire: prevention, restoration or salvage.

**How it runs.**

- **Suspension.** In **FTA**, staff suspend several blocks at once from the CP, or one block from its own screen. The required fields are partition, order number, start date and end date. When the suspension ends, staff choose the post-suspension block status: PP, PE, PI, HB, or ID if the term ran out with no harvest. Deleting a suspension restores the previous status. Suspending a block on a postponed CP rescinds the postponement, and the CP becomes **HS**.
- **Fire.** In **FTA**, staff record per block a **fire harvesting reason** (prevention, restoration, or salvage of burned timber) and a **reported fire date** taken from the BCGW fire perimeter. The date is required for restoration and salvage. These fields drive the "wildfire CP" metric.

### 1.12 CP expiry, closure and year-end clean-up

**The situation.** CPs past expiry need closing "as soon as possible". Districts also periodically get a clean-up list of expired CPs and odd legacy statuses.

**How it runs.**

1. **FTA:** staff run a report of CPs due for closure.
2. **WASTE / tenures technician:** confirm waste reporting is complete.
3. **FTA:** each block goes to LC or S. If it is neither, staff set LC with 0 ha and today's date. Later licensee entries in RESULTS override these values.
4. **FTA:** the CP goes to **LC** (obligations outstanding) or **HC** (closed). Expired CPs move to HC by hand.
5. **FTA:** staff press **Retire**. This dates the tenure, block and in-block road spatial in BCGW so it stops appearing as a conflict. It is "critical", because other agencies use those layers.
6. No closure letter is sent. It can mislead holders about obligations that continue, such as waste, fire hazard and silviculture.

**Legacy statuses met during clean-up.**

- **EE** (entered in error): delete only if never issued. Check EDRMS first.
- **PP** (1990s proposals): delete if there is no EDRMS file.
- **ID** (1990s "closed"): correct to HC.
- **HX:** only for a Forest Act violation, with a note.

If an override reason is needed, staff enter "FTA Data Clean up" and the date. A "child record" error means the file is linked to another system and needs a data fix. Mountain Resorts Branch files can show up in district lists. They are recognizable by the ski-area licensee or the zone, and must not be closed without the file in hand.

### 1.13 Woodlot (or community forest) "One CP" and notices of commencement

**The situation.** A woodlot holder wants one CP over the whole licence instead of one per harvest. Preconditions:

- earlier CPs closed;
- an approved woodlot licence plan;
- tabular rates;
- the DM satisfied that First Nations consultation covers the plan area;
- cut-control volume available.

**How it runs.**

1. **ESF.** The licensee submits a single **0.6 ha triangle block flagged SSS** (small-scale salvage), with the description "Woodlot 1 CP Application – not a SSS Application". Separate Crown and private-land CPs are recommended.
2. **SNCSC.** GIS builds a temporary district submission of the whole woodlot to status it and make a whole-licence Exhibit A. The temporary submission is rejected, and its Exhibit A is uploaded into the licensee's submission.
3. **Off-system, SNCSC, FTA.** The CP is drafted with the SSS designation, signed, approved, issued and distributed.
4. **Ongoing.** Before harvesting each area, the licensee e-mails a **notice of commencement**. In **FTA**:
   - a new block is added at 0.6 ha with the start date from the notice, going **PP → HB**;
   - an existing block just moves PP → HB.

   The notice date starts the silviculture clock, and the block must be in FTA before the licensee can report in RESULTS.
5. The licensee is told if the CP will not issue within 45 days. After 4 years the whole process repeats.

**Where it goes wrong.** This is a workaround and staff know it:

- the "SSS" flag mislabels the CP;
- BCGW shows only the triangle;
- private-land blocks added by hand are treated as Crown, so WASTE needs a data fix;
- partly harvested old CPs are hard to close first.

### 1.14 BC Timber Sales permits

**The situation.** BCTS issues timber sale licences, which carry their own cutting authority, rather than CPs.

**How it differs.**

- The SNCSC and FTA steps are the same. BCTS business staff approve the decision package after signing (PI → HN), check the org unit is the right timber sales office, fill tenure and sale info, and issue (HI).
- A new B20 must be submitted against an existing U-type file at PA status. On success that file converts to the B20.
- BCTS is excluded from the CP metrics and from NROS CP amendments.

---

## 2. Licences to cut and small authorizations

The question asked at nearly every open house is **"which authority do I use?"** The choice is between a forestry licence to cut (FLTC), an occupant licence to cut (OLTC), a free use permit, a s.52 authorization, a SUP, or a cash sale. The scenarios below are the common answers.

### 2.1 Occupant licence to cut (B05): a mine, a utility, or a landowner with reserved timber

**The situation.** Someone with a right to occupy Crown land needs the timber on it cut or removed. Examples: a Land Act lease, a SUP, a mineral tenure, a transport permit, a range tenure (confirmed by legal advice in 2026), or private land where an old Crown grant reserved the timber. This was among the most frequent open-house topics, raised at nine sessions.

**How it runs.**

1. **Off-system.** Staff get proof of occupation (an application or offer is not enough) and confirm the applicant matches the holder. For mining, the mines permit or notice of work is required before issuing.
2. **FTA, CLIENT, GenTax.** Good standing check; a compliance and enforcement check.
3. **ECAS.** Over 2,500 m³ needs a full appraisal. Under that, a miscellaneous appraisal data submission. With no merchantable timber, photos.
4. **Off-system.** First Nations consultation; BCTS is consulted over 500 m³. Polygons must match the planned disturbance; no "blanket" OLTCs.
5. **ESF, SNCSC.** Spatial ideally comes through ESF; otherwise GIS builds it. Then conflicts, Exhibit A and approval.
6. **Off-system.** Staff draft from the template (cut only, or cut and remove) and collect a deposit.
7. **FTA.** The licence goes to HN. Staff fill tenure details (zone, dates, quota type, compliance code) and sale info, issue from the tenure application (HI), and add associated clients and files.

**Later in its life.**

- Amendments are by mutual consent and normally don't change pricing.
- Extensions are legally possible, but replacement about every 10 years is preferred.
- Government cannot close an OLTC early on its own.
- Closure comes at the end of the occupational tenure or the OLTC expiry, whichever is first:
  - stumpage invoice and deposit release;
  - waste decision;
  - every block to LC or S;
  - the licence to LC/HC;
  - retire.

**Variations.**

- An OLTC holder cannot hold a road permit.
- Government agencies are not "occupiers" and cannot hold an OLTC.
- Disallowed applications get a letter and status DD, or EE and deletion.
- BCER now issues some OLTCs (wind, solar, transmission, restoration).

### 2.2 Forestry licence to cut (B07): picking the right type

**The situation.** A small operator, First Nation, municipality or contractor needs a one-off cutting right.

**The common types.**

| Situation | Licence |
|---|---|
| Commercial firewood, danger trees, willow trimming | Cash sale, up to 50 m³, stumpage prepaid |
| Dead or damaged timber | Small-scale salvage, up to 2,000 m³ direct award; 2,000–5,000 m³ competitive |
| Timber already cut and decked | Decked-timber FLTC (remove only), or a TSL for more than 500 m³ |
| Community wildfire protection under an approved fuel plan | Wildfire risk reduction FLTC, any volume |
| Logging residue or abandoned piles | Fibre-recovery FLTC (unlimited while the parent licence is active), fibre supply licence plus fibre recovery permits, or SSS after the hazard-abatement window |
| Cone collection that needs cutting | FLTC, up to 50 m³ |
| Science, site preparation, controlled recreation areas | Scientific, site-prep, and other FLTC templates |

**How it runs.** Intake comes through a district small-scale salvage form; a provincial form was in soft rollout in 2026. Staff draft from the template with an Exhibit A. In **ESF, SNCSC and FTA** the licence runs the same way as an OLTC; cut blocks are optional for B07. Billing is through **HBS**. Volume estimates over 50 m³ need a professional's signature.

**Rules staff ask about.**

- FLTCs cannot be extended; a legislative change is being pursued.
- Road access needs a linked RP, or an exemption to use an existing road.
- Section 72/73 FLTCs must attribute volume to the underlying licensees. Their quota type mapping in FTA was being corrected by a data fix in 2026.

### 2.3 Free use permit (B10)

**The situation.** Timber at no charge, for one of these purposes:

- mining use on site;
- First Nations traditional and cultural use;
- schools;
- government cut-only under Forest Act s.52;
- FRPA s.52 incidental cutting.

**How it runs.**

1. **CLIENT, GenTax.** Client checks; route card.
2. **ESF, SNCSC.** GIS submits the polygon. Conflicts and Exhibit A follow.
3. **Off-system.** Staff draft from the template; the permittee signs, then the DDM. Over 50 m³ the DM signs.
4. **FTA.** Staff set dates and zone, approve, and issue. At the end the permit goes to HC and is retired.

**Variations.**

- **Personal-use** firewood, Christmas tree and school-firewood permits are issued through a web form and never enter FTA.
- The term is up to 1 year, or 5 for mining and treaty First Nations.

**Where it goes wrong.** Without spatial, FTA will not let a free use permit reach HI or take a client. Yet FRPA s.52 cutting on under 1 ha needs no spatial. A fix was "being considered".

### 2.4 Government cutting: Forest Act s.52 and FRPA s.52

**The situation.** The work is done by government or its agents: transportation gravel pits, recreation sites and trails, BC Hydro, or the wildfire service. They need to occupy land or cut timber in a provincial forest.

**How staff record it in FTA.**

| Right | FTA record | Spatial? |
|---|---|---|
| Use and occupy (gravel pit, research, comms) | **Map notation** with an FA52 purpose. It is held in a miscellaneous code "for now"; term and use go in notes. | Yes |
| Cut and remove | **B07** with purpose FA52 | Yes |
| Cut only, over 1 ha | **B10** with purpose FA52 | Yes |
| FRPA 52 incidental cutting | **B10**; notes state the authority and volume | Only over 1 ha |

The transportation ministry has held s.52 delegation for its own gravel pits since January 2026, so districts see fewer of these. Municipalities are not Crown agents. Removing timber always needs a Forest Act disposition, usually an FLTC.

### 2.5 Danger trees, powerlines and parks

- **A homeowner asks to remove danger trees on adjacent Crown land.** The homeowner sends photos, a report and a map. A small volume goes through a free use permit for personal firewood. Marketable timber gets a letter to fell and deck it for a later sale.
- **Powerline risk reduction with BC Hydro.** This is planned up to a year ahead with the DM. Options:
  - the existing licensee's CP or an amendment;
  - an FLTC or OLTC to Hydro;
  - an SSS licence to a third party;
  - Hydro fells and decks under its own Act, and the DM sells the timber or issues a free use permit.

  The guide dates from 2007, so it may be out of date.
- **Trees removed from a provincial park.** The options run by volume:
  - a timber-mark exemption;
  - cut and deck, then a BCTS sale;
  - an OLTC to a contractor, with the park use permit as the occupation right;
  - a competitive FLTC over 2,000 m³;
  - a First Nations direct award.

  Stumpage goes back to the park enhancement fund.

### 2.6 Oil and gas: master licences to cut

**The situation.** The Energy Regulator issues master licences to cut (MLTC) and their CPs in its one-stop process. The ministry keeps the stumpage determination.

**How it runs in FTA.** Statuses are set **by hand**:

- PI when the licence goes out for signature;
- HI when it is issued;
- HC once it has expired and been invoiced.

When BCER has entered an MLTC, the district checks the data before closing it. New wind and solar MLTC screens were looking for testers in 2026.

---

## 3. Special Use Permits

SUPs (S01/S02) let someone use Crown land in a provincial forest for a purpose that supports another authorization, without a Land Act tenure. Examples are a gravel pit, communication site, short-term logging camp, log dump, weather station or silviculture camp.

The regulation changed on **March 11, 2024** (OIC 119/2024):

- rent is now set by formula with no exemptions;
- term limits apply by purpose;
- clean-up liability now continues after expiry;
- some purposes, such as trapper cabins and private-land access, can no longer be SUPs.

Since July 2024 the DM holds the suspension and cancellation powers. The issuance decision cannot be delegated.

### 3.1 A new SUP: application to issuance

**The situation.** A forest licensee, mine or research body needs a site.

**How it runs.**

1. **E-mail.** The client sends the application form and a SUP plan to the district inbox. They need a client number, an ESF spatial submission and an overview map. An FN information-sharing summary, referrals and assessments are recommended.
2. **ESF.** If the client sent no ESF submission, the district asks for one or creates it. It is waived only in extenuating circumstances.
3. **SNCSC.** Status and clearance. If the site is not in a provincial forest or the use is not allowed, the application is rejected and referred to FrontCounter BC for a Land Act tenure.
4. **Off-system.** Referrals and First Nations consultation. If the plan is inadequate, staff send the **plan request letter**.
5. **Off-system.** Authorizations staff evaluate the application:
   - whether the purpose fits;
   - the plan, including clean-up;
   - the impacts;
   - the first-year rent;
   - the deposit;
   - the expiry date;
   - any extra conditions.
6. **Off-system.** Decision package to the DM. The DM approves; if all tests are met the DM *must* issue. A refusal gets the **disallowance letter**.
7. **Off-system.** The resource admin prepares the permit and sends the **issuance letter**. The client signs and returns it with the **deposit within 30 days**, and the DM countersigns. The SUP has no effect until countersigned. If 30 days pass, the **withdrawal letter** gives 5 business days before the application is rejected from FTA.
8. **FTA.** The resource admin records the SUP: holder, purpose code, area, deposit type and amount, annual charge, dates and status. Regional GIS is notified.
9. **Off-system.** BC Assessment is notified for property tax.
10. **GBS.** The first-year charge is invoiced separately and is due 60 days after issuance.

**Variations.**

- **Not needed:** a temporary helipad on an active CP landing, aggregate inside a road permit's area, or activity inside a Land Act tenure or mining tenure.
- **Government** uses a s.52 authorization instead.
- **Must issue:** mining access, where the holder has a Mines Act permit.
- **Multi-purpose SUP:** the shortest term applies, the highest rate applies over the whole area, and the deposits add up.
- **Timing:** approval normally takes 3–6 months. The delays come from incomplete plans, consultation and the ESF requirement.

### 3.2 Road SUPs: spatial in RRS, billing in FTA

**The situation.** A mining or other resource proponent needs a road. Forestry roads use road permits instead.

**How it runs.**

1. The application comes in on the road SUP form, with a professionally designed road for complex crossings.
2. **ESF → RRS.** Spatial goes into RRS: S02 for non-forestry roads, S01 for forestry roads.
3. **SNCSC.** The road must not overlap an existing road authorization. Evaluation and issuance follow as for a new SUP, using the road template.
4. **RRS → FTA.** RRS computes the area as length × right-of-way width (default 75 m) and recomputes it whenever a section changes. Billing information entered in RRS updates FTA, "where the billing occurs". This has been live since July 2025.

**Where it goes wrong.** At a 75 m right-of-way, area-based rent becomes "astronomical". Staff invite holders to amend the permit to the real width. That amendment can also add a term to a road SUP that never had an expiry (stored as 9999; FTB has been removing these).

### 3.3 Silviculture and wildlife camps: the seasonal crunch

**The situation.** Planting and brushing crews need camp sites for 3–5 weeks, with access by May. Contracts are often awarded late, and a SUP takes 3–6 months.

**The four options, in order of preference.**

1. **Amend an existing SUP** to add camps, for up to 5 years.
2. **Multi-site, multi-year SUP.**
   - At most **5 sites at a time in FTA**, charged as one site ($500).
   - Sites to drop are notified by **Nov 30**; additions are submitted through ESF by **Jan 31**.
   - A clean-up notice is due 1 week after leaving each site.
3. **Short-notice SUP**, for when there is less than 6 weeks' notice (wildfire, access).
   - 45 days, with **no ESF**.
   - Only on ground already statused inside an existing authorized area, with that holder's written consent.
4. **Normal site-by-site SUP**, up to 5 years.

For all of them the district inbox gets 72 hours' notice before occupation. Delays lead to unauthorized camps, which draw tickets or trespass notices.

### 3.4 Monthly: SUP annual charge (rent) invoicing

**The situation.** A SUP is billed one year in advance, on its anniversary.

**How it runs.**

1. **FTA.** Run the report of next month's anniversaries.
2. **Off-system.** Get the land value from the BC Assessment roll. In year 1, or where there is no assessed value (roads), use the regional **zone value** per hectare.
3. **Off-system.** Calculate the charge:
   - **Flat rates:** education and research $500; silviculture or wildlife treatment $0; their camps $500.
   - **Otherwise** the greater of the minimum or 7.5% of land value. Lookouts and weather stations are 4.5% with a $500 minimum. Industrial uses have an $850 minimum.
   - **Roads:** 7.5% × 2 × zone value, $850 minimum, $20,000 maximum.
4. **FTA.** Enter the charge, then generate the invoice in the annual rent and fees screen, **no more than 28 days before the anniversary**. Earlier than that risks charging undeserved interest.
5. **GBS.** The invoice is issued and collected. The holder pays within 60 days.

**Rules.**

- Bill only active SUPs (HA, HI, LC, HS); never closed, cancelled or expired ones.
- Mid-year adjustments, credits, proration and refunds are done **in GBS, not FTA**.
- Never make an extension conditional on payment.

**The 2024–2025 transition.** Existing SUPs paid half the new charge for Apr 2024 – Apr 2025, with a floor of $675, or $500 for lookouts, weather stations and airstrips. Staff:

- ran reports two months ahead;
- sent a notice letter offering three choices (close, reduce area to actual use, or transfer);
- back-filled hectares, deposits, rent and BC Assessment roll and jurisdiction numbers in FTA.

Some invoices still went out late.

### 3.5 Changing a SUP: amendment, extension, replacement

**Amendment** (adding a purpose, reducing area, changing conditions).

- Minor changes use an FS3, numbered YYYY-01 and signed by both parties. Major changes use a new document with the same dates.
- BC Assessment is copied if the area changes.
- If the charge drops significantly, GBS prorates a refund.
- SUPs can also be **amalgamated** into one. The survivor carries every condition and enough deposit for all sites.

**Extension.**

- The holder applies at least 6 months before expiry; 12–18 months is preferred.
- The tests: the ancillary tenure is still held, conditions have been met, charges are paid, and the SUP is not suspended.
- Limits by purpose:
  - logging camps and processing sites: one 2-year extension;
  - dumps, sorts, scales, silviculture and the like: two 5-year extensions;
  - roads, quarries, communication sites and lookouts: 10-year terms, unlimited.
- An extension is a letter; it is **not an amendment** and gets no FS3.
- In **FTA** the **extension counter** goes up. If the DM has not decided by the expiry date, the holder may carry on.

**Replacement.**

- A pre-2024 SUP reaching expiry gets a one-time **replacement** that restarts its term under the new rules.
- The SUP number stays the same, and staff reset the FTA extension counter to 0.
- A new SUP over a closed one gets a new number.

**No longer allowed as a SUP.** Long-term logging camps, mill sites, trapper cabins and SUPs without an ancillary tenure:

1. The holder gets a no-replacement notice 15–18 months before expiry.
2. They choose clean-up or a Land Act application, and must apply within 3 months.
3. The DM can extend up to 2 years while Lands decides. Land Act tenure takes 2–4 years.
4. A "lands package" goes to the Lands officer.

### 3.6 Assigning a SUP to a new holder

**The situation.** A camp, sort or road is sold or taken over.

**How it runs.**

1. The current holder and the recipient send a joint **request for intended assignment**. The recipient accepts the site "as is", with every liability.
2. Staff send the **acceptance letter**. For higher-risk sites the DM may ask for site assessments.
3. The DM refuses if the purpose changes or the SUP is non-compliant.
4. The recipient posts its deposit. The **FS3 assignment** is signed, the old deposit is released, and the new-holder and previous-holder letters go out.
5. **FTA.** The holder changes; the docs imply this but don't spell it out. The new holder is billed from the next anniversary, with no credit to the old one.

For high-risk uses such as logging camps, the guidance prefers that the current holder closes the SUP and the newcomer applies fresh.

### 3.7 Expiry, clean-up, closure and deposit return

**The situation.** A SUP approaches expiry, or the holder closes it early.

**How it runs.**

1. **FTA.** At least once a year, run a report of SUPs expiring within 2 years.
2. **Off-system.** Send the **expiry notice** 15–18 months ahead, offering closure and clean-up, or an extension or replacement. If the holder chooses closure, send the **clean-up requirements letter** at least a year ahead. In the last 6 months the site may be used only for clean-up.
3. **Off-system.** The holder decommissions the site:
   - removes buildings, tanks and scrap;
   - restores the site;
   - deactivates roads.

   Contaminated-site activities need a site disclosure to the environment ministry.
4. **Off-system.** The holder sends a **declaration of completion of obligations**. The DM verifies it, by field inspection if needed; this can wait for snow melt. Related permits and OLTCs must be closed.
5. **FTA.** **Close and retire** the SUP; billing stops.
6. **Off-system.** Send the **completion letter**. The Ministry of Finance returns the deposit within 12 months of expiry. BC Assessment is notified, otherwise property tax continues.
7. **GBS.** For early closure, a prorated refund above the minimum, at DM discretion, via an FS45E.

**Variations.**

- **Treaty areas:** the SUP ends on the treaty effective date.
- **Contamination:** the deposit can be held, or used for assessments.
- **Expired with clean-up unconfirmed** (a newer letter, December 2025): the holder has 30 days to say the site is cleaned, not cleaned, or still needed. Since 2024, former holders remain liable, and the DM can issue remediation orders.

**Where the docs disagree.**

- Whether the declaration needs a professional's signature.
- What HC and HX mean for SUPs. The billing guide gives them both ways round.

### 3.8 Suspension and cancellation

**Grounds.** Rent or deposit more than **6 months in arrears**, an ignored order, rights unused for 2 years, a holder who cannot be found or no longer exists, insolvency, or Forest Act non-compliance.

**How it runs.**

1. Staff consult decision support and legal counsel.
2. The **suspension letter**, effective at least 5 days after service.
3. The **cancellation letter**, effective at least 3 months after service, with 30 days to ask to be heard, and a Gazette notice.
4. **FTA.** The status changes. The documents imply HS, then cancelled, but don't name the steps.

A SUP must be suspended before it can be cancelled.

---

## 4. Area-based and major licences

### 4.1 Awarding a new woodlot licence

**The situation.** The district decides to offer a woodlot (A04 competitive, A44 direct award).

**How it runs.**

1. **FTA.** The resource admin adds the tenure, and FTA generates the W number. The woodlot forester wants the pending tenure in FTA as soon as possible so other staff can see it.
2. **GIS, ESF, SNCSC.** The boundary must not conflict with Crown grants, reserves or other area-based tenures. GIS submits a "managed licence" submission, with separate Schedule A (private) and B (Crown) map blocks and Exhibit As.
3. **BC Bid.** The offer is advertised at least 4 weeks before opening. Bids come with $1,000 deposits and are opened and scored.
4. **CLIENT, GenTax.** The winning bidder is registered and in good standing. Letters go to winners and losers.
5. **Finance.** The first-year rent is billed by hand, at Crown AAC × $0.60/m³.
6. **Off-system.** After the management plan is approved, the holder signs, then the DDM.
7. **FTA.** Staff complete sale info, associated clients, associated files (forest licences, road permits, SUPs, OLTCs, Lands files) and the AAC. The AAC drives annual rent. Staff approve the Exhibit A and record the mark designation.

**Status path.** HA when sent for signature, then HI.

**Where the docs disagree.** The woodlot term is given as both "not exceeding 20 years" and "10 years".

### 4.2 A licence awarded under a First Nations agreement: revenue-sharing fields

**The situation.** A licence is directly awarded under s.47.3, for example a forest tenure opportunity agreement, or carries Bill 28 volume.

**How it runs in FTA.**

- On the tenure: "Direct Award, Sec 47.3 FN Agreement" yes/no, mandatory for A29, A41 and A44, plus the maximum revenue-share volume.
- On each AAC line: "Revenue share?" and the Bill 28 volume.
- When a time-limited lump sum ends, **add a new AAC line**. Never update the old one, or the history is lost and revenue sharing carries on at the old figure.

### 4.3 A community forest or First Nations woodland licence too big for SNCSC

**The situation.** A new or renewed community forest or FN woodland licence covers tens of thousands of hectares. SNCSC times out on that many conflicts.

**How it runs.**

1. **ESF, SNCSC, FTA.** GIS splits the area into blocks of roughly 10,000 ha or less. Block A goes in as new and is cleared, approved and issued. Each further block goes in as an amendment, one at a time.
2. **SNCSC.** A custom Exhibit A covering every block goes on the last amendment, and is approved only after the legal document is signed.
3. **FTA.** A note explains the multi-block approach.

One single-piece community forest hung SNCSC and needed a data fix.

### 4.4 Woodlot replacement (every ~10 years)

**The situation.** By law, a replacement is offered in the 6 months after the 9th anniversary. Across all woodlots this is a steady workload.

**How it runs.**

1. **ESF.** GIS resubmits the **active** boundary as an amendment, even if nothing changed. Any pending spatial must be resolved first. Old 1–2 m slivers from survey linework are cleaned up.
2. **SNCSC.** Full re-status; often nothing has been statused for 10 years. A known bug labels Schedule A blocks as Schedule B, so staff edit the Exhibit A comments. The adjudication report is never attached to the licence.
3. **Off-system.** Good standing; the deposit is topped up to $1,000; replacement document and offer letter; BC Bid notice. The licensee has 3 months to accept, or the licence becomes non-replaceable.
4. **FTA.** Staff enter the **replaced date** and the new **current expiry**. The original effective date, initial expiry and term do not change. Approving in SNCSC applies any spatial change.

If the licensee doesn't sign, staff note it in FTA and on the file.

### 4.5 Private land in and out of woodlots

- **Removing Schedule A private land.**
  1. The Registrar removes "lying within Woodlot W…" from the private mark.
  2. GIS submits a retirement of the Schedule A map block.
  3. A new Exhibit A, and an FS3 signed by both parties.
  4. **FTA:** the private mark is removed from associated files, the AAC is reduced by the area, and notes are added.
  5. The region sends the documents to the Land Title Survey Authority to remove the title notation.
- **Private-land blocks managed under a woodlot or TFL.** These must be submitted spatially with the private mark as "owned by". Never create them by hand in FTA: FTA assumes Crown, and WASTE then needs a data fix.

### 4.6 Unpaid rent, suspension, cancellation, closure and retirement

- **Unpaid woodlot rent.**
  1. Demand letter; the deposit is applied and must be repaid within 14 days.
  2. Notice of suspension, with an opportunity to be heard.
  3. Notice of cancellation, effective at least 3 months later, with a Gazette notice.

  The FTA status is not documented. HX is supposed to be only for violations, so this is an open question.
- **Closing a woodlot.**
  1. Check compliance and enforcement tickets and orders; every CP must already be closed.
  2. **FTA:** LC, then HC.
  3. Release the deposit via an FS45E, or release the letter of credit.
  4. **FTA:** close child associated files not tied to another parent, add notes on the reason (amalgamation, transfer, no logging), and **Retire**.
  5. Remove the woodlot reference in CLIENT and close the EDRMS file.

### 4.7 Timber licence elimination and retirement

**The situation.** A TL holder, mostly on Vancouver Island and the South Coast, asks for harvested area to be eliminated from the TL.

**How it runs.**

1. **E-mail, ESF.** The holder sends a request and a spatial submission. Staff check the totals.
2. **FTA.** Staff look at prior eliminations on the TL's sections and blocks; the new shape must include them.
3. **GIS, SNCSC.** Review against the TL and elimination layers. Resolve conflicts, and stamp the Exhibit A with the **net TL hectares remaining** per block.
4. **FTA.** Note "Elimination Processed" with the date. E-mail the region for finance tracking.
5. **Final block.** Confirm there are no remaining obligations. The region retires the TL on the TL block summary.

The guides disagree on whether eliminations go through SNCSC at all.

### 4.8 Surrendering a Forest Act agreement

**The situation.** A holder gives up a TFL, community forest, woodlot, licence or TL.

**How it runs.**

1. **Off-system.** The holder applies with:
   - an obligations report;
   - inventories;
   - road, hazard, waste and payment status;
   - RESULTS reports;
   - a Band Council Resolution, for a First Nation.
2. **FTA.** Staff check active CPs and block statuses.
3. **HBS.** Staff check cut control.
4. **Off-system.** Checklist and briefing note. A suspension blocks the surrender.

The FTA status that results (HRS or HC) is not stated.

### 4.9 Transfers, subdivisions and special purpose areas

- CPs move only with their licence. Road permits can be transferred on their own.
- In a subdivision or a special purpose area, **keep timber mark and CP records under both the original and the new licence**, so that appraisal reconciliation after harvest still works. Don't remove the original mark records too early.

---

## 5. Private timber marks

### 5.1 A landowner needs a timber mark to sell logs from private land

**The situation.** This is common. It is free, the standard is 21 working days, and a mark lasts 5 years (or until the woodlot or TFL expires).

**How it runs.**

1. **Off-system.** The FS361 form is signed by every registered owner (or under power of attorney). Staff view ID but don't keep it. Cases involving an Indian Reserve or a deceased owner go to the Registrar first.
2. **LTSA, BC Registry.** Title and names match; company signing authority is confirmed.
3. **CLIENT.** Create or update the client. This feeds the certificate.
4. **FTA.** Search existing marks by client. Enter the mark application (legal description, PIDs, hectares) and associated clients, then **Submit to HQ**. Status **PA → PI**.
5. **E-mail.** The package goes to the Registrar.
6. **FTA.** The Registrar issues the mark: **HN**. The district prints from the application or amendment list, or acknowledges it, and the mark goes to **HI**. Scale sites need HI.
7. **Renewal or amendment** is done on the amendment tab. An expired mark (HX) must be set back to HI first.

**Status path.** Expiry sets **HX** automatically 3 months after the expiry date. A mark is not transferable, except with a woodlot or TFL.

**Where it goes wrong.** The status only moves on after the district prints or acknowledges. Disclosure is limited by FOI.

---

## 6. Spatial and data stewardship

### 6.1 GIS gatekeeping every incoming submission

**The situation.** Every ESF submission is checked automatically, but "a manual check must also be completed for each submission". Most submissions are CPs, road permits and licences to cut.

**How it runs.**

1. **ESF.** Download the XML.
2. **Attributes.** Check the client and location, district, management unit, naming rules, description, the private mark on Schedule A blocks, and the adjudication comments.
   - CP IDs are up to 3 characters with no I or O.
   - Block IDs are up to 10 characters, unique per mark.
3. **Spatial.** Check in GIS against imagery for slivers, coincident lines and accuracy.
4. **Phone or e-mail.** If anything fails, talk to the licensee, then reject or continue.

**The rule.** Ministry GIS staff **must not modify a licensee submission**; they may only accept or reject it.

### 6.2 Conflicts that need exclusion, save-and-except or referral

**How it runs.** GIS researches three questions: is it Crown land, is access on Crown land, and are prior rights compatible? "Never rely solely on one source."

**The outcome by type of interest.**

| Interest | Outcome |
|---|---|
| Private land, reserves, parks, leases | Physical exclusion |
| Highways, railways, Forest Service Roads | Exclusion by notation |
| Grazing, range, map notations, free use permits, powerlines | Save-and-except |
| Planning reserves, municipalities, mineral claims | Referral. No reply generally means no conflict. |

Referrals must be closed before issuance. Every exclusion and save-and-except should appear on page 2 of the Exhibit A. The guides admit that practice lapsed when FTA started.

### 6.3 A custom Exhibit A

**The situation.** The automatic map is poor: badly zoomed, or covering far-apart blocks.

**How it runs.**

1. **SNCSC.** Regenerate at a chosen size, scale and orientation.
2. If that is still poor, GIS builds the map in ArcGIS, copying all header information and adding exclusions, and uploads it.

Once attached to the legal document, the Exhibit A must never be altered; it may be used in court. Regenerating in SNCSC also updates the image in FTA.

### 6.4 Recording a specified tree (map notation)

**The situation.** A licensee finds a specified ("big") tree and must report it within 30 days. The regulation has been in force since September 2020.

**How it runs.**

1. **Off-system.** The licensee sends the form; the DM forwards it to GIS.
2. **GIS.** Draw a 56 m buffer.
3. **ESF.** Submit it as a map notation. This involves a chain of workarounds: a miscellaneous type, hand-edited XML, and ESF only in an old browser.
4. **SNCSC.** Conflicts; any active harvest tenure on it is reported to tenures.
5. **FTA.** Set the zone to "SPEC" and the type to SPECTREE, with notes: location, species, size, licensee and date.
6. **SNCSC, FTA.** Approve and issue.
7. **E-mail.** Notify the licensee and the forest analysis branch.

**Status path.** HI from the date the tree was identified; HC when it is destroyed. The guides disagree on whether map notations stay "Approved" or go to HI.

### 6.5 Range agreements through status and clearance

**The situation.** A range agreement is new or amended.

**How it runs.**

1. **ESF.** Range staff or GIS submit it. FTA moves the file PA → PE, and the tenure application shows "lobby", then "inbox".
2. **SNCSC.** Conflicts often exceed 500 rows, "overwhelmingly of no consequence", and are batch-resolved.
3. **SNCSC.** Exhibit A regeneration can take hours, so uploading a PDF is faster.
4. **SNCSC.** Approve once the documents are signed.

Submissions can sit "in lobby" for days.

### 6.6 Retire, transfer, re-label, delete

- **Retire.** The tenure, or part of it, becomes historical: HC in FTA and RETIRED in BCGW, so it no longer appears as a conflict. Obligations must be met first.
- **Transfer or reassign.** Both sides need new Exhibit A maps.
- **Re-label.** This changes the business key and needs a new Exhibit A.
- **Delete.** Only for never-issued EE files. Files with child records need a data fix.

### 6.7 Something is stuck: asking for a data fix

**The situation.** Common causes:

- an ESF submission stays "Submitted" for over an hour;
- a submission is stuck in "Lobby";
- SNCSC says Approved but FTA still shows Inbox;
- a status was set by mistake.

**How it runs.** Since 2024, staff log a ticket in the Forest Tenures Data Ops portal, which is "the only way to guarantee prompt service".

**Requests staff make most.**

- Push a stuck submission through, or sync SNCSC and FTA statuses.
- Reject an application already approved in SNCSC.
- Fix non-consecutive postponements, or edit older holds.
- Change a cut block ID.
- Revert an accidental status change.
- Delete EE files with child records.
- Remove a road mark generated in error.
- Fix the reference-data mapping for s.72/73 quota types.

**The rule.** Don't resubmit as a workaround; it multiplies the tracing work.

---

## 7. Wildfire salvage: the seasonal cycle

**The situation.** After a fire season, districts manage salvage across five phases:

1. readiness, November–April, with a district strategy due by April;
2. during the fire;
3. early salvage, 0–6 months;
4. coordinated salvage, 6–24 months;
5. fibre recovery, 24–36 months and beyond.

The 2023–2025 fires left an estimated 3.4 million m³ of economical burnt timber across 64 fires.

**The work in FTA and around it.**

1. Review and amend existing CPs inside the perimeter first; an active CP keeps its rights. Then process new CPs. There is a 30-day First Nations consultation directive for salvage CPs and a 25-business-day issuance target.
2. **Blanket salvage CPs:** blocks of 15 ha or less, under 5,000 m³ and at least 80% burnt.
3. **Wildfire salvage opportunity agreements** lead to FLTCs with CPs, or NRFLs. Fireguard timber goes, in priority order, to the area's licensee or BCTS, then a BCTS sale, then First Nations, then small-scale salvage clients.
4. **ECAS:** a full appraisal, a comparative cruise (DM approval up to 5,000 m³, Regional Manager above), or a tabular short form.
5. **Ribbonless boundaries** (Interior, 2026–2030) need over 40% burnt, an approved comparative cruise and First Nations support. CP terms are 1–2 years, with a reconciled map by amendment before reappraisal.
6. **Volume attribution** between licences is decided by the regional executive director: same calendar year, before final cut control statements, and neither licence in overharvest.
7. **FTA:** salvage type WFC, fire harvesting reason and fire date on each block, plus postponements where access is lost.

**Pain points.** Low uptake, First Nations capacity, and competing applicants.

---

## 8. Reporting and monitoring

| Report or check | Who and when | What it is for |
|---|---|---|
| **Application metrics export** (FTA008) | District and regional staff, monthly and quarterly | Per-CP dates, NEW/AMEND, holds, days in process / on hold / net, wildfire flag. It covers CP applications on major-licence types only; BCTS is excluded. The target is **25 business days** (the old target was 40), but FTA counts calendar days, which confuses people. Negative net days signal an entry error. |
| **CPs due for closure** | District, periodically | Drives closure and year-end clean-up. |
| **SUP anniversaries next month** | Resource admin, monthly | Drives rent invoicing. |
| **SUPs expiring within 2 years** | District, at least yearly | Drives expiry notices. |
| **Small Scale Salvage Levy report** | District, quarterly | Check it against what is happening on the ground. |
| **Woodlot and TL AAC, revenue-sharing volumes** | District and region, as they change | Rent billing and First Nations revenue sharing depend on these being right. |

Districts asked for an **active-CP status report** and a **rejection-reason export**. Both were promised as "phase 2" in 2025, and it is unclear whether they were delivered.

---

## What staff struggle with

| Topic | What comes up | How often |
|---|---|---|
| Amendment vs reappraisal vs nothing | Which CP changes need an amendment | 6 open houses in 2026 |
| Which authority to use | FLTC vs OLTC vs s.52 vs SUP vs free use permit vs cash sale | Nearly every session |
| OLTC policy | Mining polygons, pricing, extensions, range holders, BC Hydro | 9 sessions, Jul 2025 – Nov 2026 |
| Dropping blocks | ESF resubmission vs HRS status; who makes the Exhibit A | Feb, Mar, Jul 2026 |
| Reject vs hold | The 21-day rule, whether a hold stops the clock, a CP held for its RP | Dec 2025, May–Jun 2026 |
| Postponement entry | Strict rules; mistakes need data fixes | Ongoing |
| Systems out of step | Lobby/Inbox, SNCSC vs FTA status, RRS vs FTA billing ("do not always remain aligned", Dec 2026) | Ongoing |
| Workarounds built into the process | One CP's fake SSS block, specified-tree XML editing, map notations in a misc code, free use permits needing spatial | Ongoing |
| Out-of-date guidance | Guides still say "approve in the FTA Inbox"; templates change often; guidance is hard to find | Ongoing |
| Waste, FOM, deposits | No such thing as a "waste exemption"; FOM portal limits; when to take a deposit | 2026 |

## Business changes 2024–2026 that shape the work

| When | Change | Effect on FTA work |
|---|---|---|
| Apr 1, 2024 | Bill 41: discretionary CP/RP decisions, conditions, mandatory refusal, FOM required | Conditions and rejection categories recorded in FTA; rules depend on the submission date |
| Mar 11, 2024 | New SUP regulation (OIC 119/2024): rent by formula, term limits, ongoing liability | Rent recalculated; extension counter reset on replacement; BC Assessment roll numbers back-filled |
| Jul 2024 | DM given SUP suspension and cancellation powers | — |
| Summer 2024 | FTA release: CP rejection list, issuance conditions, multi-block suspensions, fire date and reason | New CP and block functions |
| Nov 2024 | ~30,000 unused tenure IDs reused for A01, A41, A18 and B07 | Applicants see non-sequential numbers |
| Jul 1, 2025 | CP application metrics move from ATS into FTA; FN consultation gets its own dates | Holds and dates entered in FTA |
| Jul 2025 | RRS calculates road SUP area and feeds FTA billing | SUP billing data comes from RRS |
| 2025–2026 | BCER delegation for OLTC/MLTC (wind, solar, transmission) | BCER enters records; district checks |
| Jan 2026 | Transportation ministry holds s.52 for its own gravel pits | Fewer district FA52 records |
| Apr–May 2026 | CP/RP rejection procedures; on-hold instructions; new provincial application form | Standard reasons in FTA |
| 2026 | Special purpose areas; residual fibre guidance; provincial FLTC/SSS form | Licence area removals; unlimited-volume fibre FLTCs |
| Dec 2026 | Forest Road Administration Manual | RP–licence linkage and marks on road permits |
| **Early 2027** | **New FTA under testing.** Branch is recruiting GIS, resource admin and authorization staff as testers. | This project |

## What this means for the new FTA (our reading)

These are inferences from the scenarios above. They are not requirements the client has stated, and each needs confirming.

- **Application tracking is now first-class.** Received and accepted dates, holds with reasons, FN consultation dates, decision and issued dates, and the metrics export are now how CP performance is managed. Expect scrutiny of calendar vs business days.
- **The SNCSC hand-off is the hinge.** Approval in SNCSC drives HN, and "Issue Permit" in FTA drives HI. Stuck states (Lobby, Inbox vs Approved) are the most common data fix.
- **Postponement entry is error-prone.** Data fixes are expensive, and staff have asked to be able to edit postponements.
- **Hand-entered statuses persist** for oil and gas, BCER records, One CP blocks from notices of commencement, and legacy clean-up (EE, PP, ID, HX).
- **Workarounds may outlive the rebuild** unless replaced: the One CP fake SSS block, map notations in a misc code, the specified-tree XML editing, and free use permits needing spatial.
- **Billing touches several systems.** The SUP rent preparation screen is in FTA, the area for road SUPs comes from RRS, and adjustments are in GBS.
- **Retire matters outside FTA.** Retiring is what removes spatial from the conflict layers other agencies rely on.

## Open questions

Collected from the sources: gaps, and places where they contradict each other.

1. **HN label.** "Approved (Not Issued)" or "Issued but Not Printed"? Is PI distinct from PE for CPs?
2. **HC and HX for SUPs.** The billing guide gives both meanings. Which status does a cancelled SUP or woodlot get, given that HX is said to be "only for violations"?
3. **Surrendered agreements.** HRS or HC? Is DD still used?
4. **Free use permits without spatial.** Should a B10 be able to reach HI and take a client without spatial, given that FRPA 52 cutting on under 1 ha needs none?
5. **Map notations.** Do they stay "Approved" or go to HI? Is a dedicated FA52 type planned? Is the specified-tree workaround still current, and is BIGTREE retired?
6. **One CP.** Replace the fake SSS block with a proper flag?
7. **Block drops.** Should the HRS path keep spatial until expiry, as the procedure says?
8. **Take-or-pay on surrender.** Does road felling count as harvest started? The two manuals conflict.
9. **The 45-day rule.** Is the 45-day notice (older manuals, One CP guide) still a rule, or replaced by the 21-business-day rejection rule?
10. **Extensions.** Does FTA store the extension fee and waiver, or only the extended date, reason and count?
11. **Transfers and suspensions.** Which FTA steps apply to CP transfers, suspensions, and designated or special purpose area actions? The sources don't say.
12. **SUP data.** Where do SUP purpose codes, deposits (type, amount, linked deposit, release), BC Assessment roll and jurisdiction numbers, and multi-site camps live in FTA?
13. **No-expiry SUPs.** Is the 9999 → blank clean-up done? How should they appear in expiry reports?
14. **SUP declaration.** Does it need a professional's signature? The two clean-up guides differ.
15. **Woodlot term.** 20 years or 10?
16. **TL eliminations.** Do they go through SNCSC?
17. **The Inbox.** Guides still say "approve in the FTA Inbox" for woodlots, OLTCs, free use permits and specified trees. Is anything still Inbox-dependent?
18. **Phase 2 items.** Were the rejection-reason export and the active-CP report delivered?
19. **BCER records.** What does "the district checks the data before closing" mean for BCER-entered MLTCs and OLTCs?
20. **Mountain Resorts Branch** has no org unit in FTA. Does the new FTA need one?
21. **Feature admin.** Where does the "feature admin" permission (transfer, retire, delete) live? FTA_FEATURE_ADMIN is named in ADAM but missing from its role table.
22. **Powerlines.** Is the 2007 powerline guide still practice?

## Sources

All from the client's shared folders (December 2026). Older superseded versions were used only where the current version is silent.

| Area | Documents |
|---|---|
| Cutting permits | CP Administration Manual v1.0 (Nov 2024); CP and Road Admin Manual v6 (Apr 2023); FA Bulletins #15 (CP/RP discretion, 2024) and #16 (postponements, May 2025); interim guidance on refusals and RP issuance (2024); CP/RP Application Rejection Procedures (Apr 2026); CP On-Hold Instructions (May 2026); provincial CP/RP route card (Apr 2025); CP user guides (approve/issue/reject, Mar 2025; draft user guide); FTA Metrics getting-started guide (Feb 2026) and demo transcripts (May 2025); postponement, extension and rescind entry guides; CP amendment for cutblock removal; CP amend process chart and webinar minutes (Oct 2021); NROS CP smartform test scripts (Sep 2021); Woodlot One CP guide (2021); BCTS permit guide (Mar 2025); CP/RP training decks (2024–2025); application forms, expectation letter and letter templates; CP template guide v4 |
| SUPs | SUP Administration Guide – Issuance v3.08 (Jul 2026); Part 2 – Permit Administration and Clean Up v3.09 (Mar 2026); SUP issuance process flow; SUP training "Application to Expiry"; Expiry and Clean Up Procedures v1.00 (Sep 2025); Declaration of Completion form; silviculture camps interim guidance (Mar 2025); assignment guidance and templates (2023); OIC 119/2024 and 502/2024 materials, transition guidance and rent examples; Annual Rent Billing Procedures v3.6 (Apr 2024); SUP template letters; application forms (Jan 2026); special use code list |
| Other tenures | Area-Based Tenures User Guide (Feb 2026); Woodlot Replacement SOP; private land removal from a woodlot; OLTC user guides; free use permit process and route card; FLTC and MLTC Q&A decks; LTC selection checklists (2025); TL elimination procedures (2026) and reversions; agreement surrender application and checklist; provincial forest deletion guidebook; FA/FRPA s.52 guidance and submission guide; danger tree, powerline and parks guidance; wildfire salvage memo, playbook, strategy guidance and ribbonless boundary guidance (2025–2026); FN direct award fields sheet; Private Timber Mark Guide and brochure; Most Common Tenure Statuses quick reference (Feb 2025) |
| Spatial and access | Status, Clearance and Exhibit A manual (Parts 1–12); SNCSC user guides (forest and range); ESF user guide; specified tree map notation guides; geospatial technician orientation; tenure naming conventions; permit application workflow chart; ADAM access quick reference (Jul 2022) |
| Communications | Tenures Open House summaries (Jul 2025 – Nov 2026); Forest Tenures and Road Applications newsletters (2024–2025); Summer 2024 release notes; Forest Tenures FAQ (Aug 2021); user tips; FTA and RRS data fix advice; FTA 4.22 memo (2020); Forestry Application Alerts and IFP updates (2021–2023); Tenures Q&A decks (2020–2021) |
| Roads (touchpoints only) | RRS, road permit, road use permit and FSR user guides; Forest Road Administration Manual training (Dec 2026); SUP area calculation guide |
