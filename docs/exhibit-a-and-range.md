# Exhibit A and range tenure applications

How Exhibit A maps work for tenure applications in legacy FTA and in nr-fta, how range
applications fit in, and what is still outstanding. State as of 2026-12-17 (branch
`feature/exibit`).

## 1. What an Exhibit A is

An **Exhibit A** is the map that goes with a tenure application: a one-page PDF (ANSI A–E,
landscape or portrait) with a header (forest region and district, TSA, management unit,
submission id, BCGS mapsheet, scale, area, UTM zone, drawn by and date), the map, a legend and
the table of coordinates. A second page lists adjudication comments, when there are any. Each
**map feature** (cut block, range polygon, road section and so on) also gets its own one-page
**feature image**.

Both are stored in the database: on `TENURE_APPLICATION` (`IMAGE_CREATED_IND`, the image BLOB and
its MIME type) and on `TEN_MAP_FEATURE` for feature images.

## 2. Range and Exhibit A

Range tenure applications reach FTA the same way harvest applications do: as an electronic
submission (`RangeTenureApplication` in the `fta` v9/v10 schema). Nobody keys them in through the
UI. Legacy's submission service (FTASVC) generated the Exhibit A header and rendered the map
automatically for every submission.

From there, range and harvest applications are handled on the **same screen**:

| | Legacy | nr-fta |
|---|---|---|
| Harvest tenure | FTA950 on the tenure's application tab | **Tenure application** tab of the tenure detail page |
| Range tenure | The same FTA950 list under the range tabs | **Tenure Appl.** tab of the range tenure page: the same panel (`TenureApplicationPanel`), with **Issue permit** and **Professional declaration** hidden |

So everything below applies to range applications too. Range differs only in who may do what
(see [section 6](#6-roles)).

## 3. Legacy flow

```mermaid
flowchart LR
    subgraph Licensee
        XML[Submission XML<br/>fta v9/v10 + GML]
    end
    subgraph ESF[ESF + FTASVC]
        V[Validate + insert<br/>FTA_SUBMISSION / FTA_XML_*]
        H[Exhibit A header]
        RA[Render agent<br/>JMS queue]
        SNCA[SNC agent<br/>clearance request]
    end
    subgraph Maps[maps.gov.bc.ca ArcGIS]
        BM[fta/&#123;scale&#125;/MapServer<br/>base maps]
        PR[PrintingTools<br/>Export Web Map Task]
    end
    subgraph FTA[Legacy FTA web]
        F950[FTA950 application list<br/>timber + range tabs]
        F304[FTA304 View Exhibit A]
        F305[FTA305 Feature image]
        F306[FTA306 Regenerate]
        F307[FTA307 Upload]
        MV[MapView link]
    end
    DB[(THE schema<br/>TENURE_APPLICATION<br/>TEN_MAP_FEATURE)]
    DMS[(NRS DMS<br/>permits, adjudication reports)]
    SNC[SNC]

    XML --> V --> DB
    V --> H --> RA
    V --> SNCA --> SNC
    RA -- web map JSON --> PR
    PR -. uses .-> BM
    PR -- JPG --> RA
    RA -- PDF via FOP --> DB
    RA -- UPDATE_DRAFT LOB→INB --> DB
    RA -- done --> SNC
    F950 --> F304 & F305 & F306 & F307 & MV
    F304 & F305 --> DB
    F307 --> DB
    F306 --> RA
    F950 -- final permit --> DMS
    SNC -- adjudication report --> DMS
```

Key points:

- **Rendering:** the render agent posted a web map (the FTA base map for the scale plus an
  "acetate" layer of feature polygons, lines, PofC/PofT arrows and labels) to the public ArcGIS
  print service. It took the JPG back and built the PDF with Apache FOP (`fop-exhibita.xsl`).
  Both ArcGIS services are **still live and public**.
- **Regenerate (FTA306):** queued the same render for an existing application. It set
  `SET_IMAGE_REGEN_IN_PROGRESS`, which disabled Upload and Regenerate until it finished.
- **Upload (FTA307):** replaced the Exhibit A with a user's PDF or image.
- **Final permit / adjudication report:** stored in the NRS Document Management System (DMS) by
  legacy and SNC respectively, not in FTA's database.
- **Clearance, conflicts, Map Feature List, Inbox (FTA302/313/315/316):** moved to SNC.

## 4. nr-fta flow

```mermaid
flowchart LR
    subgraph UI[Tenure application tab · timber and range]
        M[Row overflow menu]
        DM[Details/Metrics modal]
        AM[CP/CB amendments tab<br/>Feature Image · View]
    end
    subgraph API[Backend /api/fta/tenures/&#123;id&#125;/...]
        DOC[TenureAppDocumentsController<br/>exhibit-a · final-permit ·<br/>adjudication-report]
        REG[TenureAppExhibitARegenController<br/>exhibit-a/regenerate]
        MET[TenureAppMetricsController<br/>metrics · holds · export]
        MFI[MapFeatureImageController<br/>map-features/&#123;id&#125;/exhibit-a]
    end
    subgraph Render[exhibita package · 2-thread pool]
        L[ExhibitALoader<br/>+ ExhibitAComposer]
        R[ExhibitARenderer<br/>WebMapJson → map client]
        P[ExhibitAPdf · OpenPDF]
    end
    Maps[maps.gov.bc.ca<br/>ArcGIS print + base maps]
    MV[Legacy MapView<br/>arcmaps.gov.bc.ca · IDIR]
    DB[(THE schema)]
    S3[(S3<br/>permits issued in nr-fta)]
    DMS[(NRS DMS)]

    M -- View / Upload --> DOC
    M -- Regenerate --> REG
    M -- Details/Metrics --> DM --> MET
    DM -- feature View --> MFI
    AM --> MFI
    M -- Map view --> MV
    DM -- Map view --> MV
    DOC & MFI & MET --> DB
    REG --> L --> R --> Maps
    R --> P --> DB
    DOC -- final permit --> S3
    DOC -. legacy/SNC docs: 409 .-> DMS
```

### Row menu on the Tenure application tab

| Item | Legacy | What it does |
|---|---|---|
| **Details/Metrics** | FTA952 / FTA953 | Application metrics (editable), holds (place, edit, end, delete), map features with **View** (feature image) and **Map view**, export. Disabled for C01 files. |
| **View Exhibit A** | FTA304 | PDF downloads; a JPG opens in a dialog with the header details. |
| **Upload Exhibit A** | FTA307 | Replaces the Exhibit A. Sets `IMAGE_CREATED_IND='Y'`, which legacy did not (fixes client item 29). |
| **Regenerate Exhibit A** | FTA306 + render agent | Asks for scale, page size and orientation, sets the in-progress flag and renders in the background. |
| **Download final permit** | FTA950 link → DMS | From S3 for permits issued in nr-fta; a 409 with a message for documents held in DMS. |
| **Adjudication report** | FTA950 link → DMS | Message pointing users to SNC. |
| **Map view** | MapView link | Opens `VITE_MAPVIEW_URL` with `&extent=minx,miny,maxx,maxy` in a new tab. |
| Issue permit, Professional declaration | — | Timber page only (`hideActions` on range). |

### Regenerate sequence

```mermaid
sequenceDiagram
    actor U as User
    participant FE as ExhibitARegenDialog
    participant API as RegenController / Service
    participant DB as THE schema
    participant W as Background worker
    participant AG as ArcGIS print service

    U->>FE: Regenerate Exhibit A
    FE->>API: GET exhibit-a/regenerate (scale/page options)
    U->>FE: choose scale, ANSI size, orientation
    FE->>API: POST exhibit-a/regenerate
    API->>DB: state, clearance and conflict checks, geometry present
    API->>DB: SET_IMAGE_REGEN_IN_PROGRESS
    API-->>FE: "will be regenerated. This may take several minutes."
    API->>W: queue (2 threads, queue of 50)
    W->>DB: load application, features, header info, geometry
    loop Exhibit A, then each feature
        W->>AG: Export Web Map (Web_Map_as_JSON, jpg)
        AG-->>W: image URL → image
        W->>W: build PDF page (OpenPDF)
    end
    W->>DB: one transaction: image BLOBs, IMAGE_CREATED_IND, UPDATE_DRAFT, GENERATION_COMPLETE
    Note over W,DB: On failure: flag cleared and the error logged (legacy left it set)
```

### Code map

| Area | Backend (`backend/src/main/java/ca/bc/gov/nrs/fta/`) | Frontend (`frontend/src/`) |
|---|---|---|
| View / upload / permit / report | `tenure/tab/tenureapp/TenureAppDocuments{Controller,Service,Dao}`, `TenureAppDocumentDtos`; `integration/S3DocumentStore` | `pages/tenure/TenureDetail/ExhibitADialog.tsx`, `ExhibitAUploadDialog.tsx`, `services/tenure_tenureapp.ts` |
| Regenerate | `tenure/tab/tenureapp/TenureAppExhibitARegen{Controller,Service,Dtos}`, `exhibita/*` | `pages/tenure/TenureDetail/ExhibitARegenDialog.tsx` |
| Details/Metrics, holds | `tenure/tab/tenureapp/TenureAppMetrics{Controller,Service,Package,Rules,Dtos}` (`FTA_952X_TAMF_DET`, `FTA_953_APPLICATION_HOLD`) | `pages/tenure/TenureAppMetrics/*`, `services/tenure_tenureapp_metrics.ts` |
| Feature image | `tenure/tab/tenureapp/MapFeatureImageController` (`FTA_305_FEATUREMAP`) | `pages/tenure/TenureDetail/useFeatureImage.tsx`, `CpCbAmendmentsPanel.tsx` |
| Map view | — | `lib/externalUrls.ts` (`mapViewUrl`, `openMapView`) |
| Rules and messages | `TenureAppRules`, `TenureAppLegacyMessages` | — |
| Access | `security/ApiAuthorizationCustomizer` | `TenureApplicationPanel.tsx` (menu) |

## 5. Configuration

All are GitHub **repository** variables (the same value in dev, test and prod), passed through
`.github/workflows/reusable-deploy.yml` and the OpenShift templates. None has a default in code
or yml.

| Variable | Used by | Value |
|---|---|---|
| `FTA_EXHIBIT_A_MAP_SERVICE_URL` | Backend, Regenerate | `https://maps.gov.bc.ca/arcgis/rest/services/Utilities/PrintingTools/GPServer/Export%20Web%20Map%20Task/execute` |
| `FTA_EXHIBIT_A_ARCGIS_SERVERS` | Backend, Regenerate (`{scale}` = 5000…100000) | `https://maps.gov.bc.ca/arcgis/rest/services/fta/{scale}/MapServer` |
| `VITE_MAPVIEW_URL` | Frontend, Map view | `https://arcmaps.gov.bc.ca/ess/hm/mapview/?runWorkflow=Startup&Theme=TEN` |

If either backend variable is blank, Regenerate is refused with a message naming the missing
variables. If `VITE_MAPVIEW_URL` is blank, **Map view** is disabled.

Also needed:

- **Egress** from the backend pods to `maps.gov.bc.ca` (Regenerate). Map view runs in the
  user's browser and needs none.
- MapView sits behind IDIR SiteMinder sign-in, as it did in legacy. Legacy pointed TEST at
  `test.arcmaps.gov.bc.ca`; to do the same, override `VITE_MAPVIEW_URL` for the test environment.

## 6. Roles

| Action | Admin | HA Senior | HA District | Range District | Range HQ | Viewer, Timber Mark roles |
|---|---|---|---|---|---|---|
| View Exhibit A / feature image | ✅ | ✅ | ✅ | ✅ | ❌ (legacy's FPB profile had no FTA304 link) | ✅ |
| Upload / Regenerate Exhibit A | ✅ | ✅ | ❌ | ❌ | ❌ | ❌ |
| Details/Metrics: read | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ |
| Details/Metrics: save, holds | ✅ | ✅ | ✅ | ❌ | ❌ | ❌ |

Upload and Regenerate are also blocked for a rejected application (`REJ`) and while a
regeneration is in progress, as legacy's `disable_regen_upload_ind` did. Range District sees
feature images only through Details/Metrics, because range roles don't open the CP/CB amendments
tab.

## 7. Parity with legacy

| Legacy | nr-fta | Status |
|---|---|---|
| Exhibit A Y/N column | Same | ✅ |
| View Exhibit A (FTA304) | Built | ✅ |
| Upload Exhibit A (FTA307) | Built; also sets the Y flag (item 29) | ✅ Better than legacy |
| Regenerate (FTA306 + render agent) | Built and configured | 🟡 Needs egress to maps.gov.bc.ca; not yet tested against the DB |
| Feature image (FTA305) | Details/Metrics and CP/CB amendments | ✅ Road amendments has no screen in nr-fta |
| Map view | Built and configured | ✅ IDIR sign-in, as legacy |
| Details/Metrics, holds (FTA952/953) | Built | ✅ |
| Clearance, conflicts, Map Feature List, Inbox (FTA302/313/315/316) | In SNC | ⚪ Dropped by design |
| SNC told when a regeneration finishes | — | ❌ No SNC client |
| Final permit download | S3 for permits issued in nr-fta | 🟡 Legacy and SNC permits need a DMS read client |
| Adjudication report | Message pointing to SNC | 🟡 Needs a DMS read client |
| Exhibit A created on submission | Rendering ready to reuse | ❌ Waits on the submission upload (section 9) |

### Deliberate differences

- **Scale:** maps print at true scale, and a scale bar has been added.
- **Range base-map layer:** legacy hid base-map layer 10, which is now *Range*, so nr-fta doesn't
  hide it.
- **Print resolution:** 144 dpi instead of 72, so the map is sharp at the printed size.
- **Fonts:** the PDF is built with OpenPDF, not FOP; the layout and font use follow legacy.
- **Failed regeneration:** the in-progress flag is cleared (legacy left it set, which locked the
  application).
- **TSA label:** the header's TSA shows the pulpwood agreement, as legacy printed it. This is a
  legacy bug, kept on purpose.
- **Map view:** opens a new tab each time; legacy reused one window.

## 8. Documents: S3 and the NRS DMS

- **nr-fta** stores the permits it issues in S3 (`S3DocumentStore`), and downloads them by their
  stored link.
- **Legacy and SNC** stored permits and adjudication reports in the **NRS Document Management
  System** (REST `https://api.nrs.gov.bc.ca/dms-api/v1`, WebADE OAuth). nr-fta has no DMS client,
  so for those links it answers 409 with a message.
- **To close the gap:** an NRS API client with FTA's document read permission (from the NRS API
  team), plus a DMS implementation of `DocumentStore.download`.

## 9. Outstanding: Exhibit A on submission

Automatic Exhibit A is phase 4 of the submission upload port (legacy ESF + FTASVC, without ESF).

```mermaid
flowchart TB
    P1A[1A · Read and check file<br/>✅ on main: Tenures › Upload Submission]
    P1B[1B · Codes, save application + features,<br/>legacy DB checks; Check = rollback, Submit = commit<br/>❌ not started]
    P2[2 · Licensees via business BCeID<br/>❌]
    P3[3 · SNC clearance request<br/>❌]
    P4[4 · Exhibit A on submit<br/>❌ ~1 day: create header, trigger render, UPDATE_DRAFT]
    P1A --> P1B --> P4
    P1B --> P2
    P1B --> P3

    D1[[DB scripts: FTA_SUBMISSION_UPLOAD table + sequence<br/>to rewrite, then deploy to TEST]] -.-> P1B
    D2[[Egress to openmaps.gov.bc.ca<br/>DataBC WFS: cascade, BCGS 20k, prov forest,<br/>ALR, TSA, districts]] -.-> P1B
    D4[[PROD max SUBMISSION_ID < 10,000,000]] -.-> P1B
    D5[[CSS BCeID IdP, submitter role,<br/>BCeID → client mapping]] -.-> P2
    D6[[SNCSC workflow URL + OAuth client]] -.-> P3
    D7[[Egress to maps.gov.bc.ca<br/>same as Regenerate]] -.-> P4
```

Notes:

- The DB scripts drafted on 2026-11-27 were never committed and are no longer on disk. They need
  rewriting.
- Decision 2026-12-17: the uploaded file and its issues are stored in the database (the upload
  table), not S3, so the submission upload needs no S3 settings.
- The land district is government-only data (TANTALIS). It stays blank on generated Exhibit As,
  as it does on Regenerate, unless a source is found.
- Estimate: 3–5 days once dependencies D1, D2 and D4 are in place.

## 10. Testing status

- Backend unit and authorization tests and frontend typecheck, lint and Prettier all pass.
- **Rendering:** a live render against maps.gov.bc.ca worked, and the sample PDF matches a
  legacy Exhibit A.
- **Not yet done:** an end-to-end run against the database (VPN unavailable during the build).
  First check in dev: regenerate one range and one forestry application, then view, upload and
  open feature images.
- **Grants:** checked against the nr-mof-db scripts only; none appeared to be missing.

## Related

- `docs/future-fta-list-status.md`: item 29
- `docs/new-app-role-matrix.md`
- `docs/manual/harvest-authorities-*.md`: feature image **View** on CP/CB amendments
