import { Launch } from '@carbon/icons-react';

import { clientUrl } from '@/lib/externalUrls';

import type { FC } from 'react';

import './ClientNumber.css';

interface Props {
  clientNumber: string | null | undefined;
  /** Shown when there is no client number. Defaults to an em dash. */
  fallback?: string;
}

/**
 * A client number, followed by an external-link icon that opens the client in the Client system
 * (a new tab) so its details can be checked or corrected there. The icon is left out when the
 * environment has no Client URL (`VITE_CLIENT_URL`).
 */
const ClientNumber: FC<Props> = ({ clientNumber, fallback = '—' }) => {
  const number = clientNumber?.trim();
  if (!number) return <>{fallback}</>;
  const href = clientUrl(number);
  return (
    <span className="client-number">
      {number}
      {href && (
        <a
          className="client-number__link"
          href={href}
          target="_blank"
          rel="noopener noreferrer"
          aria-label={`Open client ${number} in the Client system (new tab)`}
          title="Open in the Client system"
        >
          <Launch size={16} />
        </a>
      )}
    </span>
  );
};

export default ClientNumber;
