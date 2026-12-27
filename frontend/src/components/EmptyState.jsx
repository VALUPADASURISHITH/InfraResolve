export function EmptyState({
  title = 'No records found',
  description = 'There are no items to display right now.',
  action = null,
}) {
  return (
    <div className="ir-empty-state">
      <p className="ir-empty-title">{title}</p>
      <p className="ir-empty-desc">{description}</p>
      {action && <div className="ir-empty-action">{action}</div>}
    </div>
  );
}
