import { Apps, ChartPie, Search, Document, Tag } from '@carbon/icons-react';
import { ClickableTile } from '@carbon/react';
import { useNavigate } from 'react-router-dom';

import SectionTile from '@/components/SectionTile';
import { useAuth } from '@/context/auth/useAuth';
import PageLayout from '@/pages/PageLayout';
import { isPathAllowedForUser } from '@/routes/access';

import type { FC } from 'react';
import './Welcome.scss';

const QUICK_LINKS = [
  {
    to: '/search/tenure',
    label: 'Tenure Search',
    desc: 'Find forest tenures and files',
    Icon: Search,
  },
  { to: '/tenures/add', label: 'Add Tenure', desc: 'Create a new forest tenure', Icon: Document },
  {
    to: '/search/range-tenure',
    label: 'Range Tenure Search',
    desc: 'Find range agreements and add new ones',
    Icon: Search,
  },
  {
    to: '/marks',
    label: 'Private Marks',
    desc: 'Timber mark applications & amendments',
    Icon: Tag,
  },
  {
    to: '/apt/management-units',
    label: 'Apportionment',
    desc: 'Management units, apportionments and commitments',
    Icon: ChartPie,
  },
];

/**
 * Whether to offer a quick link. A range role, which has no Tenure List or Tenure Search, adds
 * tenures from Range Tenure Search, so it gets that link in place of Add Tenure; the roles with
 * Tenure Search keep the links they had.
 */
function showLink(user: ReturnType<typeof useAuth>['user'], to: string): boolean {
  if (!isPathAllowedForUser(user, to)) return false;
  const rangeOnly = !isPathAllowedForUser(user, '/search/tenure');
  if (to === '/tenures/add') return !rangeOnly;
  if (to === '/search/range-tenure') return rangeOnly;
  return true;
}

/**
 * Home / welcome landing shown after login — the modern equivalent of the
 * legacy fta00Welcome screen. Greets the user and offers quick links into
 * the main workflows.
 */
const Welcome: FC = () => {
  const { user } = useAuth();
  const navigate = useNavigate();
  const firstName = user?.firstName || user?.displayName || 'there';

  return (
    <PageLayout title="Forest Tenure Administration" subtitle={`Welcome, ${firstName}.`}>
      <p className="welcome__intro">
        Administer harvest authorizations &amp; tenures, range agreements, and private timber marks.
        Choose a task below or use the menu to search.
      </p>
      <SectionTile title="Quick links" icon={Apps}>
        <div className="welcome__tiles">
          {QUICK_LINKS.filter(({ to }) => showLink(user, to)).map(({ to, label, desc, Icon }) => (
            <ClickableTile key={to} onClick={() => navigate(to)} className="welcome__tile">
              <Icon size={24} />
              <span className="welcome__tile-label">{label}</span>
              <span className="welcome__tile-desc">{desc}</span>
            </ClickableTile>
          ))}
        </div>
      </SectionTile>
    </PageLayout>
  );
};

export default Welcome;
