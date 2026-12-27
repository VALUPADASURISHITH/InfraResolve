import { getStatusMeta } from '../utils/statusConfig.js';

export function StatusBadge({ status }) {
  const meta = getStatusMeta(status);
  return (
    <span className={`ir-badge ir-status-${meta.variant}`}>
      {meta.label}
    </span>
  );
}

export function EscalatedBadge({ escalatedAt }) {
  if (!escalatedAt) {
    return null;
  }
  return (
    <span
      className="ir-badge ir-badge-escalated"
      title={`Escalated at ${escalatedAt}`}
    >
      Escalated
    </span>
  );
}
