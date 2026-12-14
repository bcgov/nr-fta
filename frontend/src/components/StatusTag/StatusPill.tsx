import { statusCodeVariant, statusLabel } from './statusCodes';
import StatusTag from './StatusTag';

import type { FC } from 'react';

interface StatusPillProps {
  /** The status code, e.g. "HI". */
  code?: string | null;
  /** Its description, e.g. "Issued". */
  description?: string | null;
  /** The colour, when the code alone can't give it (e.g. a client or application state). */
  variant?: string;
  className?: string;
}

/**
 * How every FTA screen shows a status: a pill reading "<CODE> - <Description>", coloured from
 * the code. Shows "—" when there is neither code nor description.
 */
const StatusPill: FC<StatusPillProps> = ({ code, description, variant, className }) => {
  const label = statusLabel(code, description);
  if (!label) return <>—</>;
  return (
    <StatusTag status={label} variant={variant ?? statusCodeVariant(code)} className={className} />
  );
};

export default StatusPill;
