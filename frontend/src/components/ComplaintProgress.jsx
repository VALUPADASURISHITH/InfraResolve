const STAGES = [
  { key: 'REPORTED', label: 'Reported' },
  { key: 'ASSIGNED', label: 'Assigned' },
  { key: 'IN_PROGRESS', label: 'In Progress' },
  { key: 'RESOLVED', label: 'Resolved' },
  { key: 'CLOSED', label: 'Closed' },
];

export function ComplaintProgress({ status, compact = false }) {
  if (!status) {
    return null;
  }

  if (status === 'REOPENED') {
    return (
      <div
        className={`ir-progress-reopened ${compact ? 'ir-progress-reopened-compact' : ''}`.trim()}
        role="status"
        aria-label="Complaint status: Reopened. Another repair attempt is required."
      >
        <span className="ir-progress-reopened-dot" aria-hidden="true" />
        <div>
          <span className="ir-progress-reopened-title">Reopened</span>
          <span className="ir-progress-reopened-desc">
            {' '}
            — Previous resolution was rejected; another repair attempt is required.
          </span>
        </div>
      </div>
    );
  }

  const currentIndex = STAGES.findIndex((stage) => stage.key === status);

  return (
    <ol
      className={`ir-progress ${compact ? 'ir-progress-compact' : ''}`.trim()}
      aria-label={`Complaint lifecycle progress: ${STAGES[currentIndex]?.label || status}`}
    >
      {STAGES.map((stage, index) => {
        const isCompleted = currentIndex > index || (status === 'CLOSED' && index === currentIndex);
        const isCurrent = currentIndex === index && status !== 'CLOSED';
        const stateClass = isCompleted
          ? 'ir-progress-step-done'
          : isCurrent
            ? 'ir-progress-step-current'
            : 'ir-progress-step-pending';

        return (
          <li
            key={stage.key}
            className={`ir-progress-step ${stateClass}`}
            aria-current={isCurrent ? 'step' : undefined}
          >
            <span className="ir-progress-dot" aria-hidden="true">
              {isCompleted ? '✓' : index + 1}
            </span>
            <span className="ir-progress-label">{stage.label}</span>
          </li>
        );
      })}
    </ol>
  );
}
