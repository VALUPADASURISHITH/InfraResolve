export function Input({
  id,
  label,
  error,
  helperText,
  required = false,
  className = '',
  ...rest
}) {
  const inputId = id || rest.name;

  return (
    <div className={`ir-field ${className}`.trim()}>
      {label && (
        <label htmlFor={inputId} className="ir-label">
          {label}
          {required && <span className="ir-required" aria-hidden="true"> *</span>}
        </label>
      )}
      <input
        id={inputId}
        className={`ir-input ${error ? 'ir-input-error' : ''}`.trim()}
        aria-invalid={error ? 'true' : 'false'}
        aria-describedby={error ? `${inputId}-error` : undefined}
        required={required}
        {...rest}
      />
      {error && (
        <p id={`${inputId}-error`} className="ir-field-error" role="alert">
          {error}
        </p>
      )}
      {!error && helperText && (
        <p className="ir-field-helper">{helperText}</p>
      )}
    </div>
  );
}
