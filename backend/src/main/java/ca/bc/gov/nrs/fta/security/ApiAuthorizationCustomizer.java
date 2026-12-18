package ca.bc.gov.nrs.fta.security;

import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AuthorizeHttpRequestsConfigurer;
import org.springframework.stereotype.Component;

/**
 * URL-level authorization rules — the single source of truth for all backend access control.
 *
 * <h3>Rule ordering (Spring Security evaluates top-to-bottom, first match wins)</h3>
 * <ol>
 *   <li>Specific API rules are declared first so they are never shadowed by broader
 *       {@code permitAll()} patterns below.</li>
 *   <li>Static-asset and infrastructure {@code permitAll()} rules are last so they
 *       cannot accidentally expose an API path.</li>
 * </ol>
 *
 * <h3>Role matrix</h3>
 * <ul>
 *   <li><strong>FTA_ADMIN</strong> — full CRUD on every {@code /api/**} endpoint</li>
 *   <li><strong>FTA_VIEWER</strong> — {@code GET /api/**} except apportionment
 *       ({@code /api/fta/apt/**}) + {@code POST /api/reports/**} (report generation) +
 *       {@code POST /api/fta/users/resolve} (display names, a read); all other write methods are
 *       rejected with 403</li>
 *   <li><strong>FTA_TIMBER_MARK_HEADQUARTERS_ADMIN</strong> and
 *       <strong>FTA_TIMBER_MARK_DISTRICT_ADMIN</strong> (identical here; they differ only in
 *       what printing a certificate does) — an allow-list: {@code GET} on the endpoints behind
 *       Tenure Search, Timber Mark Search, the tenure / cutting-permit / private-mark details
 *       and the code lists those screens read, plus creating a mark application
 *       ({@code POST /api/fta/marks}), a note on a mark ({@code POST /api/fta/marks/{id}/notes})
 *       or on a tenure ({@code POST /api/fta/tenures/{id}/notes}),
 *       printing its certificate ({@code POST /api/fta/marks/{id}/print}), adding a land
 *       index ({@code POST /api/fta/marks/{id}/land-index}), a client
 *       ({@code POST /api/fta/marks/{id}/clients}) or an amendment
 *       ({@code POST /api/fta/marks/{id}/amendments}), submitting it to Headquarters
 *       ({@code POST /api/fta/marks/{id}/submit}), saving it
 *       ({@code PUT /api/fta/marks/{id}}) or one of its land indexes or clients
 *       ({@code PUT /api/fta/marks/{id}/land-index/{skey}},
 *       {@code PUT /api/fta/marks/{id}/clients/{skey}}), deleting a previous licensee or a
 *       land index ({@code DELETE /api/fta/marks/{id}/clients/{skey}},
 *       {@code DELETE /api/fta/marks/{id}/land-index/{skey}}), and resolving display names
 *       ({@code POST /api/fta/users/resolve}). Every other endpoint is 403. Mirrors the page
 *       allow-list in the frontend's {@code routes/access.ts}.</li>
 *   <li><strong>FTA_HARVEST_AUTH_DISTRICT_ADMIN</strong> — what FTA_VIEWER reads (so not
 *       apportionment), plus adding and
 *       editing cutting permits and cut blocks, assigning marks, retiring a permit, and a tenure
 *       application's metrics and holds (FTA952/953), in any district</li>
 *   <li><strong>FTA_HARVEST_AUTH_SENIOR_ADMIN</strong> — all of that, plus suspensions, permit
 *       conditions, postponements, relabelling a block, deleting a permit or block, and
 *       uploading a tenure application's Exhibit A (FTA307)</li>
 *   <li><strong>FTA_RANGE_DISTRICT_ADMIN</strong> — an allow-list of reads: range tenure and range
 *       unit search and detail, the range tenure page's shared tabs (910 associated files, 920
 *       associated clients, 950x tenure application, 970 notes), a map feature's image (FTA305),
 *       code lists, the default org unit,
 *       the client type-ahead and locations, and display names. Which range files it may edit
 *       (its districts) is {@link LoggedUserHelper#mayEditRangeDistrict}</li>
 *   <li><strong>FTA_RANGE_HEADQUARTERS_ADMIN</strong> — the same reads (but not a tenure
 *       application's Exhibit A or a map feature's image, as legacy's FPB profile), plus the range admin and billing
 *       screens under {@code /api/fta/admin/**}: range zones (631), archive tenures (640), billing
 *       (680/685/686/690/695) and rates (699), in every district</li>
 *   <li><strong>FTA_APT_ADMIN</strong> — apportionment only: every read and write under
 *       {@code /api/fta/apt/**}, for any org unit, plus resolving display names. Nothing else
 *       (legacy APT2's APT_EDITOR, an application of its own)</li>
 *   <li><strong>FTA_APT_VIEWER</strong> — apportionment only: every {@code GET} under
 *       {@code /api/fta/apt/**} (reports included), plus resolving display names (legacy
 *       APT2's APT_VIEWER)</li>
 *   <li><strong>No recognized role</strong> — rejected (403) for any {@code /api/**} endpoint</li>
 * </ul>
 *
 * <p>Admin endpoints ({@code /api/fta/admin/**}) require {@code FTA_ADMIN} for
 * <em>all</em> HTTP methods, including {@code GET} — except the range admin and billing
 * endpoints, which {@code FTA_RANGE_HEADQUARTERS_ADMIN} reaches too.
 *
 * <p>A role granted with a FAM scope counts as the role itself here: a token carrying
 * {@code FTA_ADMIN_DISTRICT-DCC} holds the {@code FTA_ADMIN} authority, derived by
 * {@link TokenRoles#authoritiesFrom}. These rules decide <em>whether</em> a user may call an
 * endpoint; which districts they may act on is a question for the endpoint, via
 * {@link LoggedUserHelper#administersDistrict}.
 */
@Component
public class ApiAuthorizationCustomizer implements
    Customizer<
        AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry
        > {

  @Override
  public void customize(
      AuthorizeHttpRequestsConfigurer<HttpSecurity>
          .AuthorizationManagerRequestMatcherRegistry authorize
  ) {

    // ── API rules (must come first — never shadowed by permitAll below) ─

    // Range admin and billing — FTA_ADMIN or FTA_RANGE_HEADQUARTERS_ADMIN, every method: 631 Manage
    // Zone, 640 Archive Tenures, 680/685/686/690/695 billing and 699 Rates. Which districts each
    // may act on is the endpoint's (LoggedUserHelper.administersRangeDistrict); saving rates is
    // further limited to an unscoped holder (mayEditRangeRates). Must appear BEFORE the generic
    // /api/fta/admin/** FTA_ADMIN rule.
    authorize
        .requestMatchers(
            "/api/fta/admin/range-zones/**",
            "/api/fta/admin/archive-tenures/**",
            "/api/fta/admin/billing/**",
            "/api/fta/admin/rates/**")
        .hasAnyAuthority(RoleConstants.ADMIN_AUTHORITY, RoleConstants.RANGE_HEADQUARTERS_AUTHORITY);

    // Admin endpoints — FTA_ADMIN only for ALL HTTP methods (including GET)
    authorize
        .requestMatchers("/api/fta/admin/**")
        .hasAuthority(RoleConstants.ADMIN_AUTHORITY);

    // FTA101 Change Mark Designate, its lookup included — FTA_ADMIN only (legacy enabled it for
    // Senior Admin, and granted FTA_101_CHANGE_MARK_DESIG to Senior Admin, Feature Admin and
    // Super User). Must appear BEFORE the tenure-detail read rule, which opens
    // /api/fta/tenures/*/** to the timber mark roles.
    authorize
        .requestMatchers(
            "/api/fta/tenures/*/details/mark-designate",
            "/api/fta/tenures/*/details/change-mark-designate")
        .hasAuthority(RoleConstants.ADMIN_AUTHORITY);

    // Report generation — both roles can trigger a POST report
    // Must appear BEFORE the generic POST /api/** admin-only rule
    authorize
        .requestMatchers(HttpMethod.POST, "/api/reports/**")
        .hasAnyAuthority(
            RoleConstants.ADMIN_AUTHORITY, RoleConstants.VIEWER_AUTHORITY,
            RoleConstants.HARVEST_AUTH_SENIOR_AUTHORITY,
            RoleConstants.HARVEST_AUTH_DISTRICT_AUTHORITY);

    // Mark application — FTA_ADMIN or FTA_TIMBER_MARK_HEADQUARTERS_ADMIN. Exact path, so the mark
    // transfer (/api/fta/marks/transfer, an admin screen) stays FTA_ADMIN only.
    // Must appear BEFORE the generic POST /api/** admin-only rule.
    authorize
        .requestMatchers(HttpMethod.POST, "/api/fta/marks")
        .hasAnyAuthority(
            RoleConstants.ADMIN_AUTHORITY, RoleConstants.TIMBER_MARK_HEADQUARTERS_AUTHORITY,
            RoleConstants.TIMBER_MARK_DISTRICT_AUTHORITY);

    // Display names for the user ids on screen (nr-user-lookup-api). A read sent as a POST so a
    // table's worth of ids fits in the body — open to every role that reads FTA. Must appear
    // BEFORE the generic POST /api/** admin-only rule.
    authorize
        .requestMatchers(HttpMethod.POST, "/api/fta/users/resolve")
        .hasAnyAuthority(
            RoleConstants.ADMIN_AUTHORITY, RoleConstants.VIEWER_AUTHORITY,
            RoleConstants.TIMBER_MARK_HEADQUARTERS_AUTHORITY,
            RoleConstants.TIMBER_MARK_DISTRICT_AUTHORITY,
            RoleConstants.HARVEST_AUTH_SENIOR_AUTHORITY,
            RoleConstants.HARVEST_AUTH_DISTRICT_AUTHORITY,
            RoleConstants.RANGE_HEADQUARTERS_AUTHORITY, RoleConstants.RANGE_DISTRICT_AUTHORITY,
            RoleConstants.APT_AUTHORITY, RoleConstants.APT_VIEWER_AUTHORITY);

    // A note on a tenure — FTA_ADMIN, either timber mark role or either harvest role (legacy
    // FTA970 let anyone who could open the file add a note). Must appear BEFORE the generic
    // POST /api/** admin-only rule.
    authorize
        .requestMatchers(HttpMethod.POST, "/api/fta/tenures/*/notes")
        .hasAnyAuthority(
            RoleConstants.ADMIN_AUTHORITY, RoleConstants.TIMBER_MARK_HEADQUARTERS_AUTHORITY,
            RoleConstants.TIMBER_MARK_DISTRICT_AUTHORITY,
            RoleConstants.HARVEST_AUTH_SENIOR_AUTHORITY,
            RoleConstants.HARVEST_AUTH_DISTRICT_AUTHORITY,
            RoleConstants.RANGE_HEADQUARTERS_AUTHORITY, RoleConstants.RANGE_DISTRICT_AUTHORITY);
    // Changing a tenure note — the same roles; NotesService further limits it to the note's
    // author or an Administrator. Must appear BEFORE the generic PUT /api/** admin-only rule.
    authorize
        .requestMatchers(HttpMethod.PUT, "/api/fta/tenures/*/notes/*")
        .hasAnyAuthority(
            RoleConstants.ADMIN_AUTHORITY, RoleConstants.TIMBER_MARK_HEADQUARTERS_AUTHORITY,
            RoleConstants.TIMBER_MARK_DISTRICT_AUTHORITY,
            RoleConstants.HARVEST_AUTH_SENIOR_AUTHORITY,
            RoleConstants.HARVEST_AUTH_DISTRICT_AUTHORITY,
            RoleConstants.RANGE_HEADQUARTERS_AUTHORITY, RoleConstants.RANGE_DISTRICT_AUTHORITY);

    // Notes on a private mark, and the mark actions — FTA_ADMIN or either timber mark role, like
    // the mark application. Must appear BEFORE the generic POST /api/** admin-only rule.
    authorize
        .requestMatchers(
            HttpMethod.POST,
            "/api/fta/marks/*/notes",
            "/api/fta/marks/*/print",
            "/api/fta/marks/*/land-index",
            "/api/fta/marks/*/clients",
            "/api/fta/marks/*/amendments",
            "/api/fta/marks/*/submit",
            "/api/fta/marks/*/skip-timber-mark")
        .hasAnyAuthority(
            RoleConstants.ADMIN_AUTHORITY, RoleConstants.TIMBER_MARK_HEADQUARTERS_AUTHORITY,
            RoleConstants.TIMBER_MARK_DISTRICT_AUTHORITY);

    // Saving a private mark (FTA510), or changing one of its notes — FTA_ADMIN or either timber
    // mark role; which fields the save accepts is MarkEditRules, and a note only its author. Must appear BEFORE the generic PUT /api/** rule.
    authorize
        .requestMatchers(HttpMethod.PUT,
            "/api/fta/marks/*",
            "/api/fta/marks/*/land-index/*",
            "/api/fta/marks/*/clients/*",
            "/api/fta/marks/*/notes/*")
        .hasAnyAuthority(
            RoleConstants.ADMIN_AUTHORITY, RoleConstants.TIMBER_MARK_HEADQUARTERS_AUTHORITY,
            RoleConstants.TIMBER_MARK_DISTRICT_AUTHORITY);

    // Deleting a previous licensee (FTA513's Delete) or a land index (FTA511's Delete) off a
    // private mark — as their saves; when it is allowed is MarkEditRules. Must appear BEFORE the
    // generic DELETE /api/** rule.
    authorize
        .requestMatchers(HttpMethod.DELETE,
            "/api/fta/marks/*/clients/*",
            "/api/fta/marks/*/land-index/*")
        .hasAnyAuthority(
            RoleConstants.ADMIN_AUTHORITY, RoleConstants.TIMBER_MARK_HEADQUARTERS_AUTHORITY,
            RoleConstants.TIMBER_MARK_DISTRICT_AUTHORITY);

    // Harvest authorization, senior-only writes: legacy granted these to Senior Admin, Feature
    // Admin and Super User, not to district staff. Must appear BEFORE the generic write rules.
    authorize
        .requestMatchers(
            HttpMethod.POST,
            "/api/fta/cutting-permits/*/suspend-blocks",
            "/api/fta/cutting-permits/*/conditions",
            "/api/fta/cutting-permits/*/postponements",
            "/api/fta/cut-blocks/*/suspensions",
            "/api/fta/cut-blocks/*/relabel")
        .hasAnyAuthority(
            RoleConstants.ADMIN_AUTHORITY, RoleConstants.HARVEST_AUTH_SENIOR_AUTHORITY);
    authorize
        .requestMatchers(
            HttpMethod.PUT,
            "/api/fta/cutting-permits/*/postponements/*",
            "/api/fta/cut-blocks/*/suspensions/*")
        .hasAnyAuthority(
            RoleConstants.ADMIN_AUTHORITY, RoleConstants.HARVEST_AUTH_SENIOR_AUTHORITY);
    authorize
        .requestMatchers(
            HttpMethod.DELETE,
            "/api/fta/cutting-permits/*",
            "/api/fta/cutting-permits/*/conditions/*",
            "/api/fta/cutting-permits/*/postponements/*",
            "/api/fta/cut-blocks/*/suspensions/*",
            "/api/fta/tenures/*/cut-blocks/*")
        .hasAnyAuthority(
            RoleConstants.ADMIN_AUTHORITY, RoleConstants.HARVEST_AUTH_SENIOR_AUTHORITY);

    // Harvest authorization, adding and editing — FTA_ADMIN or either harvest role. What a save
    // accepts from each role is HarvestAccess.
    authorize
        .requestMatchers(
            HttpMethod.POST,
            "/api/fta/tenures/*/cutting-permits",
            "/api/fta/tenures/*/cut-blocks",
            "/api/fta/cutting-permits/*/assign-marks",
            "/api/fta/cutting-permits/*/retire")
        .hasAnyAuthority(
            RoleConstants.ADMIN_AUTHORITY, RoleConstants.HARVEST_AUTH_SENIOR_AUTHORITY,
            RoleConstants.HARVEST_AUTH_DISTRICT_AUTHORITY);
    authorize
        .requestMatchers(
            HttpMethod.PUT,
            "/api/fta/cutting-permits/*",
            "/api/fta/cut-blocks/*")
        .hasAnyAuthority(
            RoleConstants.ADMIN_AUTHORITY, RoleConstants.HARVEST_AUTH_SENIOR_AUTHORITY,
            RoleConstants.HARVEST_AUTH_DISTRICT_AUTHORITY);

    // A tenure application's metrics and holds (FTA952 Save, FTA953 Place on Hold, Save, End
    // Hold, Delete Hold) — FTA_ADMIN or either harvest role: legacy linked them to Feature Admin,
    // Senior Admin and Admin Staff (and BCTS, oil and gas, recreation). Reads, Export included,
    // follow the tenure application tab's. Must appear BEFORE the generic write rules.
    authorize
        .requestMatchers(HttpMethod.PUT, "/api/fta/tenures/*/tenure-applications/*/metrics")
        .hasAnyAuthority(
            RoleConstants.ADMIN_AUTHORITY, RoleConstants.HARVEST_AUTH_SENIOR_AUTHORITY,
            RoleConstants.HARVEST_AUTH_DISTRICT_AUTHORITY);
    for (HttpMethod method : new HttpMethod[] {HttpMethod.POST, HttpMethod.PUT, HttpMethod.DELETE}) {
      authorize
          .requestMatchers(
              method,
              "/api/fta/tenures/*/tenure-applications/*/metrics/holds",
              "/api/fta/tenures/*/tenure-applications/*/metrics/holds/**")
          .hasAnyAuthority(
              RoleConstants.ADMIN_AUTHORITY, RoleConstants.HARVEST_AUTH_SENIOR_AUTHORITY,
              RoleConstants.HARVEST_AUTH_DISTRICT_AUTHORITY);
    }

    // Apportionment (APT) reads, reports included — FTA_ADMIN and the two APT roles only. Legacy
    // APT2 was an application of its own that only APT_VIEWER and APT_EDITOR could open; no FTA
    // role reached it. Must appear BEFORE the generic GET /api/** rule, which would let FTA_VIEWER
    // and the harvest roles in.
    authorize
        .requestMatchers(HttpMethod.GET, "/api/fta/apt/**")
        .hasAnyAuthority(
            RoleConstants.ADMIN_AUTHORITY,
            RoleConstants.APT_AUTHORITY, RoleConstants.APT_VIEWER_AUTHORITY);

    // Apportionment (APT) — FTA_ADMIN or FTA_APT_ADMIN for every write, in any org unit. Legacy
    // APT2 gave all writes to APT_EDITOR, with no finer split. Must appear BEFORE the generic
    // write rules.
    authorize
        .requestMatchers(HttpMethod.POST, "/api/fta/apt/**")
        .hasAnyAuthority(RoleConstants.ADMIN_AUTHORITY, RoleConstants.APT_AUTHORITY);
    authorize
        .requestMatchers(HttpMethod.PUT, "/api/fta/apt/**")
        .hasAnyAuthority(RoleConstants.ADMIN_AUTHORITY, RoleConstants.APT_AUTHORITY);
    authorize
        .requestMatchers(HttpMethod.DELETE, "/api/fta/apt/**")
        .hasAnyAuthority(RoleConstants.ADMIN_AUTHORITY, RoleConstants.APT_AUTHORITY);

    // FTA920R Assign/Transfer to Client on a range tenure — FTA_ADMIN or either range role; which
    // files each may change is RangeFileAccess. Must appear BEFORE the generic write rules.
    authorize
        .requestMatchers(HttpMethod.POST, "/api/fta/range-tenures/*/clients")
        .hasAnyAuthority(
            RoleConstants.ADMIN_AUTHORITY, RoleConstants.RANGE_HEADQUARTERS_AUTHORITY,
            RoleConstants.RANGE_DISTRICT_AUTHORITY);

    // FTA613R Range Usage (Save, Copy) and FTA615R Associated Land Base (add, update, remove) on
    // a range tenure — FTA_ADMIN or either range role; which files each may change is
    // RangeFileAccess. Must appear BEFORE the generic write rules.
    authorize
        .requestMatchers(
            HttpMethod.POST,
            "/api/fta/range-tenures/*/usage/**",
            "/api/fta/range-tenures/*/land-base",
            "/api/fta/range-tenures/*/land-base/**")
        .hasAnyAuthority(
            RoleConstants.ADMIN_AUTHORITY, RoleConstants.RANGE_HEADQUARTERS_AUTHORITY,
            RoleConstants.RANGE_DISTRICT_AUTHORITY);
    authorize
        .requestMatchers(
            HttpMethod.PUT,
            "/api/fta/range-tenures/*/usage/**",
            "/api/fta/range-tenures/*/land-base/**")
        .hasAnyAuthority(
            RoleConstants.ADMIN_AUTHORITY, RoleConstants.RANGE_HEADQUARTERS_AUTHORITY,
            RoleConstants.RANGE_DISTRICT_AUTHORITY);

    // FTA100R the range Tenure tab (Save, Retire, Cancel Replacement, special conditions) and its
    // Add New of a range tenure — FTA_ADMIN or either range role; which files (and districts)
    // each may write is RangeFileAccess / mayEditRangeDistrict. Must appear BEFORE the generic
    // write rules.
    authorize
        .requestMatchers(
            HttpMethod.POST,
            "/api/fta/range-tenures",
            "/api/fta/range-tenures/*/tenure-tab/retire",
            "/api/fta/range-tenures/*/tenure-tab/cancel-replacement",
            "/api/fta/range-tenures/*/special-conditions")
        .hasAnyAuthority(
            RoleConstants.ADMIN_AUTHORITY, RoleConstants.RANGE_HEADQUARTERS_AUTHORITY,
            RoleConstants.RANGE_DISTRICT_AUTHORITY);
    authorize
        .requestMatchers(
            HttpMethod.PUT,
            "/api/fta/range-tenures/*/tenure-tab",
            "/api/fta/range-tenures/*/special-conditions/*")
        .hasAnyAuthority(
            RoleConstants.ADMIN_AUTHORITY, RoleConstants.RANGE_HEADQUARTERS_AUTHORITY,
            RoleConstants.RANGE_DISTRICT_AUTHORITY);
    authorize
        .requestMatchers(HttpMethod.DELETE, "/api/fta/range-tenures/*/special-conditions/*")
        .hasAnyAuthority(
            RoleConstants.ADMIN_AUTHORITY, RoleConstants.RANGE_HEADQUARTERS_AUTHORITY,
            RoleConstants.RANGE_DISTRICT_AUTHORITY);

    // FTA307 Upload Exhibit A, from the tenure application tab (timber and range pages alike) —
    // FTA_ADMIN or FTA_HARVEST_AUTH_SENIOR_ADMIN: legacy enabled it for super user, feature admin
    // and senior admin (FTA_950X_TEN_APP's v_can_regen), whose new roles these are; not the range
    // tech, whom the package left disabled. Must appear BEFORE the generic POST /api/** rule.
    authorize
        .requestMatchers(HttpMethod.POST, "/api/fta/tenures/*/tenure-applications/*/exhibit-a")
        .hasAnyAuthority(
            RoleConstants.ADMIN_AUTHORITY, RoleConstants.HARVEST_AUTH_SENIOR_AUTHORITY);

    // FTA306 Regenerate Exhibit A (its popup's lists and the request): the same roles as Upload —
    // legacy FTA950 enabled both buttons on one flag (v_can_regen). Must appear BEFORE the generic
    // POST /api/** rule and the Exhibit A reads (GET exhibit-a/**) below.
    authorize
        .requestMatchers("/api/fta/tenures/*/tenure-applications/*/exhibit-a/regenerate")
        .hasAnyAuthority(
            RoleConstants.ADMIN_AUTHORITY, RoleConstants.HARVEST_AUTH_SENIOR_AUTHORITY);

    // Write operations — FTA_ADMIN only
    authorize
        .requestMatchers(HttpMethod.POST, "/api/**")
        .hasAuthority(RoleConstants.ADMIN_AUTHORITY);

    authorize
        .requestMatchers(HttpMethod.PUT, "/api/**")
        .hasAuthority(RoleConstants.ADMIN_AUTHORITY);

    authorize
        .requestMatchers(HttpMethod.DELETE, "/api/**")
        .hasAuthority(RoleConstants.ADMIN_AUTHORITY);

    // The forest client type-ahead, which APT's Create relationship dialog uses too: every role
    // that reads FTA, plus FTA_APT_ADMIN (the only APT role that creates relationships).
    authorize
        .requestMatchers(HttpMethod.GET, "/api/fta/clients/suggest")
        .hasAnyAuthority(
            RoleConstants.ADMIN_AUTHORITY,
            RoleConstants.VIEWER_AUTHORITY,
            RoleConstants.TIMBER_MARK_HEADQUARTERS_AUTHORITY,
            RoleConstants.TIMBER_MARK_DISTRICT_AUTHORITY,
            RoleConstants.HARVEST_AUTH_SENIOR_AUTHORITY,
            RoleConstants.HARVEST_AUTH_DISTRICT_AUTHORITY,
            RoleConstants.RANGE_HEADQUARTERS_AUTHORITY,
            RoleConstants.RANGE_DISTRICT_AUTHORITY,
            RoleConstants.APT_AUTHORITY);

    // A picked client's locations, for the location field beside the client field: every role
    // that reads FTA. Not APT, whose Create relationship links clients, not locations.
    authorize
        .requestMatchers(HttpMethod.GET, "/api/fta/clients/*/locations")
        .hasAnyAuthority(
            RoleConstants.ADMIN_AUTHORITY,
            RoleConstants.VIEWER_AUTHORITY,
            RoleConstants.TIMBER_MARK_HEADQUARTERS_AUTHORITY,
            RoleConstants.TIMBER_MARK_DISTRICT_AUTHORITY,
            RoleConstants.HARVEST_AUTH_SENIOR_AUTHORITY,
            RoleConstants.HARVEST_AUTH_DISTRICT_AUTHORITY,
            RoleConstants.RANGE_HEADQUARTERS_AUTHORITY,
            RoleConstants.RANGE_DISTRICT_AUTHORITY);

    // The FTA008 Application Metrics Export, a cutting permit application report: FTA_ADMIN and
    // the two harvest authorization roles only. Must appear BEFORE the generic GET /api/** rule.
    authorize
        .requestMatchers(HttpMethod.GET, "/api/fta/application-metrics/export")
        .hasAnyAuthority(
            RoleConstants.ADMIN_AUTHORITY,
            RoleConstants.HARVEST_AUTH_SENIOR_AUTHORITY,
            RoleConstants.HARVEST_AUTH_DISTRICT_AUTHORITY);

    // Range tenure search and detail — the generic GET roles plus both range roles. Must appear BEFORE the generic GET /api/** rule, which excludes the range roles.
    authorize
        .requestMatchers(
            HttpMethod.GET,
            "/api/fta/range-tenures",
            "/api/fta/range-tenures/**")
        .hasAnyAuthority(
            RoleConstants.ADMIN_AUTHORITY,
            RoleConstants.VIEWER_AUTHORITY,
            RoleConstants.HARVEST_AUTH_SENIOR_AUTHORITY,
            RoleConstants.HARVEST_AUTH_DISTRICT_AUTHORITY,
            RoleConstants.RANGE_HEADQUARTERS_AUTHORITY,
            RoleConstants.RANGE_DISTRICT_AUTHORITY);

    // The Exhibit A (legacy FTA304, the tenure application tab's Exhibit A link): every role that
    // reads that tab except FTA_RANGE_HEADQUARTERS_ADMIN — legacy's Forest Practices Branch
    // profile, whose role it is, had no FTA304 link. Must appear BEFORE the shared tab reads below.
    // A map feature's image (legacy FTA305, linked from FTA952's and FTA905's rows) too: legacy's
    // FTA305 row is FTA304's, profile for profile.
    authorize
        .requestMatchers(
            HttpMethod.GET,
            "/api/fta/tenures/*/tenure-applications/*/exhibit-a",
            "/api/fta/tenures/*/tenure-applications/*/exhibit-a/**",
            "/api/fta/tenures/*/map-features/*/exhibit-a",
            "/api/fta/tenures/*/map-features/*/exhibit-a/**")
        .hasAnyAuthority(
            RoleConstants.ADMIN_AUTHORITY,
            RoleConstants.VIEWER_AUTHORITY,
            RoleConstants.TIMBER_MARK_HEADQUARTERS_AUTHORITY,
            RoleConstants.TIMBER_MARK_DISTRICT_AUTHORITY,
            RoleConstants.HARVEST_AUTH_SENIOR_AUTHORITY,
            RoleConstants.HARVEST_AUTH_DISTRICT_AUTHORITY,
            RoleConstants.RANGE_DISTRICT_AUTHORITY);

    // Reads the range screens share with the timber mark roles' allow-list below: the code lists,
    // the default org unit, and the range tenure page's tabs legacy's FtaRangeTabs shared with
    // the timber set (910, 920, 950x, 970). Every role of that list plus both range roles. Must
    // appear BEFORE it, as the first matching rule wins.
    authorize
        .requestMatchers(
            HttpMethod.GET,
            "/api/fta/code-lists/**",
            "/api/fta/org-unit-default",
            "/api/fta/tenures/*/associated-files",
            "/api/fta/tenures/*/associated-clients",
            "/api/fta/tenures/*/tenure-applications",
            "/api/fta/tenures/*/tenure-applications/**",
            "/api/fta/tenures/*/notes")
        .hasAnyAuthority(
            RoleConstants.ADMIN_AUTHORITY,
            RoleConstants.VIEWER_AUTHORITY,
            RoleConstants.TIMBER_MARK_HEADQUARTERS_AUTHORITY,
            RoleConstants.TIMBER_MARK_DISTRICT_AUTHORITY,
            RoleConstants.HARVEST_AUTH_SENIOR_AUTHORITY,
            RoleConstants.HARVEST_AUTH_DISTRICT_AUTHORITY,
            RoleConstants.RANGE_HEADQUARTERS_AUTHORITY,
            RoleConstants.RANGE_DISTRICT_AUTHORITY);

    // Reads open to FTA_TIMBER_MARK_HEADQUARTERS_ADMIN as well — only what its screens call. Must
    // appear BEFORE the generic GET /api/** rule, which excludes that role.
    authorize
        .requestMatchers(
            HttpMethod.GET,
            "/api/fta/code-lists/**",
            "/api/fta/tenures",            // Tenure Search (+ /export, detail below)
            "/api/fta/tenures/*",
            "/api/fta/tenures/*/**",       // the tenure detail's tabs (cutting permits, cut blocks…)
            "/api/fta/tenure-lookups/**",  // code lists the tenure detail's tabs use
            "/api/fta/timber-marks",       // Timber Mark Search
            "/api/fta/timber-marks/export",
            "/api/fta/timber-marks/*/harvest-history",  // the cutting permit detail's tab
            "/api/fta/timber-marks/*/mark-report",  // its (and the tenure's) Print Mark Report
            "/api/fta/cutting-permits/*",  // the detail Timber Mark Search opens
            "/api/fta/marks",              // Application/Amendment List
            "/api/fta/marks/*",            // private mark detail
            "/api/fta/marks/*/snapshot",   // its point-in-time PDF
            "/api/fta/org-unit-default")   // the default district (FAM scope), for search defaults
        .hasAnyAuthority(
            RoleConstants.ADMIN_AUTHORITY,
            RoleConstants.VIEWER_AUTHORITY,
            RoleConstants.TIMBER_MARK_HEADQUARTERS_AUTHORITY,
            RoleConstants.TIMBER_MARK_DISTRICT_AUTHORITY,
            RoleConstants.HARVEST_AUTH_SENIOR_AUTHORITY,
            RoleConstants.HARVEST_AUTH_DISTRICT_AUTHORITY);

    // Read operations — FTA_ADMIN, FTA_VIEWER and the harvest roles. The APT roles read only
    // /api/fta/apt/** (above).
    authorize
        .requestMatchers(HttpMethod.GET, "/api/**")
        .hasAnyAuthority(
            RoleConstants.ADMIN_AUTHORITY, RoleConstants.VIEWER_AUTHORITY,
            RoleConstants.HARVEST_AUTH_SENIOR_AUTHORITY,
            RoleConstants.HARVEST_AUTH_DISTRICT_AUTHORITY);

    // ── Infrastructure / public routes (declared last) ──────────────

    // CORS pre-flight — must be permitted so browsers can negotiate auth headers
    authorize
        .requestMatchers(HttpMethod.OPTIONS, "/**")
        .permitAll();

    // Static assets served by the SPA
    authorize
        .requestMatchers(
            HttpMethod.GET,
            "/",
            "/index.html",
            "/manifest.json",
            "/robots.txt",
            "/favicon.ico",
            "/sw.js",
            "/*.js",
            "/*.css",
            "/*.png",
            "/*.svg",
            "/*.ico",
            "/*.woff2",
            "/assets/**",
            "/icons/**",
            "/screenshots/**"
        )
        .permitAll();

    // Actuator health / info probes
    authorize
        .requestMatchers(HttpMethod.GET, "/actuator/**")
        .permitAll();

    authorize
        .requestMatchers("/error")
        .permitAll();

    // SPA fallback — allows the browser to receive index.html for any
    // client-side route (e.g. /pub/fta/authCallback after the Keycloak redirect).
    // API paths are already matched and enforced above, so this cannot
    // expose any protected /api/** endpoint.
    authorize
        .requestMatchers(HttpMethod.GET, "/**")
        .permitAll();

    // ── Deny everything else ────────────────────────────────────────
    authorize
        .anyRequest().denyAll();
  }
}
