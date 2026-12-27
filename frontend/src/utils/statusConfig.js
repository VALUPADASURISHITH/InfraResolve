export const COMPLAINT_STATUS_META = {
  REPORTED: { label: 'Reported', variant: 'reported' },
  ASSIGNED: { label: 'Assigned', variant: 'assigned' },
  IN_PROGRESS: { label: 'In Progress', variant: 'in-progress' },
  RESOLVED: { label: 'Resolved', variant: 'resolved' },
  CLOSED: { label: 'Closed', variant: 'closed' },
  REOPENED: { label: 'Reopened', variant: 'reopened' },
};

export function getStatusMeta(status) {
  return (
    COMPLAINT_STATUS_META[status] || {
      label: status || 'Unknown',
      variant: 'reported',
    }
  );
}

export function formatDateTime(isoValue) {
  if (!isoValue) {
    return '—';
  }
  const date = new Date(isoValue);
  if (Number.isNaN(date.getTime())) {
    return '—';
  }
  return date.toLocaleString();
}
