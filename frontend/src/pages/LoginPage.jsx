import { useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { Button } from '../components/Button.jsx';
import { ErrorMessage } from '../components/ErrorMessage.jsx';
import { Input } from '../components/Input.jsx';
import { useAuth } from '../context/useAuth.js';
import { getDashboardPathForRole } from '../utils/roleConfig.js';
import './AuthPages.css';

const SIMPLE_EMAIL_REGEX = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

export function LoginPage() {
  const { login, sessionMessage, clearSessionMessage } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();

  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [fieldErrors, setFieldErrors] = useState({});
  const [serverError, setServerError] = useState(null);
  const [submitting, setSubmitting] = useState(false);

  const registrationSuccess = location.state?.successMessage || '';

  function validateForm() {
    const errors = {};
    const trimmedEmail = email.trim();

    if (!trimmedEmail) {
      errors.email = 'Email is required';
    } else if (!SIMPLE_EMAIL_REGEX.test(trimmedEmail)) {
      errors.email = 'Enter a valid email address';
    } else if (trimmedEmail.length > 254) {
      errors.email = 'Email must not exceed 254 characters';
    }

    if (!password) {
      errors.password = 'Password is required';
    } else if (new TextEncoder().encode(password).length > 72) {
      errors.password = 'Password must not exceed 72 UTF-8 bytes';
    }

    return errors;
  }

  async function handleSubmit(event) {
    event.preventDefault();
    if (submitting) {
      return;
    }

    clearSessionMessage();
    setServerError(null);

    const errors = validateForm();
    setFieldErrors(errors);
    if (Object.keys(errors).length > 0) {
      return;
    }

    setSubmitting(true);
    try {
      const authenticatedUser = await login({
        email: email.trim(),
        password,
      });
      navigate(getDashboardPathForRole(authenticatedUser.role), { replace: true });
    } catch (err) {
      setServerError({
        message: err.message || 'Unable to sign in. Please check your credentials.',
        errors: err.errors || null,
      });
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <main className="ir-auth-page">
      <section className="ir-auth-card" aria-labelledby="login-heading">
        <div className="ir-auth-header">
          <div className="ir-auth-logo" aria-hidden="true">IR</div>
          <div>
            <p className="ir-auth-brand">InfraResolve</p>
            <p className="ir-auth-subtitle">Infrastructure Issue Tracking and Resolution</p>
          </div>
        </div>

        <h1 id="login-heading" className="ir-auth-title">Sign In</h1>
        <p className="ir-auth-desc">
          Sign in to access your InfraResolve dashboard.
        </p>

        {registrationSuccess && (
          <div className="ir-alert-success" role="status">
            {registrationSuccess}
          </div>
        )}

        {!registrationSuccess && sessionMessage && (
          <div className="stack-sm" style={{ marginBottom: '14px' }}>
            <ErrorMessage title="Session notice" message={sessionMessage} />
          </div>
        )}

        {serverError && (
          <div className="stack-sm" style={{ marginBottom: '14px' }}>
            <ErrorMessage
              title="Sign in failed"
              message={serverError.message}
              errors={serverError.errors}
            />
          </div>
        )}

        <form className="ir-auth-form" onSubmit={handleSubmit} noValidate>
          <Input
            id="login-email"
            name="email"
            type="email"
            label="Email"
            autoComplete="email"
            placeholder="name@organization.edu"
            value={email}
            onChange={(e) => setEmail(e.target.value)}
            error={fieldErrors.email}
            required
          />

          <div className="ir-field">
            <label htmlFor="login-password" className="ir-label">
              Password <span className="ir-required" aria-hidden="true">*</span>
            </label>
            <div className="ir-password-wrap">
              <input
                id="login-password"
                name="password"
                type={showPassword ? 'text' : 'password'}
                className={`ir-input ${fieldErrors.password ? 'ir-input-error' : ''}`.trim()}
                autoComplete="current-password"
                placeholder="Enter your password"
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                aria-invalid={fieldErrors.password ? 'true' : 'false'}
                required
              />
              <button
                type="button"
                className="ir-password-toggle"
                onClick={() => setShowPassword((prev) => !prev)}
                aria-label={showPassword ? 'Hide password' : 'Show password'}
                aria-pressed={showPassword}
              >
                {showPassword ? 'Hide' : 'Show'}
              </button>
            </div>
            {fieldErrors.password && (
              <p className="ir-field-error" role="alert">
                {fieldErrors.password}
              </p>
            )}
          </div>

          <Button
            type="submit"
            variant="primary"
            className="ir-auth-submit"
            loading={submitting}
          >
            Sign In
          </Button>
        </form>

        <p className="ir-auth-footer">
          Need an account?{' '}
          <Link to="/register" className="ir-auth-link">
            Create an account
          </Link>
        </p>
      </section>
    </main>
  );
}
