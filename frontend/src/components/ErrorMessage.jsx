import { Button } from './Button.jsx';

export function ErrorMessage({
  title = 'Something went wrong',
  message,
  errors = null,
  onRetry = null,
}) {
  if (!message && !errors) {
    return null;
  }

  const fieldEntries = errors && typeof errors === 'object' ? Object.entries(errors) : [];

  return (
    <div className="ir-alert-error" role="alert">
      <div className="ir-alert-content">
        <p className="ir-alert-title">{title}</p>
        {message && <p className="ir-alert-message">{message}</p>}
        {fieldEntries.length > 0 && (
          <ul className="ir-alert-list">
            {fieldEntries.map(([field, detail]) => (
              <li key={field}>
                <strong>{field}:</strong> {detail}
              </li>
            ))}
          </ul>
        )}
      </div>
      {onRetry && (
        <Button variant="secondary" size="sm" onClick={onRetry}>
          Retry
        </Button>
      )}
    </div>
  );
}
