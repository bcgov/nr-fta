import { ChartPie, Document, Search, Settings, Sprout, Tag } from '@carbon/icons-react';

import type { FamLoginUser, ROLE_TYPE } from '@/context/auth/types';

import { isPathAllowedForUser } from './access';

import type { ComponentType } from 'react';

// The SideNav is two levels: a small set of section headings, each holding a
// flat list of destinations as plain labels; only the headings carry an icon.
// It mirrors the legacy FTA menu, which is a static
// JavaScript structure in `webapp/javascript/menuLinks.js` (lines 103-152)
// rendered by a DHTML menu engine — not a WebADE or Struts config, and the
// only place the menu is defined.
//
// Legacy declares five top-level menus (`NoOffFirstLineMenus=5`): Search,
// Tenures, Private Marks, Recreation and Admin. Labels and order below are
// legacy's verbatim, including where they read oddly.
//
// Six deliberate departures from legacy, each noted at the point it applies:
//   - Entries under Search drop legacy's "Search" suffix, as the heading already
//     says it: Tenure Search is Tenures here.
//   - Range has a heading of its own: the range searches and the range admin and
//     billing screens, which legacy spread over Search and Admin.
//   - Recreation is not here at all: that work moved to a separate internal
//     forestry application, so its menu and its Recreation Search entry are
//     dropped rather than left pointing nowhere.
//   - Legacy nests up to four levels under Admin; Carbon's SideNav supports
//     two, so Admin is flattened to a single list.
//   - Legacy's menu is not role-gated at all: every user sees all thirty items
//     and the server refuses the click. Here an entry is shown only when the
//     user's role may open its page (routes/access.ts): the admin screens are
//     hidden from viewers, a Timber Mark Headquarters Administrator sees only Tenure
//     Search, Timber Mark Search and Private Marks, a range role only the range searches,
//     and a Range Headquarters Administrator also the range admin and billing screens.
//   - Legacy's `Links` submenu (seven external systems) is omitted: its URLs
//     come from servlet init-params per environment and have no home in this
//     app's configuration yet.
//
// Detail and tab screens (tenure detail, cutting-permit detail, mark detail
// and so on) are reached contextually from a search result, not from the nav,
// so they do not appear here.

/** One destination in the nav. */
export type MenuLeaf = {
  id: string;
  label: string;
  path: string;
  roles?: string[];
};

/** A heading with its destinations. */
export type MenuSection = {
  id: string;
  label: string;
  /**
   * Shown beside the heading, and alone in the collapsed rail, which lists the
   * sections rather than every destination — clicking one opens the nav on
   * that section.
   */
  icon: ComponentType;
  items: MenuLeaf[];
  roles?: string[];
};

export type MenuItem = MenuLeaf;

const NAV: MenuSection[] = [
  {
    id: 'search',
    label: 'Search',
    icon: Search,
    items: [
      { id: 'search-tenure', label: 'Tenures', path: '/search/tenure' },
      {
        id: 'search-harvesting-authority',
        label: 'Harvesting Authorities',
        path: '/search/harvesting-authority',
      },
      {
        id: 'search-timber-mark',
        label: 'Timber Marks',
        path: '/search/timber-mark',
      },
      { id: 'search-cut-block', label: 'Cut Blocks', path: '/search/cut-block' },
      {
        id: 'search-metrics',
        label: 'Application Metrics Export',
        path: '/search/metrics',
      },
      // Legacy nests these two under a `Code Tables Search` submenu. Carbon
      // gives us two levels, and the submenu held nothing else, so they sit
      // directly under Search.
      { id: 'search-client', label: 'Clients', path: '/search/client' },
      {
        id: 'search-management-unit',
        label: 'Management Units',
        path: '/search/management-unit',
      },
    ],
  },
  {
    id: 'tenures',
    label: 'Tenures',
    icon: Document,
    items: [
      { id: 'tenure-detail', label: 'Tenure List', path: '/tenures' },
      // Not in legacy FTA: licensees uploaded these through ESF.
      { id: 'submission-upload', label: 'Upload Submission', path: '/submissions/upload' },
    ],
  },
  {
    id: 'private-marks',
    label: 'Private Marks',
    icon: Tag,
    items: [
      // Legacy labels these "Application/Amendment List" and "Mark Application";
      // shortened here, as the section heading already says Private Marks.
      // A new tenure and a new application are started from their list pages, not the menu.
      { id: 'marks-list', label: 'Application List', path: '/marks' },
    ],
  },
  // Not in legacy: its Range searches sat under Search and its range admin and billing screens
  // under Admin. Grouped here so the range work is in one place.
  {
    id: 'range',
    label: 'Range',
    icon: Sprout,
    items: [
      {
        id: 'search-range-tenure',
        label: 'Range Tenures',
        path: '/search/range-tenure',
      },
      // Not on the legacy menu: FTA006 was reachable only from within the
      // Range screens. It has a search screen here, so it is offered directly.
      {
        id: 'search-range-unit',
        label: 'Range Units',
        path: '/search/range-unit',
      },
      // Legacy: Admin > Range Admin Functions > Manage Zone.
      { id: 'admin-range-zone', label: 'Manage Zone', path: '/admin/range-zone' },
      // Legacy: Admin > Range Billing Menu > Calculate Range Bills > these four.
      {
        id: 'admin-billing-tenure',
        label: 'Tenure Billing Instructions',
        path: '/admin/billing/tenure',
      },
      {
        id: 'admin-billing-invoice',
        label: 'Invoice Preview',
        path: '/admin/billing/invoice-preview',
      },
      {
        id: 'admin-billing-pre',
        label: 'Pre Billing Report',
        path: '/admin/billing/pre-billing',
      },
      {
        // Legacy spells this "Submision" in the menu while the screen itself
        // says "Submission". Corrected here.
        id: 'admin-billing-approval',
        label: 'Tenure Approval Submission',
        path: '/admin/billing/approval',
      },
      // Legacy: Admin > Range Billing Menu > these three.
      {
        id: 'admin-billing-post',
        label: 'Post Billing Report',
        path: '/admin/billing/post-billing',
      },
      {
        id: 'admin-rates-fees',
        label: 'Rates and Fees Maintenance',
        path: '/admin/rates-fees',
      },
      // Legacy lists Archive Tenures twice — under Range Admin Functions and
      // again under Range Billing Menu, both pointing at FTA640. Once here.
      { id: 'admin-archive', label: 'Archive Tenures', path: '/admin/archive' },
    ],
  },
  // Not in legacy FTA: the APT2 application (nr-apt2), folded in. Its four top-level screens,
  // in APT2's order; the rest are reached from a management unit or licence.
  {
    id: 'apportionment',
    label: 'Apportionment',
    icon: ChartPie,
    items: [
      { id: 'apt-management-units', label: 'Management Units', path: '/apt/management-units' },
      { id: 'apt-licences', label: 'Licences', path: '/apt/licences' },
      { id: 'apt-linkages', label: 'Linkages', path: '/apt/linkages' },
      { id: 'apt-reports', label: 'Reports', path: '/apt/reports' },
    ],
  },
  {
    id: 'admin',
    label: 'Administration',
    icon: Settings,
    items: [
      { id: 'admin-audit', label: 'Audit Report', path: '/admin/audit' },
      {
        id: 'admin-rents-fees',
        label: 'Annual Rents and Fees Preparation',
        path: '/admin/rents-fees',
      },
      {
        id: 'admin-mark-transfer',
        label: 'Timber Mark Transfer',
        path: '/admin/mark-transfer',
      },
      {
        id: 'admin-org-unit',
        label: 'Organization Unit Maintenance',
        path: '/admin/org-unit',
      },
    ],
  },
];

const isVisible = (userRoles: string[], required?: string[]) =>
  !required || required.length === 0 || required.some((r) => userRoles.includes(r));

/**
 * The nav sections visible to the user's effective role.
 *
 * <p>An entry is shown only when the role may open its page — the same rule
 * the route guard applies, so the menu never offers a page that answers
 * Forbidden. A section or entry may also carry its own `roles` allow-list; a
 * section whose every entry is filtered out is dropped.
 *
 * <p>APT and range entries are the exception to "the effective role decides": an APT or range
 * administrator outranked by another role (a timber mark role, whose allow-list has neither)
 * still sees them, as access.isPathAllowedForUser still lets them in.
 *
 * @param userRoles  the user's canonical FTA role(s); the first is effective.
 * @param heldRoles  every role the user holds (the keys of `user.privileges`); defaults to
 *                   `userRoles`.
 */
export function getMenuSections(
  userRoles: string[],
  heldRoles: string[] = userRoles,
): MenuSection[] {
  const user: FamLoginUser = {
    roles: userRoles as ROLE_TYPE[],
    privileges: Object.fromEntries(heldRoles.map((r) => [r, null])),
  };
  const allowed = (path: string) => isPathAllowedForUser(user, path);
  return NAV.filter((section) => isVisible(userRoles, section.roles))
    .map((section) => ({
      ...section,
      items: section.items.filter((item) => isVisible(userRoles, item.roles) && allowed(item.path)),
    }))
    .filter((section) => section.items.length > 0);
}

/** The id of the section containing `path`, or undefined if none does. */
export function sectionIdForPath(
  userRoles: string[],
  path: string,
  heldRoles: string[] = userRoles,
): string | undefined {
  return getMenuSections(userRoles, heldRoles).find((section) =>
    section.items.some((item) => item.path === path),
  )?.id;
}
