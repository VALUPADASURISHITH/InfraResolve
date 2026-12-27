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

const DATE_PART_FORMAT = new Intl.DateTimeFormat('en-GB', {
  day: 'numeric',
  month: 'short',
  year: 'numeric',
});

const TIME_PART_FORMAT = new Intl.DateTimeFormat('en-US', {
  hour: 'numeric',
  minute: '2-digit',
  hour12: true,
});

export function formatDateTime(isoValue) {
  if (!isoValue) {
    return '—';
  }
  const date = new Date(isoValue);
  if (Number.isNaN(date.getTime())) {
    return '—';
  }
  return `${DATE_PART_FORMAT.format(date)}, ${TIME_PART_FORMAT.format(date)}`;
}
