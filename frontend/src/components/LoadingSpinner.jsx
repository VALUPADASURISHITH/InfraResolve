export function LoadingSpinner({ label = 'Loading...', size = 'md' }) {
  return (
    <div className="ir-spinner-wrap" role="status" aria-live="polite">
      <span className={`ir-spinner ir-spinner-${size}`} aria-hidden="true" />
      {label && <span className="ir-spinner-label">{label}</span>}
    </div>
  );
}
