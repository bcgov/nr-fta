# Legacy FTA: role and permission matrix

What each legacy FTA profile (WebADE role) could do, screen by screen and
button by button. This describes **legacy** FTA as it ran in production. For
the new application see [New FTA: role and permission matrix](new-app-role-matrix.md).

**Sources**

- **Action links:** the production `THE.FTA_ACTION_LNK` table for application
  `FTA`, from the business's export *FTA_ROLES_PERMISSIONS* (6,774 links: 17
  profiles × 866 actions). These are exact.
- **In-code rules:** the legacy source in `fta-archive`. Struts actions, forms,
  JSPs and PL/SQL packages narrow what a link allows, by org level, own
  district, record status and role. Section 6 summarises them.
- **Users:** the business's export *FTA-users* (46,618 user-profile rows,
  8,175 distinct user IDs). Section 1.1 covers it.

## Contents

1. [Profiles](#1-profiles)
2. [How legacy enforced access](#2-how-legacy-enforced-access)
3. [Screen access by profile](#3-screen-access-by-profile)
4. [Change actions per screen](#4-change-actions-per-screen)
5. [Changes by tenure file type](#5-changes-by-tenure-file-type)
6. [In-code rules on top of the links](#6-in-code-rules-on-top-of-the-links)
7. [Findings](#7-findings)

## 1. Profiles

| Column | Profile | What it was for | Closest new role (suggested) |
|---|---|---|---|
| SUP | `FTA_SUPER_USER` | Everything on most screens, and a few super-user-only fields (file type, admin org, district, payment method, any-status postponement) | Administrator |
| FEAT | `FTA_FEATURE_ADMIN` | Cut block relabel and delete, spatial features, regenerate Exhibit A | Harvesting Authority Senior Administrator (relabel, delete) |
| SADM | `FTA_SENIOR_ADMIN_STAFF` | Forest senior administration: status rollbacks, post-issue terms, postponements, suspensions, conditions, change mark designate | Harvesting Authority Senior Administrator |
| ADM | `FTA_ADMIN_STAFF` | District administration staff: tenure and permit saves in their own org | Harvesting Authority District Administrator |
| RTEB | `FTA_RTEB_HEADQUARTERS` | Resource Tenures and Engineering Branch (HQ): timber tenures, conditions, suspensions, batch | Administrator (headquarters) |
| FPB | `FTA_FPB_HEADQUARTERS` | Forest Practices Branch (HQ): range and recreation tenures, range billing | Range Headquarters Administrator |
| DFT | `FTA_DIST_FOREST_TECH` | District forest technician: timber tenures and cutting permits in their district | Harvesting Authority District Administrator |
| DRT | `FTA_DIST_RANGE_TECH` | District range technician: range files in their district | Range District Administrator |
| DMT | `FTA_DIST_MAP_TECH` | District mapping technician: map features, Exhibit A | — (inbox retired) |
| BCTS | `FTA_BCTS_OFFICE` | BC Timber Sales office: BCTS files (B07, U1, U2) and their permits | — |
| OGC | `FTA_OIL_GAS_COMMISION` | Oil and Gas Commission (now BC Energy Regulator): A11 files | — (Oil & Gas not in the new app) |
| MSRM | `FTA_MSRM_STAFF` | Former Ministry of Sustainable Resource Management: inbox adjudication | — (inbox retired) |
| RECHQ | `FTA_REC_HEADQUARTERS` | Recreation headquarters: any recreation project | — (recreation not in the new app) |
| REC | `FTA_REC_STAFF` | Recreation staff: recreation projects in their district or region | — |
| VIEW | `FTA_VIEW_ONLY` | Read-only | Viewer |
| XML | `FTA_XML` | System profile (XML/ESF submissions) | — (service account) |
| WS | `FTA_WEB_SERVICE` | System profile (web service) | — (service account) |

- The private mark roles (Timber Mark Headquarters and District
  Administrator) have no legacy profile of their own. Legacy decided
  headquarters vs district on FTA500–513 by the user's **org level** (section 2),
  whatever their profile.
- `FTA_DIST_SUBMIT_CLIENT` is defined in the code but has no links and no
  effect.

### 1.1 Users per profile

The *FTA-users* export identifies profiles by `AUTHORIZATION_PROFILE_ID`
(20 IDs), not by name, and nothing in the legacy source maps the IDs to names.
**Counts per profile are still to be added**, once the IDs are matched to names
in the database (the WebADE authorization profile table).

What the export does show:

| | Rows |
|---|---:|
| User-profile rows | 46,618 |
| Distinct user IDs | 8,175 |
| Government (IDIR, `GOV`) / business (BCeID, `BUP`) | 35,914 / 10,704 |
| Enabled / disabled | 45,046 / 1,572 |
| Marked deleted | 9,591 |

## 2. How legacy enforced access

- **Two layers.** A profile needed the action link to open a screen or press
  a button. The screen's own code then decided, often by **org level** and
  **own district**, whether the button was enabled and whether the save
  succeeded. A link is necessary, not sufficient.
- **Link keys.** The key is the Struts path upper-cased, plus `/<button
  label>` when a button was pressed (`FTA902CPDETAILACTION/Save`). Some tabs
  add the file type: `FTA920ASSOCLIENTSACTION/Save/A01` (section 5). The file
  type step reads `FTA_SCREEN_FILE_SECURITY`, which the business export does
  not include.
- **A missing link gave an error page on click, not a hidden button.** The
  menu and tabs were never filtered by role. Only Add New on the cut block
  screens greyed itself out from the link.
- **Org level** came from the user's *default org unit* (chosen on SIL99), not
  from the profile: **H** headquarters, **R** region, **D** district, **T**
  BCTS. With org level T, every private mark, range unit, archive and range
  billing screen was refused, even for senior admin.
- **File-level authority.** Many saves also required
  `FTA_FILE_CP_AUTHORITY(file type, level, user's org level)`, read from
  `FTA_FILE_LEVEL_AUTHORITY`. That table's rows are not in the export either.
- **Several profiles at once** were allowed, and every flag counted.

## 3. Screen access by profile

`E` = every change action on the screen; `e` = some of them (see section 4); `V` = opens it, no change actions; blank = no access.


### 3.1 Searches

| Screen | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| FTA001 Tenure Search <br>`FTA001TENURESEARCHACTION` | V | V | V | V | V | V | V | V | V | V | V | V | V | V | V | V |  |
| FTA001R Range Tenure Search <br>`FTA001RANGETENURESEARCHACTION` | V | V | V | V | V | V | V | V | V | V | V | V | V | V | V |  |  |
| FTA002 Timber Mark Search <br>`FTA002MARKSRCHACTION` | V | V | V | V | V | V | V | V | V | V | V | V | V | V | V | V |  |
| FTA003 Cut Block Search <br>`FTA003CUTBLKSRCHACTION` | V | V | V | V | V | V | V | V | V | V | V | V | V | V | V |  |  |
| FTA005 Harvesting Authority Search <br>`FTA005HARVESTINGAUTHORITYSEARCHACTION` | V | V | V | V | V | V | V | V | V | V | V | V | V | V | V |  |  |
| FTA005 Harvesting Authority Search (data key) <br>`FTA_005_HVA_SEARCH` | V | V | V | V | V | V | V | V | V | V | V | V | V | V | V |  |  |
| FTA006 Range Unit/Pasture Search <br>`FTA006RUSEARCHACTION` | V | V | V | V | V | V | V | V | V | V | V | V | V | V | V | V |  |
| FTA007 Recreation Search <br>`FTA007RECREATIONSEARCHACTION` | V | V | V | V | V | V | V | V | V | V | V | V | V | V | V |  |  |
| FTA008 Application Metrics Export <br>`FTA008METRICSSRCHACTION` |  | V | V | V |  | V | V |  |  | V | V | V |  |  | V |  |  |
| SIL001 Tenure Search (old, unmapped) <br>`SIL001TENURESEARCHACTION` | V | V | V | V | V | V | V | V | V | V | V | V | V | V | V | V |  |
| SIL002 Timber Mark Search (old, unmapped) <br>`SIL002MARKSRCHACTION` | V | V | V | V | V | V | V | V | V | V | V | V | V | V | V | V |  |
| SIL003 Cut Block Search (old, unmapped) <br>`SIL003CTBLKSHACTION` | V | V | V | V | V | V | V | V | V | V | V | V | V | V | V | V |  |
| SIL004 Management Unit Search <br>`SIL004MGMTSRCHACTION` | V | V | V | V | V | V | V | V | V | V | V | V | V | V | V |  |  |
| SIL21 Client Search <br>`SIL21CLIENTSEARCH` | V | V | V | V | V | V | V | V | V | V | V | V | V | V | V |  |  |

### 3.2 Tenures and tenure tabs

| Screen | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| FTA010 Add New Tenure <br>`FTA010ADDNEWTENUREACTION` | E | E | E | E | E | E |  | E |  | E | E |  |  |  |  |  |  |
| FTA100 Tenure <br>`FTA100TENUREACTION` | e | e | e | e | e | e | e | e | e | e | e | e | e | e | e |  |  |
| FTA101 Change Mark Designate <br>`FTA101CHANGEMARKDESIGACTION` | E | E | E |  | E | E |  |  |  | E |  |  |  |  |  |  |  |
| FTA131 Road Section (unmapped) <br>`FTA131ROADSECTIONACTION` | e | e | e | e | V | V | e | V | e | e | V | V | V | V | V |  |  |
| FTA132 Associated Marks (unmapped) <br>`FTA132ASSOMARKACTION` | V | V | V | V | V |  | V | V |  |  | V |  |  |  | V |  |  |
| FTA133 Road Section Transfer/Retire (unmapped) <br>`FTA133ROADSECTIONTRANRETACTION` | E | E | E | V |  |  | V |  | e | V |  |  |  |  |  |  |  |
| FTA140 Annual Cutting and Improvement Requirements <br>`FTA140ANLCTIMPRACTION` | E | E | E | E | E | V | E | V | V | E | E | V | V | V | V |  |  |
| FTA910 Associated Files <br>`FTA910ASSOFILEACTION` | e | e | e | e | e | V | e | e | V | e | e | V | e | e | V |  |  |
| FTA920 Associated Clients <br>`FTA920ASSOCLIENTSACTION` | E | E | E | e | e | V | e | e | V | e | e | V | V | V | V | V |  |
| FTA930 Allowable Annual Cut <br>`FTA930AACACTION` | e | e | e | e | E | V | V | V | V | e | V | V | V | V | V |  |  |
| FTA940 Sale Info <br>`FTA940SALEINFOACTION` | e | e | e | e | e | V | V | V | V | E | V | V | V | V | V |  |  |
| FTA950 Tenure Applications (old) <br>`FTA950TENUREAPPLACTION` | V | V | V | V | V | V | V | V | V | V | V | V | V | V | V |  |  |
| FTA950 Tenure Application List <br>`FTA950XTENAPPACTION` | E | V | E | V | V | V | V | V | V | V | V | V | V | V | V |  |  |
| FTA950 Issue Permit <br>`FTA950XTENAPPISSUEPERMITACTION` | E |  | E |  |  |  |  |  |  |  |  |  |  |  |  |  |  |
| FTA950 Professional Declaration <br>`FTA950XTENAPPPROFDECACTION` | V |  | V |  |  |  |  |  |  |  |  |  |  |  |  |  |  |
| FTA952 Tenure Application Detail (old) <br>`FTA952TENAPPDETACTION` | V | V | V | V | V | V | V | V | V | V | V | V | V | V | V |  |  |
| FTA952 Tenure Application Detail <br>`FTA952XTAMFDETACTION` | V | E | E | E | V | V | V | V | V | E | E | V | E | E | V |  |  |
| FTA953 Application Hold <br>`FTA953APPLICATIONHOLDACTION` |  | E | E | E |  |  |  |  |  | E | E |  | E | E |  |  |  |
| FTA954 Tenure Application History <br>`FTA954TENAPPHISTACTION` | e | e | e | V | V | V | V | V | V | e | V | V | V | V | V |  |  |
| FTA970 Forest Notes / Range Notes <br>`FTA970FORESTNOTESACTION` | e | e | e | e | e | e | e | e | e | e | e | e | e | e | V |  |  |
| FTA980 TL Block Summary <br>`FTA980TLBLOCKACTION` | E | E | E | e | V | V | e | V | e | V | V | V | V | V | V |  |  |

### 3.3 Cutting permits and cut blocks

| Screen | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| FTA231 Confirm Re-label / Delete Cut Block <br>`FTA231CONFIRMACTION` |  | V |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |
| FTA231 Cut Block Re-label <br>`FTA231CUTBLKRELABELACTION` |  | E |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |
| FTA901 Cutting Permit List <br>`FTA901CUTPERMLSTACTION` | E | e | E | V | e | V | V | V | V | V | e | V | V | V | V |  |  |
| FTA902 Permit Issuance Conditions <br>`FTA902CPCONDACTION` | E | E | E |  | E |  |  |  |  |  |  |  |  |  |  |  |  |
| FTA902 Cutting Permit Details <br>`FTA902CPDETAILACTION` | E | e | E | e | e | V | e | e | e | e | e | V | e | e | e | V |  |
| FTA902 Cutting Permit Postponements <br>`FTA902CPPOSTPONEMENTACTION` | E |  | E |  |  |  |  |  |  | E |  |  |  |  |  |  |  |
| FTA902 Legal Description <br>`FTA902LEGALACTION` | V | V | V | V | V | V | V | V | V |  | V | V | V | V | V | V |  |
| FTA903 Cut Block List <br>`FTA903CUTBLKLSTACTION` | E | E | E | e | e | V | e | V | V | V | e | V | V | V | V |  |  |
| FTA904 Cut Block Detail <br>`FTA904CUTBLKDETAILACTION` | E | E | E | e | e | V | e | V | V | e | e | V | V | V | V |  |  |
| FTA905 CP/CB Amendments <br>`FTA905BLKAMENDACTION` | E | E | E | E | E | E | E | E | E | e | E | E | E | E | E | e |  |
| FTA906 Road Amendments (unmapped) <br>`FTA906ROADAMENDACTION` | E | E | E | E | E | V | E | V | E | E | V | V | V | V | V |  |  |
| FTA907 Road Segments (unmapped) <br>`FTA907ROADSEGMENTSACTION` | E | E | E | E | V | V | E | V | E | E | V | V | V | V | V |  |  |
| FTA908 Assign Marks to Blocks <br>`FTA908HAULINGAUTHACTION` | E | E | E |  |  |  |  |  |  |  |  |  |  |  |  |  |  |
| FTA912 Suspend Multiple Blocks within Permit <br>`FTA912SUSPENDPERMITACTION` | E | E | E |  | E |  |  |  |  |  |  |  |  |  |  |  |  |
| FTA914 Suspend Cut Block <br>`FTA914SUSPENDBLOCKACTION` | E | E | E |  | E |  |  |  |  |  |  |  |  |  |  |  |  |
| FTA990 Harvest History <br>`FTA990HARVHISTACTION` | V | V | V | V | V | V | V | V | V | V | V | V | V | V | V | V |  |

### 3.4 Private marks

| Screen | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| FTA500 Application/Amendment List <br>`FTA500MARKLISTACTION` | E | E | E | e | E | e | e | e | e |  | e | e | e | e | e | e |  |
| FTA510 Mark Application (old) <br>`FTA510MARKAPPLICATIONACTION` | E | E | E |  | E | E | E | E | E |  | E | E | E | E | E | E |  |
| FTA510 Mark Application <br>`FTA510PRIVATEMARKACTION` | E | E | E | E | E | e | e | e | e | V | e | e | e | e | e | e |  |
| FTA511 Mark Land Index <br>`FTA511MARKLANDINDEXACTION` | V | V | V | V | E |  | V |  |  |  |  |  |  |  |  |  |  |
| FTA512 Private Mark Amendment <br>`FTA512MARKAMENDACTION` | E | E | E | E | E |  |  |  |  |  |  |  |  |  |  |  |  |
| FTA513 Private Mark Associated Clients <br>`FTA513PMCLIENTACTION` | E | E | E | E | E |  |  |  |  |  |  |  |  |  |  |  |  |

### 3.5 Range

| Screen | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| FTA100R Range Tenure <br>`FTA100RANGETENUREACTION` | e | E | E | E | e | e | e | E | e | E | e | V | e | e | V |  |  |
| FTA611 Grazing Rotations <br>`FTA611GRAZEROTATNACTION` | E | E | E | V | V | E | V | E | V |  | V | V | V | V | V |  |  |
| FTA612 Hay Cutting Rotations (old) <br>`FTA612HAYCUTROTACTION` | E | E | E |  |  | E |  | E |  |  |  |  |  |  |  |  |  |
| FTA612 Hay Cutting Rotations <br>`FTA612HAYCUTROTATACTION` | E | E | E | V | V | E | V | E | V |  | V | V | V | V | V | e |  |
| FTA613 Copy Grazing/Hay Cutting Rotations <br>`FTA613COPYGHROTAACTION` | E | E | E | V | E | E | V | E | V |  | V | V | V | V | V |  |  |
| FTA613R Range Usage <br>`FTA613RANGEUSAGEACTION` | e | e | e | e | e | e | e | E | e | e | e | e | e | e | V |  |  |
| FTA613R Range Usage History <br>`FTA613RANGEUSAGEHISTORYACTION` | V | V | V | V | V | V | V | V | V | V | V | V | V | V | V |  |  |
| FTA615R Associated Land Base <br>`FTA615RANGELANDBASEACTION` | E | E | E | E | E | E | E | E | E | E | E | E | E | E | V |  |  |
| FTA616 Rotation Detail <br>`FTA616ROTATIONDTLACTION` | E | E | E | V | V | E | V | E | V |  | V | V | E | E | E |  |  |
| FTA630 Maintain Range Unit/Pasture <br>`FTA630MNRGUNPSTACTION` | E | E | E | V | V | E | V | E | V |  | V | V | V | V | V |  |  |
| FTA920R Range Associated Clients <br>`FTA920RASSOCLIENTSACTION` | E | E | E | E | E | E | E | E | E | E | E | E | E | E | V |  |  |

### 3.6 Range billing and range admin

| Screen | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| FTA631R Manage Zone <br>`FTA631RANGEZONEACTION` | E | V | E | V | V | V | V | V | V | V | V | V | V | V | V |  |  |
| FTA640 Archive Tenures <br>`FTA640ARCHIVETENACTION` | E | E | E | V | V | E | V | E | V |  | V | V | V | V | V |  |  |
| FTA680 Tenure Billing Instructions <br>`FTA680TENUREBILLINGACTION` | E | E | E |  |  | E |  | E |  |  |  |  |  |  |  |  |  |
| FTA685 Pre Billing Report <br>`FTA685PREBILLINGREPORTACTION` | E | E | E |  |  | E |  | E |  |  |  |  |  |  |  |  |  |
| FTA686 Post Billing Report <br>`FTA686POSTBILLINGREPORTACTION` | E | E | E |  |  | E |  | E |  |  |  |  |  |  |  |  |  |
| FTA690 Tenure Approval Submission <br>`FTA690TENUREAPPROVALACTION` |  |  |  |  |  | E |  |  |  |  |  |  |  |  |  |  |  |
| FTA695 Invoice Preview <br>`FTA695INVOICEPREVIEWACTION` | V | V | V |  |  | V |  | V |  |  |  |  |  |  |  |  |  |
| FTA699 Rates and Fees Maintenance <br>`FTA699RATEFEEACTION` |  |  |  |  |  | E |  |  |  |  |  |  |  |  |  |  |  |

### 3.7 Recreation

| Screen | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| FTA700 Recreation Project List <br>`FTA700PROJECTLISTACTION` | V | V | V |  |  |  |  |  |  |  |  |  |  |  |  |  |  |
| FTA701 Recreation Project Details <br>`FTA701MAINTAINPROJECTACTION` | E | V | E | e | V | V | V | V | V | V | V | V | E | E | V |  |  |
| FTA702 Agreement Holder <br>`FTA702AGREEMENTHOLDERACTION` | E | V | E | V | V | V | V | V | V | V | V | V | E | E | V |  |  |
| FTA703 Structures <br>`FTA703STRUCTUREACTION` | E | V | E | V | V | V | V | V | V | V | V | V | E | E | V |  |  |
| FTA704 Activities <br>`FTA704ACTIVITYACTION` | E | V | E | V | V | V | V | V | V | V | V | V | E | E | V |  |  |
| FTA705 Trails (old) <br>`FTA705PATHACTION` | V | V | V | V |  |  |  |  | V |  |  |  | V | V | V |  |  |
| FTA705 Trail Segments <br>`FTA705TRAILSEGMENTSACTION` | E | V | E | V | V | V | V | V | V | V | V | V | E | E | V |  |  |
| FTA706 Objectives <br>`FTA706OBJECTIVESACTION` | E | V | E | V | V | V | V | V | V | V | V | V | E | E | V |  |  |
| FTA707 Defined Campsites <br>`FTA707DEFINEDCAMPSITESACTION` | E | V | E | V | V | V | V | V | V | V | V | V | E | E | V |  |  |
| FTA708 Recreation Comments <br>`FTA708COMMENTSACTION` | E | V | E | V | V | V | V | V | V | V | V | V | E | E | V |  |  |

### 3.8 Oil and gas

| Screen | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| FTA909 Cutting Permit Details - BC Energy Regulator <br>`FTA909OGDETAILACTION` | V | V | V | V | V | V | V | V | V | V | V | V | V | V | V |  |  |
| FTA945 BC Energy Regulator Invoice <br>`FTA945OGINVOICEACTION` | E | E | E | E | E | E | E | E | E | E | E | E | E | E | E |  |  |
| FTA977 BC Energy Regulator Comments <br>`FTA977OILGASCOMMENTACTION` | V | V | V | V | V | V | V | V | V | V | V | V | V | V | V |  |  |

### 3.9 Inbox and Exhibit A (retired)

| Screen | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| FTA300 Inbox Confirm <br>`FTA300CONFIRMACTION` | V | V | V |  |  |  |  | V | V | V | V | V |  | V |  |  |  |
| FTA300 Inbox <br>`FTA300NINBOXACTION` | E | E | E | V | V | V | V | E | e | E | E | E | V | E | V |  |  |
| FTA302 Exhibit A Clearance <br>`FTA302ADJUDCOMMENTACTION` | E | E | E |  |  |  |  | E | E |  |  | E |  |  |  |  |  |
| FTA304 Exhibit A - Tenure Map <br>`FTA304TENUREMAPACTION` | V | V | V | V | V |  | V | V | V | V | V | V | V | V | V | V |  |
| FTA305 Feature Image <br>`FTA305FEATUREMAPACTION` | V | V | V | V | V |  | V | V | V | V | V | V | V | V | V | V |  |
| FTA306 Regenerate Exhibit A <br>`FTA306REGENEXHIBITAACTION` | E | E | E |  |  |  |  | E | E | E | E | E |  | E |  |  |  |
| FTA307 Upload Exhibit A <br>`FTA307UPLOADEXHIBITAACTION` | E | E | E |  |  |  |  | E | E | E | E | E |  | E |  |  |  |
| FTA313 Map Report Action (unmapped) <br>`FTA313MAPREPACTIONACTION` | E | E | E |  |  |  |  | E | E |  |  | E |  |  |  |  |  |
| FTA315 Map Report Conflicts <br>`FTA315MAPOBJDETAILACTION` | E | E | E |  |  | V |  | e | E |  |  | E |  | V |  |  |  |
| FTA316 Map Listing (unmapped) <br>`FTA316MAPLISTINGACTION` | V | V | V |  |  |  |  | V | V | V |  | V |  | V |  |  |  |
| FTA319 Confirm Road Segments (unmapped) <br>`FTA319CONFIRMROADSEGMENTSACTION` | E | E | E |  |  | V |  | e | E | e |  | E |  | V |  |  |  |

### 3.10 Administration

| Screen | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| FTA230 Timber Mark Transfer <br>`FTA230MARKTRANFERACTION` | E | E | E |  | E | V |  |  |  | E |  |  |  |  |  |  |  |
| FTA670 Annual Rents and Fees Preparation <br>`FTA670RENTFEEACTION` | E | E | E |  | E |  |  |  |  | E |  |  |  |  |  |  |  |
| FTA675 Audit Report <br>`FTA675AUDITREPORTACTION` | E | E | E | E | E | E | E | E | E |  | E | E | E | E | E | E |  |
| SIL99 User Org Maintenance <br>`SIL99USERORGDEFAULTACTION` | E | E | E | E | E | E | E | E | E | E | E | E | E | E | E |  |  |

### 3.11 Navigation and framework

| Screen | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| Back <br>`BACKACTION` | V | V | V | V | V | V | V | V | V | V | V | V | V | V | V | V |  |
| Back to search <br>`BACKTOSEARCHACTION` | V | V | V | V | V | V | V | V | V | V | V | V | V | V | V | V |  |
| FTA000 Welcome <br>`FTA00WELCOMEACTION` | V | V | V | V | V | V | V | V | V | V | V | V | V | V | V |  |  |
| Private mark frame (index) <br>`FTAPRIVATEMARKINDEXACTION` | V | V | V | V | V | V | V | V | V | V | V | V | V | V | V |  |  |
| Private mark frame (top) <br>`FTAPRIVATEMARKTOPACTION` | V | V | V | V | V | V | V | V | V | V | V | V | V | V | V |  |  |
| Tenure frame (index) <br>`FTATENUREINDEXACTION` | E | E | E | E | E | E | E | E | E | E | E | E | E | E | E |  |  |
| Tenure frame (top) <br>`FTATENURETOPACTION` | V | V | V | V | V | V | V | V | V | V | V | V | V | V | V |  |  |
| Index <br>`INDEXACTION` | V | V | V | V | V | V | V | V | V | V | V | V | V | V | V | V |  |
| Paging <br>`PAGERACTION` | V | V | V | V | V | V | V | V | V | V | V | V | V | V | V | V |  |
| Link to RESULTS <br>`RESULTSLNKACTION` | V | V | V | V | V | V | V | V | V | V | V | V | V | V | V |  |  |

### 3.12 Data access keys (no screen)

| Screen | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| Batch processing <br>`BATCH_PROCESS` |  |  |  |  | E |  |  |  |  |  |  |  |  |  |  |  |  |
| FTA705 Trail delete <br>`FTA_705_DELETE_TRAIL` | E |  | E |  |  |  |  |  |  |  |  |  | E | E |  |  |  |
| FTA705 Trail read <br>`FTA_705_GET_TRAIL` | V | V | V | V | V | V | V | V | V | V | V | V | V | V | V |  |  |
| FTA705 Trail save <br>`FTA_705_SAVE_TRAIL` | E |  | E |  |  |  |  |  |  |  |  |  | E | E |  |  |  |
| FTA705 Trail search <br>`FTA_705_SEARCH_TRAIL` | V | V | V | V | V | V | V | V | V | V | V | V | V | V | V |  |  |
| FTA708 Comment delete <br>`FTA_708_DELETE_COMMENT` | E |  | E |  |  |  |  |  |  |  |  |  | E | E |  |  |  |
| FTA708 Comment read <br>`FTA_708_GET_COMMENT` | V | V | V | V | V | V | V | V | V | V | V | V | V | V | V |  |  |
| FTA708 Comment save <br>`FTA_708_SAVE_COMMENT` | E |  | E |  |  |  |  |  |  |  |  |  | E | E |  |  |  |
| FTA708 Comment search <br>`FTA_708_SEARCH_COMMENT` | V | V | V | V | V | V | V | V | V | V | V | V | V | V | V |  |  |
| FTA909 O&G CP delete <br>`DELETE_OG_CP` | E |  | E | E |  |  |  |  |  |  | E |  |  |  |  |  |  |
| FTA909 Pipeline delete <br>`DELETE_OG_PIPELINE` | E |  | E | E |  |  |  |  |  |  | E |  |  |  |  |  |  |
| FTA909 Seismic delete <br>`DELETE_OG_SEISMIC` | E |  | E | E |  |  |  |  |  |  | E |  |  |  |  |  |  |
| FTA909 Pipeline segment read <br>`FTA_PIPELINE_SEGMENT_GET` | V | V | V | V | V | V | V | V | V | V | V | V | V | V | V |  |  |
| FTA909 Pipeline segment search <br>`FTA_PIPELINE_SEGMENT_SEARCH` | V | V | V | V | V | V | V | V | V | V | V | V | V | V | V |  |  |
| FTA909 Seismic line read <br>`FTA_SEISMIC_LINE_GET` | V |  | V | V |  |  |  |  |  |  | V |  |  |  |  |  |  |
| FTA909 Seismic line search <br>`FTA_SEISMIC_LINE_SEARCH` | V | V | V | V | V | V | V | V | V | V | V | V | V | V | V |  |  |
| FTA909 O&G CP read <br>`GET_OG_CP` | V | V | V | V | V | V | V | V | V | V | V | V | V | V | V |  |  |
| FTA909 O&G CP save <br>`SAVE_OG_CP` | E |  | E | E |  |  | E | E | E |  | E |  |  |  |  |  |  |
| FTA909 Pipeline save <br>`SAVE_OG_PIPELINE` | E |  | E | E |  |  | E | E | E |  | E |  |  |  |  |  |  |
| FTA909 Seismic save <br>`SAVE_OG_SEISMIC` | E |  | E | E |  |  | E | E | E |  | E |  |  |  |  |  |  |
| FTA909 O&G CP search <br>`SEARCH_OG_CP` | V | V | V | V | V | V | V | V | V | V | V | V | V | V | V |  |  |
| FTA945 O&G invoice <br>`FTA_945_OG_INVOICE` | E |  | E | E |  |  |  |  |  |  | E |  |  |  |  |  |  |
| FTA945 O&G invoice history <br>`FTA_OG_INVOICE_HISTORY` | V | V | V | V | V | V | V | V | V | V | V | V | V | V | V |  |  |
| FTA977 O&G comment save <br>`FTA_OG_COMMENT_SAVE` | E |  | E | E |  |  |  |  |  |  | E |  |  |  |  |  |  |
| FTA977 O&G comment search <br>`FTA_OG_COMMENT_SEARCH` | V | V | V | V | V | V | V | V | V | V | V | V | V | V | V |  |  |
| Web service: Exhibit A <br>`FTAWS_EX_WS` |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  | V |
| Web service: welcome <br>`FTAWS_WELCOME` |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  | V |
| Lookups (most screens) <br>`POPULATE_FORM` | V | V | V | V | V | V | V | V | V | V | V | V | V | V | V |  |  |
## 4. Change actions per screen

Each change action (button) and the profiles linked to it. File-type variants are in section 5.


### 4.1 Tenures and tenure tabs

#### FTA010 Add New Tenure (`FTA010ADDNEWTENUREACTION`)

| Action | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| Add New | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ |  | ✓ |  | ✓ | ✓ |  |  |  |  |  |  |

#### FTA100 Tenure (`FTA100TENUREACTION`)

| Action | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| Add New | ✓ | ✓ | ✓ |  | ✓ | ✓ |  | ✓ |  | ✓ | ✓ |  |  |  |  |  |  |
| Assign Mark Designate | ✓ | ✓ | ✓ |  | ✓ |  |  |  |  | ✓ |  |  |  |  |  |  |  |
| Change Mark Designate | ✓ | ✓ | ✓ |  | ✓ | ✓ |  |  |  | ✓ |  |  |  |  |  |  |  |
| Delete | ✓ | ✓ | ✓ | ✓ | ✓ |  | ✓ |  |  | ✓ |  |  |  |  |  |  |  |
| Generate Timber Mark | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ |  |  | ✓ |  |  | ✓ | ✓ |  |  |  |
| Replace Tenure | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ |  |  |
| Retire | ✓ | ✓ | ✓ |  |  |  |  | ✓ | ✓ | ✓ |  |  |  |  |  |  |  |
| Save | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ |  |  | ✓ |  |  | ✓ | ✓ |  |  |  |

#### FTA101 Change Mark Designate (`FTA101CHANGEMARKDESIGACTION`)

| Action | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| Save Designate | ✓ | ✓ | ✓ |  | ✓ | ✓ |  |  |  | ✓ |  |  |  |  |  |  |  |

#### FTA131 Road Section (unmapped) (`FTA131ROADSECTIONACTION`)

| Action | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| Delete Section(s) | ✓ |  | ✓ |  |  |  |  |  | ✓ |  |  |  |  |  |  |  |  |
| Re-label Section(s) |  | ✓ |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |
| Retire Section(s) | ✓ |  | ✓ | ✓ |  |  | ✓ |  | ✓ | ✓ |  |  |  |  |  |  |  |
| Save | ✓ | ✓ | ✓ | ✓ |  |  | ✓ |  | ✓ | ✓ |  |  |  |  |  |  |  |
| Transfer Section(s) |  | ✓ |  | ✓ |  |  | ✓ |  | ✓ | ✓ |  |  |  |  |  |  |  |
| Update | ✓ | ✓ | ✓ | ✓ |  |  | ✓ |  | ✓ | ✓ |  |  |  |  |  |  |  |

#### FTA133 Road Section Transfer/Retire (unmapped) (`FTA133ROADSECTIONTRANRETACTION`)

| Action | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| Delete | ✓ | ✓ | ✓ |  |  |  |  |  | ✓ |  |  |  |  |  |  |  |  |
| Re-label | ✓ | ✓ | ✓ |  |  |  |  |  |  |  |  |  |  |  |  |  |  |
| Retire | ✓ | ✓ | ✓ |  |  |  |  |  | ✓ |  |  |  |  |  |  |  |  |
| Transfer | ✓ | ✓ | ✓ |  |  |  |  |  | ✓ |  |  |  |  |  |  |  |  |

#### FTA140 Annual Cutting and Improvement Requirements (`FTA140ANLCTIMPRACTION`)

| Action | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| Save | ✓ | ✓ | ✓ | ✓ | ✓ |  | ✓ |  |  | ✓ | ✓ |  |  |  |  |  |  |
| Update | ✓ | ✓ | ✓ | ✓ | ✓ |  | ✓ |  |  | ✓ | ✓ |  |  |  |  |  |  |

#### FTA910 Associated Files (`FTA910ASSOFILEACTION`)

| Action | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| Delete | ✓ | ✓ | ✓ | ✓ |  |  | ✓ |  |  | ✓ |  |  |  |  |  |  |  |
| Save | ✓ | ✓ | ✓ | ✓ |  |  | ✓ |  |  | ✓ |  |  |  |  |  |  |  |

#### FTA920 Associated Clients (`FTA920ASSOCLIENTSACTION`)

| Action | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| Delete | ✓ | ✓ | ✓ |  | ✓ |  |  |  |  | ✓ | ✓ |  |  |  |  |  |  |

#### FTA930 Allowable Annual Cut (`FTA930AACACTION`)

| Action | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| Delete | ✓ |  | ✓ |  | ✓ |  |  |  |  | ✓ |  |  |  |  |  |  |  |
| Save |  |  |  |  | ✓ |  |  |  |  | ✓ |  |  |  |  |  |  |  |
| Update | ✓ |  | ✓ |  | ✓ |  |  |  |  | ✓ |  |  |  |  |  |  |  |

#### FTA940 Sale Info (`FTA940SALEINFOACTION`)

| Action | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| Save | ✓ | ✓ | ✓ | ✓ | ✓ |  |  |  |  | ✓ |  |  |  |  |  |  |  |

#### FTA950 Tenure Application List (`FTA950XTENAPPACTION`)

| Action | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| Generate Draft Permit | ✓ |  | ✓ |  |  |  |  |  |  |  |  |  |  |  |  |  |  |

#### FTA950 Issue Permit (`FTA950XTENAPPISSUEPERMITACTION`)

| Action | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| Upload | ✓ |  | ✓ |  |  |  |  |  |  |  |  |  |  |  |  |  |  |

#### FTA952 Tenure Application Detail (`FTA952XTAMFDETACTION`)

| Action | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| Edit Hold |  | ✓ | ✓ | ✓ |  |  |  |  |  | ✓ | ✓ |  | ✓ | ✓ |  |  |  |
| End Hold |  | ✓ | ✓ | ✓ |  |  |  |  |  | ✓ | ✓ |  | ✓ | ✓ |  |  |  |
| Place On Hold |  | ✓ | ✓ | ✓ |  |  |  |  |  | ✓ | ✓ |  | ✓ | ✓ |  |  |  |
| Save |  | ✓ | ✓ | ✓ |  |  |  |  |  | ✓ | ✓ |  | ✓ | ✓ |  |  |  |

#### FTA953 Application Hold (`FTA953APPLICATIONHOLDACTION`)

| Action | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| Delete Hold |  | ✓ | ✓ | ✓ |  |  |  |  |  | ✓ | ✓ |  | ✓ | ✓ |  |  |  |
| End Hold |  | ✓ | ✓ | ✓ |  |  |  |  |  | ✓ | ✓ |  | ✓ | ✓ |  |  |  |
| Place On Hold |  | ✓ | ✓ | ✓ |  |  |  |  |  | ✓ | ✓ |  | ✓ | ✓ |  |  |  |
| Save |  | ✓ | ✓ | ✓ |  |  |  |  |  | ✓ | ✓ |  | ✓ | ✓ |  |  |  |

#### FTA954 Tenure Application History (`FTA954TENAPPHISTACTION`)

| Action | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| Save | ✓ | ✓ | ✓ |  |  |  |  |  |  |  |  |  |  |  |  |  |  |

#### FTA970 Forest Notes / Range Notes (`FTA970FORESTNOTESACTION`)

| Action | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| Save | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ |  | ✓ | ✓ | ✓ |  |  |  |

#### FTA980 TL Block Summary (`FTA980TLBLOCKACTION`)

| Action | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| Retire | ✓ | ✓ | ✓ | ✓ |  |  | ✓ |  | ✓ |  |  |  |  |  |  |  |  |
| Un-Retire | ✓ | ✓ | ✓ | ✓ |  |  | ✓ |  | ✓ |  |  |  |  |  |  |  |  |

### 4.2 Cutting permits and cut blocks

#### FTA231 Cut Block Re-label (`FTA231CUTBLKRELABELACTION`)

| Action | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| Save |  | ✓ |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |

#### FTA901 Cutting Permit List (`FTA901CUTPERMLSTACTION`)

| Action | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| Add New | ✓ | ✓ | ✓ |  | ✓ |  |  |  |  |  | ✓ |  |  |  |  |  |  |
| Generate Road Mark | ✓ |  | ✓ |  |  |  |  |  |  |  |  |  |  |  |  |  |  |
| Save | ✓ |  | ✓ |  |  |  |  |  |  |  |  |  |  |  |  |  |  |
| Update | ✓ |  | ✓ |  |  |  |  |  |  |  |  |  |  |  |  |  |  |

#### FTA902 Permit Issuance Conditions (`FTA902CPCONDACTION`)

| Action | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| Delete Condition | ✓ | ✓ | ✓ |  | ✓ |  |  |  |  |  |  |  |  |  |  |  |  |

#### FTA902 Cutting Permit Details (`FTA902CPDETAILACTION`)

| Action | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| Add New | ✓ | ✓ | ✓ |  | ✓ |  |  |  |  |  | ✓ |  |  |  |  |  |  |
| Add Postponement | ✓ |  | ✓ |  |  |  |  |  |  | ✓ |  |  |  |  |  |  |  |
| Delete | ✓ | ✓ | ✓ |  | ✓ |  |  |  |  | ✓ | ✓ |  | ✓ | ✓ | ✓ |  |  |
| Delete Condition | ✓ | ✓ | ✓ |  | ✓ |  |  |  |  |  |  |  |  |  |  |  |  |
| Retire | ✓ | ✓ | ✓ |  |  |  |  | ✓ | ✓ | ✓ |  |  |  |  |  |  |  |
| Save | ✓ | ✓ | ✓ | ✓ | ✓ |  | ✓ |  | ✓ | ✓ | ✓ |  |  |  |  |  |  |
| Save Condition | ✓ | ✓ | ✓ |  | ✓ |  |  |  |  |  |  |  |  |  |  |  |  |

#### FTA902 Cutting Permit Postponements (`FTA902CPPOSTPONEMENTACTION`)

| Action | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| Delete | ✓ |  | ✓ |  |  |  |  |  |  | ✓ |  |  |  |  |  |  |  |
| Save | ✓ |  | ✓ |  |  |  |  |  |  | ✓ |  |  |  |  |  |  |  |
| Update | ✓ |  | ✓ |  |  |  |  |  |  | ✓ |  |  |  |  |  |  |  |

#### FTA903 Cut Block List (`FTA903CUTBLKLSTACTION`)

| Action | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| Add New | ✓ | ✓ | ✓ | ✓ | ✓ |  | ✓ |  |  |  | ✓ |  |  |  |  |  |  |
| Delete | ✓ | ✓ | ✓ |  |  |  |  |  |  |  |  |  |  |  |  |  |  |
| DeleteConfirm | ✓ | ✓ | ✓ |  |  |  |  |  |  |  |  |  |  |  |  |  |  |

#### FTA904 Cut Block Detail (`FTA904CUTBLKDETAILACTION`)

| Action | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| Add New | ✓ | ✓ | ✓ | ✓ | ✓ |  | ✓ |  |  |  | ✓ |  |  |  |  |  |  |
| Edit Suspension | ✓ | ✓ | ✓ |  | ✓ |  |  |  |  |  |  |  |  |  |  |  |  |
| Re-label | ✓ | ✓ | ✓ |  |  |  |  |  |  |  |  |  |  |  |  |  |  |
| Save | ✓ | ✓ | ✓ | ✓ | ✓ |  | ✓ |  |  | ✓ | ✓ |  |  |  |  |  |  |
| Suspend Cut Block | ✓ | ✓ | ✓ |  | ✓ |  |  |  |  |  |  |  |  |  |  |  |  |

#### FTA905 CP/CB Amendments (`FTA905BLKAMENDACTION`)

| Action | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| Amend Details | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ |  | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ |  |
| Assign Mark | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ |  |  |

#### FTA906 Road Amendments (unmapped) (`FTA906ROADAMENDACTION`)

| Action | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| Save | ✓ | ✓ | ✓ | ✓ | ✓ |  | ✓ |  | ✓ | ✓ |  |  |  |  |  |  |  |
| Update | ✓ | ✓ | ✓ | ✓ | ✓ |  | ✓ |  | ✓ | ✓ |  |  |  |  |  |  |  |

#### FTA907 Road Segments (unmapped) (`FTA907ROADSEGMENTSACTION`)

| Action | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| Save | ✓ | ✓ | ✓ | ✓ |  |  | ✓ |  | ✓ | ✓ |  |  |  |  |  |  |  |
| Update | ✓ | ✓ | ✓ | ✓ |  |  | ✓ |  | ✓ | ✓ |  |  |  |  |  |  |  |

#### FTA908 Assign Marks to Blocks (`FTA908HAULINGAUTHACTION`)

| Action | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| Assign Mark to All | ✓ | ✓ | ✓ |  |  |  |  |  |  |  |  |  |  |  |  |  |  |
| Generate | ✓ | ✓ | ✓ |  |  |  |  |  |  |  |  |  |  |  |  |  |  |
| Save | ✓ | ✓ | ✓ |  |  |  |  |  |  |  |  |  |  |  |  |  |  |
| Update | ✓ | ✓ | ✓ |  |  |  |  |  |  |  |  |  |  |  |  |  |  |

#### FTA912 Suspend Multiple Blocks within Permit (`FTA912SUSPENDPERMITACTION`)

| Action | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| Suspend Blocks | ✓ | ✓ | ✓ |  | ✓ |  |  |  |  |  |  |  |  |  |  |  |  |

#### FTA914 Suspend Cut Block (`FTA914SUSPENDBLOCKACTION`)

| Action | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| Delete Suspension | ✓ | ✓ | ✓ |  | ✓ |  |  |  |  |  |  |  |  |  |  |  |  |
| End Suspension | ✓ | ✓ | ✓ |  | ✓ |  |  |  |  |  |  |  |  |  |  |  |  |
| Save Suspension | ✓ | ✓ | ✓ |  | ✓ |  |  |  |  |  |  |  |  |  |  |  |  |
| Suspend Block | ✓ | ✓ | ✓ |  | ✓ |  |  |  |  |  |  |  |  |  |  |  |  |

### 4.3 Private marks

#### FTA500 Application/Amendment List (`FTA500MARKLISTACTION`)

| Action | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| Ack | ✓ | ✓ | ✓ | ✓ | ✓ |  |  |  |  |  |  |  |  |  |  |  |  |
| Delete | ✓ | ✓ | ✓ |  | ✓ | ✓ | ✓ | ✓ | ✓ |  | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ |  |

#### FTA510 Mark Application (old) (`FTA510MARKAPPLICATIONACTION`)

| Action | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| Assign Mark | ✓ | ✓ | ✓ |  | ✓ | ✓ | ✓ | ✓ | ✓ |  | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ |  |

#### FTA510 Mark Application (`FTA510PRIVATEMARKACTION`)

| Action | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| Add New | ✓ | ✓ | ✓ | ✓ | ✓ |  |  |  |  |  |  |  |  |  |  |  |  |
| Assign Mark | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ |  | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ |  |
| Save | ✓ | ✓ | ✓ | ✓ | ✓ |  |  |  |  |  |  |  |  |  |  |  |  |
| Submit to HQ | ✓ | ✓ | ✓ | ✓ | ✓ |  |  |  |  |  |  |  |  |  |  |  |  |

#### FTA511 Mark Land Index (`FTA511MARKLANDINDEXACTION`)

| Action | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| Delete |  |  |  |  | ✓ |  |  |  |  |  |  |  |  |  |  |  |  |
| Save |  |  |  |  | ✓ |  |  |  |  |  |  |  |  |  |  |  |  |
| Update |  |  |  |  | ✓ |  |  |  |  |  |  |  |  |  |  |  |  |

#### FTA512 Private Mark Amendment (`FTA512MARKAMENDACTION`)

| Action | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| Save | ✓ | ✓ | ✓ | ✓ | ✓ |  |  |  |  |  |  |  |  |  |  |  |  |

#### FTA513 Private Mark Associated Clients (`FTA513PMCLIENTACTION`)

| Action | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| Delete | ✓ | ✓ | ✓ | ✓ | ✓ |  |  |  |  |  |  |  |  |  |  |  |  |
| Save | ✓ | ✓ | ✓ | ✓ | ✓ |  |  |  |  |  |  |  |  |  |  |  |  |
| Update | ✓ | ✓ | ✓ | ✓ | ✓ |  |  |  |  |  |  |  |  |  |  |  |  |

### 4.4 Range

#### FTA100R Range Tenure (`FTA100RANGETENUREACTION`)

| Action | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| Add New | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ |  | ✓ |  | ✓ | ✓ |  |  |  |  |  |  |
| Delete | ✓ | ✓ | ✓ | ✓ | ✓ |  | ✓ | ✓ |  | ✓ |  |  |  |  |  |  |  |
| Retire | ✓ | ✓ | ✓ | ✓ |  |  |  | ✓ | ✓ | ✓ |  |  |  |  |  |  |  |
| Save | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ |  | ✓ |  |  | ✓ | ✓ |  |  |  |
| Save Condition |  | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ |  | ✓ |  |  | ✓ | ✓ |  |  |  |
| Update | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ |  | ✓ |  |  | ✓ | ✓ |  |  |  |

#### FTA611 Grazing Rotations (`FTA611GRAZEROTATNACTION`)

| Action | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| Delete | ✓ | ✓ | ✓ |  |  | ✓ |  | ✓ |  |  |  |  |  |  |  |  |  |
| Save | ✓ | ✓ | ✓ |  |  | ✓ |  | ✓ |  |  |  |  |  |  |  |  |  |
| Save Provision | ✓ | ✓ | ✓ |  |  | ✓ |  | ✓ |  |  |  |  |  |  |  |  |  |
| Update | ✓ | ✓ | ✓ |  |  | ✓ |  | ✓ |  |  |  |  |  |  |  |  |  |

#### FTA612 Hay Cutting Rotations (old) (`FTA612HAYCUTROTACTION`)

| Action | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| Save Provision | ✓ | ✓ | ✓ |  |  | ✓ |  | ✓ |  |  |  |  |  |  |  |  |  |
| Save Rotation | ✓ | ✓ | ✓ |  |  | ✓ |  | ✓ |  |  |  |  |  |  |  |  |  |

#### FTA612 Hay Cutting Rotations (`FTA612HAYCUTROTATACTION`)

| Action | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| Delete | ✓ | ✓ | ✓ |  |  | ✓ |  | ✓ |  |  |  |  |  |  |  |  |  |
| Save | ✓ | ✓ | ✓ |  |  | ✓ |  | ✓ |  |  |  |  |  |  |  | ✓ |  |

#### FTA613 Copy Grazing/Hay Cutting Rotations (`FTA613COPYGHROTAACTION`)

| Action | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| Save | ✓ | ✓ | ✓ |  | ✓ | ✓ |  | ✓ |  |  |  |  |  |  |  |  |  |

#### FTA613R Range Usage (`FTA613RANGEUSAGEACTION`)

| Action | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| Copy | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ |  |  |  |
| Delete |  |  |  |  |  |  |  | ✓ |  |  |  |  |  |  |  |  |  |
| New | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ |  |  |  |
| Save | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ |  |  |  |
| Update |  |  |  |  |  |  |  | ✓ |  |  |  |  |  |  |  |  |  |

#### FTA615R Associated Land Base (`FTA615RANGELANDBASEACTION`)

| Action | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| Remove | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ |  |  |  |
| Save | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ |  |  |  |
| Update | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ |  |  |  |

#### FTA616 Rotation Detail (`FTA616ROTATIONDTLACTION`)

| Action | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| Save | ✓ | ✓ | ✓ |  |  | ✓ |  | ✓ |  |  |  |  | ✓ | ✓ | ✓ |  |  |

#### FTA630 Maintain Range Unit/Pasture (`FTA630MNRGUNPSTACTION`)

| Action | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| Add New | ✓ | ✓ | ✓ |  |  | ✓ |  | ✓ |  |  |  |  |  |  |  |  |  |
| Delete | ✓ | ✓ | ✓ |  |  | ✓ |  | ✓ |  |  |  |  |  |  |  |  |  |
| Delete Range | ✓ | ✓ | ✓ |  |  | ✓ |  | ✓ |  |  |  |  |  |  |  |  |  |
| Save | ✓ | ✓ | ✓ |  |  | ✓ |  | ✓ |  |  |  |  |  |  |  |  |  |
| Save Range | ✓ | ✓ | ✓ |  |  | ✓ |  | ✓ |  |  |  |  |  |  |  |  |  |
| Update | ✓ | ✓ | ✓ |  |  | ✓ |  | ✓ |  |  |  |  |  |  |  |  |  |

#### FTA920R Range Associated Clients (`FTA920RASSOCLIENTSACTION`)

| Action | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| Delete Current Licensee | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ |  |  |  |
| Save | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ |  |  |  |

### 4.5 Range billing and range admin

#### FTA631R Manage Zone (`FTA631RANGEZONEACTION`)

| Action | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| Delete | ✓ |  | ✓ |  |  |  |  |  |  |  |  |  |  |  |  |  |  |
| Save | ✓ |  | ✓ |  |  |  |  |  |  |  |  |  |  |  |  |  |  |
| Update | ✓ |  | ✓ |  |  |  |  |  |  |  |  |  |  |  |  |  |  |

#### FTA640 Archive Tenures (`FTA640ARCHIVETENACTION`)

| Action | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| Archive | ✓ | ✓ | ✓ |  |  | ✓ |  | ✓ |  |  |  |  |  |  |  |  |  |

#### FTA680 Tenure Billing Instructions (`FTA680TENUREBILLINGACTION`)

| Action | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| Prepare | ✓ | ✓ | ✓ |  |  | ✓ |  | ✓ |  |  |  |  |  |  |  |  |  |

#### FTA685 Pre Billing Report (`FTA685PREBILLINGREPORTACTION`)

| Action | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| Submit | ✓ | ✓ | ✓ |  |  | ✓ |  | ✓ |  |  |  |  |  |  |  |  |  |

#### FTA686 Post Billing Report (`FTA686POSTBILLINGREPORTACTION`)

| Action | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| Submit | ✓ | ✓ | ✓ |  |  | ✓ |  | ✓ |  |  |  |  |  |  |  |  |  |

#### FTA690 Tenure Approval Submission (`FTA690TENUREAPPROVALACTION`)

| Action | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| Submit |  |  |  |  |  | ✓ |  |  |  |  |  |  |  |  |  |  |  |

#### FTA699 Rates and Fees Maintenance (`FTA699RATEFEEACTION`)

| Action | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| Save |  |  |  |  |  | ✓ |  |  |  |  |  |  |  |  |  |  |  |

### 4.6 Recreation

#### FTA701 Recreation Project Details (`FTA701MAINTAINPROJECTACTION`)

| Action | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| Add District | ✓ |  | ✓ |  |  |  |  |  |  |  |  |  | ✓ | ✓ |  |  |  |
| CancelFee | ✓ |  | ✓ | ✓ |  |  |  |  |  |  |  |  | ✓ | ✓ |  |  |  |
| DeleteAccess | ✓ |  | ✓ |  |  |  |  |  |  |  |  |  | ✓ | ✓ |  |  |  |
| DeleteAttachment | ✓ |  | ✓ |  |  |  |  |  |  |  |  |  | ✓ | ✓ |  |  |  |
| DeleteFee | ✓ |  | ✓ |  |  |  |  |  |  |  |  |  | ✓ | ✓ |  |  |  |
| Remove District | ✓ |  | ✓ |  |  |  |  |  |  |  |  |  | ✓ | ✓ |  |  |  |
| Save | ✓ |  | ✓ |  |  |  |  |  |  |  |  |  | ✓ | ✓ |  |  |  |
| SaveAttachment | ✓ |  | ✓ |  |  |  |  |  |  |  |  |  | ✓ | ✓ |  |  |  |
| UpdateFee | ✓ |  | ✓ |  |  |  |  |  |  |  |  |  | ✓ | ✓ |  |  |  |

#### FTA702 Agreement Holder (`FTA702AGREEMENTHOLDERACTION`)

| Action | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| Delete | ✓ |  | ✓ |  |  |  |  |  |  |  |  |  | ✓ | ✓ |  |  |  |
| Save | ✓ |  | ✓ |  |  |  |  |  |  |  |  |  | ✓ | ✓ |  |  |  |
| Update | ✓ |  | ✓ |  |  |  |  |  |  |  |  |  | ✓ | ✓ |  |  |  |

#### FTA703 Structures (`FTA703STRUCTUREACTION`)

| Action | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| Delete | ✓ |  | ✓ |  |  |  |  |  |  |  |  |  | ✓ | ✓ |  |  |  |
| Save | ✓ |  | ✓ |  |  |  |  |  |  |  |  |  | ✓ | ✓ |  |  |  |
| Update | ✓ |  | ✓ |  |  |  |  |  |  |  |  |  | ✓ | ✓ |  |  |  |

#### FTA704 Activities (`FTA704ACTIVITYACTION`)

| Action | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| Save | ✓ |  | ✓ |  |  |  |  |  |  |  |  |  | ✓ | ✓ |  |  |  |

#### FTA705 Trail Segments (`FTA705TRAILSEGMENTSACTION`)

| Action | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| Delete | ✓ |  | ✓ |  |  |  |  |  |  |  |  |  | ✓ | ✓ |  |  |  |
| Save | ✓ |  | ✓ |  |  |  |  |  |  |  |  |  | ✓ | ✓ |  |  |  |
| Update | ✓ |  | ✓ |  |  |  |  |  |  |  |  |  | ✓ | ✓ |  |  |  |

#### FTA706 Objectives (`FTA706OBJECTIVESACTION`)

| Action | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| Delete | ✓ |  | ✓ |  |  |  |  |  |  |  |  |  | ✓ | ✓ |  |  |  |
| Save | ✓ |  | ✓ |  |  |  |  |  |  |  |  |  | ✓ | ✓ |  |  |  |
| Update | ✓ |  | ✓ |  |  |  |  |  |  |  |  |  | ✓ | ✓ |  |  |  |

#### FTA707 Defined Campsites (`FTA707DEFINEDCAMPSITESACTION`)

| Action | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| Delete | ✓ |  | ✓ |  |  |  |  |  |  |  |  |  | ✓ | ✓ |  |  |  |
| Save | ✓ |  | ✓ |  |  |  |  |  |  |  |  |  | ✓ | ✓ |  |  |  |
| Update | ✓ |  | ✓ |  |  |  |  |  |  |  |  |  | ✓ | ✓ |  |  |  |

#### FTA708 Recreation Comments (`FTA708COMMENTSACTION`)

| Action | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| Save | ✓ |  | ✓ |  |  |  |  |  |  |  |  |  | ✓ | ✓ |  |  |  |

### 4.7 Inbox and Exhibit A (retired)

#### FTA300 Inbox (`FTA300NINBOXACTION`)

| Action | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| Approve | ✓ | ✓ | ✓ |  |  |  |  | ✓ |  | ✓ | ✓ | ✓ |  | ✓ |  |  |  |
| Reject | ✓ | ✓ | ✓ |  |  |  |  | ✓ | ✓ | ✓ | ✓ | ✓ |  | ✓ |  |  |  |

#### FTA302 Exhibit A Clearance (`FTA302ADJUDCOMMENTACTION`)

| Action | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| Adjudication | ✓ | ✓ | ✓ |  |  |  |  | ✓ | ✓ |  |  | ✓ |  |  |  |  |  |
| Exhibit A Cleared | ✓ | ✓ | ✓ |  |  |  |  | ✓ | ✓ |  |  | ✓ |  |  |  |  |  |
| Save | ✓ | ✓ | ✓ |  |  |  |  | ✓ | ✓ |  |  | ✓ |  |  |  |  |  |

#### FTA306 Regenerate Exhibit A (`FTA306REGENEXHIBITAACTION`)

| Action | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| Regenerate | ✓ | ✓ | ✓ |  |  |  |  | ✓ | ✓ | ✓ | ✓ | ✓ |  | ✓ |  |  |  |

#### FTA307 Upload Exhibit A (`FTA307UPLOADEXHIBITAACTION`)

| Action | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| Upload | ✓ | ✓ | ✓ |  |  |  |  | ✓ | ✓ | ✓ | ✓ | ✓ |  | ✓ |  |  |  |

#### FTA313 Map Report Action (unmapped) (`FTA313MAPREPACTIONACTION`)

| Action | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| Delete | ✓ | ✓ | ✓ |  |  |  |  | ✓ | ✓ |  |  | ✓ |  |  |  |  |  |
| Save | ✓ | ✓ | ✓ |  |  |  |  | ✓ | ✓ |  |  | ✓ |  |  |  |  |  |

#### FTA315 Map Report Conflicts (`FTA315MAPOBJDETAILACTION`)

| Action | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| Delete | ✓ | ✓ | ✓ |  |  |  |  |  | ✓ |  |  | ✓ |  |  |  |  |  |
| Resolve | ✓ | ✓ | ✓ |  |  |  |  |  | ✓ |  |  | ✓ |  |  |  |  |  |
| Resolve Checked Conflicts | ✓ | ✓ | ✓ |  |  |  |  | ✓ | ✓ |  |  | ✓ |  |  |  |  |  |
| Save | ✓ | ✓ | ✓ |  |  |  |  | ✓ | ✓ |  |  | ✓ |  |  |  |  |  |

#### FTA319 Confirm Road Segments (unmapped) (`FTA319CONFIRMROADSEGMENTSACTION`)

| Action | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| Consolidate | ✓ | ✓ | ✓ |  |  |  |  | ✓ | ✓ | ✓ |  | ✓ |  |  |  |  |  |
| Delete | ✓ | ✓ | ✓ |  |  |  |  |  | ✓ |  |  | ✓ |  |  |  |  |  |
| Save | ✓ | ✓ | ✓ |  |  |  |  | ✓ | ✓ | ✓ |  | ✓ |  |  |  |  |  |
| Update | ✓ | ✓ | ✓ |  |  |  |  | ✓ | ✓ | ✓ |  | ✓ |  |  |  |  |  |

### 4.8 Administration

#### FTA230 Timber Mark Transfer (`FTA230MARKTRANFERACTION`)

| Action | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| Save | ✓ | ✓ | ✓ |  | ✓ |  |  |  |  | ✓ |  |  |  |  |  |  |  |

#### FTA670 Annual Rents and Fees Preparation (`FTA670RENTFEEACTION`)

| Action | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| Prepare | ✓ | ✓ | ✓ |  | ✓ |  |  |  |  | ✓ |  |  |  |  |  |  |  |

#### FTA675 Audit Report (`FTA675AUDITREPORTACTION`)

| Action | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| Submit | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ |  | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ |  |

#### SIL99 User Org Maintenance (`SIL99USERORGDEFAULTACTION`)

| Action | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| Save | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ |  |  |

### 4.9 Navigation and framework

#### Tenure frame (index) (`FTATENUREINDEXACTION`)

| Action | SUP | FEAT | SADM | ADM | RTEB | FPB | DFT | DRT | DMT | BCTS | OGC | MSRM | RECHQ | REC | VIEW | XML | WS |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| Add New | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ |  |  |
## 5. Changes by tenure file type

Some tab actions are linked per file type (e.g. `FTA920ASSOCLIENTSACTION/Save/A01`). The cell lists the file types the profile may change; blank = none.

| Screen / action | SUP | FEAT | SADM | ADM | RTEB | DFT | DRT | BCTS | OGC | RECHQ | REC |
|---|---|---|---|---|---|---|---|---|---|---|---|
| FTA100 Tenure — Delete |  |  |  |  |  |  |  |  | A11 |  |  |
| FTA100 Tenure — Save |  |  |  |  |  |  |  |  | A11 |  |  |
| FTA910 Associated Files — Delete |  |  |  |  | A01,A02,A06,A28,A29,A30 |  | E01,E02,E03 H01,H02,H03 I02 | A20,A21,A22,A23,A24,A25,A26,A27 B01,B20,B21,B22,B23,B24 U1,U2 | A11 | F05 | F05 |
| FTA910 Associated Files — Save |  |  |  |  | A01,A02,A06,A28,A29,A30 |  | E01,E02,E03 H01,H02,H03 I02 | A20,A21,A22,A23,A24,A25,A26,A27 B01,B20,B21,B22,B23,B24 U1,U2 | A11 | F05 | F05 |
| FTA920 Associated Clients — Save | all 73 | all 73 | all 73 | all 73 | A01,A02,A06,A18,A28,A29,A30,A31,A41 B08,B09,B14 | all 73 | E01,E02,E03 H01,H02,H03 | A03,A20,A21,A23,A24,A25,A26,A27 B01,B07,B20,B21,B23,B40 U1,U2 | A11 |  |  |
| FTA920 Associated Clients — Update | all 73 | all 73 | all 73 | all 73 | A01,A02,A06,A18 B08,B09,B11,B12,B14,B17 J01,J02 | all 73 | E01,E02,E03 H01,H02,H03 | A03,A20,A21,A23,A24,A25,A26,A27 B01,B07,B20,B21,B23,B40 U1,U2 | A11 |  |  |
| FTA930 Allowable Annual Cut — Save | all 13 | all 13 | all 13 | A04,A44 | all 13 |  |  |  |  |  |  |
| FTA940 Sale Info — Save |  |  |  |  |  |  |  | all 17 |  |  |  |
| FTA954 Tenure Application History — Save |  |  |  |  |  |  |  | all 14 |  |  |  |
| FTA970 Forest Notes / Range Notes — Save |  |  |  |  | A01,A02,A06,A28,A30 |  |  |  | A11 |  |  |
| FTA980 TL Block Summary — Delete | A06 | A06 | A06 |  |  |  |  |  |  |  |  |
| FTA980 TL Block Summary — Save | A06 | A06 | A06 |  |  |  |  |  |  |  |  |
| FTA980 TL Block Summary — Update | A06 | A06 | A06 |  |  |  |  |  |  |  |  |

`all N` = every one of the N file types linked for that action.

## 6. In-code rules on top of the links

Paths are in `fta-archive/fta/source/ear/src/main/` (`java/ca/bc/gov/mof/fta/…`,
`webapp/…`) and `fta-archive/fta/database/ddl/` (PL/SQL). "Elevated" below
means senior admin, OGC, BCTS office or super user.

### 6.1 Everywhere

| Rule | Effect | Where |
|---|---|---|
| Org level T (BCTS) | Refused: FTA500, 510, 630, 640, 680, 685, 686, 690, 695, 699 | `FtaServlet.java:145-150, 251-266` |
| No FTA profile | Every request goes to the error page | `FtaUser.java:95-98`, `FtaServlet.java:90-99` |
| Search criteria | Admin org defaults to the user's org, still editable. FTA005 pre-fills the district for district users | `Fta001TenureSearchForm.java:412-419`, `HarvestingAuthoritySearchBOImpl.java:68-71` |

### 6.2 Tenures

| Screen | Rule | Where |
|---|---|---|
| FTA010 Add New Tenure | Refused unless the file type fits the profile: OGC only A11; org level T only U1, U2, B07; `FTA_ADMIN_STAFF` only A04, A44; range tech (without senior admin) only range types; RTEB no range or recreation types; FPB only E01-03, H01-03, F02-05. Everyone needs file-level authority | `Fta010AddNewTenureForm.java:67-252` |
| FTA100 Tenure | A status change the package flags, or changing award date, term, extension or expiry on an issued file, is refused without an elevated profile ("…without Forest Senior Admin Role"). Elevated users must give a District Override comment instead | `Fta100TenureForm.java:233-275` |
| FTA100 Tenure | File type, admin org (existing record), payment method: super user only. District: read-only for district users | `fta100TenureSub.jsp:80-200`, `fta100TenureSub2.jsp:320-345` |
| FTA100 Tenure | Change Mark Designate button: org level T or senior admin | `Fta100TenureForm.java:3194-3198` |
| FTA100 Tenure (PL/SQL) | Save needs file authority, and the admin org must be the user's org (A/P types, unless HQ), the user's org hierarchy (B/C types) or the district (S01/S02). Org level T saves only its own BCTS-funded files. Delete needs EE and the district-admin flag | `fta_100_tenure.pks:1849-2040` |
| FTA920 / FTA920R Associated Clients | Save refused without file- or CP-level authority for the file type; a district user can't add to a CP outside their district | `Fta920AssoClientsForm.java:135-172`, `FTA_920_ASSO_CLIENTS.PKS:1124-1128` |
| FTA930 / 940 / 980 (PL/SQL) | Save needs file authority and ownership (HQ always; BCTS its own files; others admin org = user org). FTA940 payment method: super user only | `FTA_930_AAC.PKS:518-553`, `fta940SaleInfo.jsp:161-178` |
| FTA950 Tenure Applications | Approve/Reject on Inbox rows: super user only. Regenerate and Upload Exhibit A: feature admin, BCTS or district-admin flag, and the clearance check | `fta950xTenApp.jsp:559-566`, `fta_950x_ten_app.pks:186-240` |
| FTA970 Notes | On a private mark, non-HQ users can't save | `Fta970ForestNotesAction.java:218-226` |
| FTA230 Timber Mark Transfer (PL/SQL) | Only **region** users ("Only regional staff may transfer marks"), within their region; BCTS only its own org | `FTA_230_MARKTRANFER.PKS:865-873` |

### 6.3 Cutting permits and cut blocks

| Screen | Rule | Where |
|---|---|---|
| FTA901 Cutting Permit List | Add New disabled for a senior admin outside the CP's org (unless OGC), and on A11 for non-OGC outside the org. Generate Road Mark / Save: own district, admin or senior admin | `Fta901CutPermLstForm.java:378-427` |
| FTA902 Cutting Permit Details | Terms (issue, expiry, extension) locked after issue (H*, not HN) unless senior admin, BCTS office, OGC or super user. Change to or from HP: senior admin, org level T or super user. Postponement fields: HP and (senior admin, or org level T with save enabled), or super user in any status. District: super user only | `Fta902CpDetailAction.java:153-158, 473-485`, `Fta902CpDetailForm.java:1356-1363, 1568-1574` |
| FTA902 (PL/SQL) | OGC can't save or delete here. The user's org must be the CP district, the BCTS org or the file's admin org. Delete: CP authority, EE, and senior admin or OGC | `FTA_902_CP_DETAIL.pks:439-554` |
| FTA903 Cut Block List | Row Delete: feature admin or super user. Add New: the user's org must be the mark's district | `Fta903CutblkLstForm.java:240-242`, `FTA903_ADD_NEW.fnc:46-47` |
| FTA904 Cut Block Detail | Re-label: feature admin. Edit Suspension: HS and senior admin or super user. District Override comment: senior admin or org level T. Status authority: senior admin or OGC | `Fta904CutblkdetailForm.java:236-238, 661-666, 751-758`, `fta_904_cutblkdetail.pks:1399-1401` |
| FTA908 Assign Marks to Blocks | New timber mark field: senior admin only | `fta908HaulingAuth.jsp:130-135` |
| FTA231 Cut Block Re-label (PL/SQL) | Only district (or BCTS) staff, in both the source and target district, with CP authority on the target file type | `FTA_231_CUTBLK_TRANS.PKS:207-226` |
| FTA912 / FTA914 Suspensions | No role code: links only (plus FTA904's Edit Suspension rule) | — |

### 6.4 Private marks

| Screen | Rule | Where |
|---|---|---|
| FTA500 List | District filter editable only for HQ. Print column only for non-HQ. District users see the district view; others the HQ view (PI only) | `fta500MarkList.jsp:30-110`, `FTA_500_MARK_LIST.PKS:98-201` |
| FTA510 Mark Application | Region users: view only (no save, no Add New). District users: region and district locked; status only HX → HI. HQ creates in PI, others in PA. Submit to HQ: non-HQ in PA. Save: HQ in HI/HX/PI/PA/HN, or own district in PA/HX. Only district users acknowledge/issue | `Fta510PrivateMarkForm.java:322-336, 853-863, 1021-1215`, `FTA_510_PRIVATE_MARK.PKS:682-974` |
| FTA511 Land Index | Buttons only for HQ | `FTA_511_MARK_LAND_INDEX.PKS:281-283` |
| FTA512 Amendment | Region can't save; district users only their own district | `FTA_512_MARK_AMEND.PKS:221-232` |
| FTA513 Clients | Region can't save; district only their own district, in PA; HQ in HI/PI/PA | `FTA_513_PM_CLIENT.PKS:1010-1033` |

### 6.5 Range

| Screen | Rule | Where |
|---|---|---|
| FTA100R Range Tenure | File type editable at P/PA for senior admin, range tech or FPB (super user always). Admin org and district: super user; district read-only for district users. Save (PL/SQL): HQ yes; org level T no; others need file authority and their own org | `Fta100RangeTenureForm.java:1340-1355`, `FTA_100RANGE_TENURE.pks:243-325` |
| FTA611/612/613/616 Rotations | Save only for the range file's admin district (never org level T) | `FTA_CHECK_AUTHORITY_FF_ID.prc:18-25` |
| FTA613R Range Usage | Save needs file authority and admin org = user org, so region and HQ users are view only | `FTA_613R_RANGE_USAGE.pks:628-635` |
| FTA630 Range Unit | District locked for district users; saves only within the user's org authority | `fta630MnRgUnPst.jsp:80-96`, `FTA_630_MN_RG_UN_PST.PKS:1025-1029` |
| FTA631R Manage Zone | District users see only their own districts; range officer list = range techs of that district | `Fta631RangeZoneForm.java:355-372` |
| FTA640 Archive | HQ picks region and district; region users only district; district users neither | `fta640Archiveten.jsp:20-92` |
| FTA670 / 675 / 680 / 685 / 686 / 690 | District users have their org or district locked and defaulted; FTA670 rollup hidden for them | `fta670Rentfee.jsp:23-57`, `Fta675AuditReportForm.java:249-270`, `Fta690TenureApprovalForm.java:182-189` |

### 6.6 Recreation, oil and gas, inbox

| Screen | Rule | Where |
|---|---|---|
| FTA701–708 Recreation | Rec HQ: any project. Rec staff: own district (D) or region (R). Only HI files with a spatial project. Project Established date and Establishment Order: rec HQ only | `FTA_RECREATION_SECURITY.prc:44-126`, `Fta701MaintainProjectAction.java:294-298` |
| FTA909 O&G CP Detail | Save/Update: OGC, or admin/senior admin in the file's org. Delete: same, in EE. Retire, Risk: admin. Status list: not `FTA_ADMIN_STAFF` | `OilGasAuthorityControlManager.java:49-216` |
| FTA945 O&G Invoice | Senior admin and in the file's org | `Fta945OGInvoiceForm.java:238-250` |
| FTA977 O&G Comments | Admin, senior admin or OGC | `Fta977OilGasCommentAction.java:112-122` |
| FTA300N Inbox (retired) | View-only for VIEW, ADM, DFT, FPB, RECHQ unless they also hold an approving profile. Map tech can't approve; MSRM can't approve or reject | `Fta300nInboxAction.java:311-382` |
| FTA306/307 Exhibit A | Regenerate/upload refused unless `FTA_GET_CLEAR_UNCLEAR_ALLOWED` says yes (or BCTS office) | `ExAClearanceAllowedValidator.java:52-80` |

## 7. Findings

- **Links are wider than what users could actually do.** Section 3 shows what
  the links allowed; section 6 narrows it. For example, `FTA_VIEW_ONLY` is
  linked to FTA902 **Delete**, but the PL/SQL allows a delete only for senior
  admin or OGC.
- **Some "change" links aren't data changes.** FTA675 Audit Report **Submit**
  runs a report, and SIL99 **Save** saves your own default org. They count as
  change actions in sections 3–4 because the matrix reads button names.
- **`FTA_VIEW_ONLY` has 11 change links:**
  - FTA100 Replace Tenure
  - FTA500 Delete
  - FTA510 Assign Mark
  - FTA616 Save
  - FTA675 Submit
  - FTA902 Delete
  - FTA905 Amend Details and Assign Mark
  - Tenure index Add New
  - SIL99 Save

  Most are blocked in code or lead only to another screen.
- **`FTA_SUPER_USER` is not a superset:** 153 actions are missing, including
  FTA231 Re-label, FTA690 Tenure Approval, FTA699 Rates and Fees, FTA953
  Application Hold, FTA008 Metrics Export and batch processing.
- **Unreachable links.** Some linked screens have no Struts mapping in the
  last release, so the links do nothing: FTA131, 132, 133, 313, 316, 319, 906,
  907 and the SIL001–003 searches. They are marked "(unmapped)".
- **Recreation and oil and gas** (sections 3.7, 3.8) have no equivalent in the
  new application. Inbox and Exhibit A (3.9) were retired with the SNC
  approvals.
- **Not in the export:** `FTA_SCREEN_FILE_SECURITY` (which screens check file
  types) and `FTA_FILE_LEVEL_AUTHORITY` (which org level may edit which file
  type). Both shaped who could save; the matrix needs a database export of
  them to be complete.

---

*Compiled 2026-12-08. Sections 3–5 are generated from the production
`FTA_ACTION_LNK` export; section 6 is from the `fta-archive` source.*
