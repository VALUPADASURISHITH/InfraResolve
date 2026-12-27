import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { Button } from '../components/Button.jsx';
import { ErrorMessage } from '../components/ErrorMessage.jsx';
import { Input } from '../components/Input.jsx';
import { useAuth } from '../context/useAuth.js';
import './AuthPages.css';

const SIMPLE_EMAIL_REGEX = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

export function RegisterPage() {
  const { register } = useAuth();
  const navigate = useNavigate();

  const [name, setName] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [role, setRole] = useState('STUDENT');
  const [showPassword, setShowPassword] = useState(false);
  const [fieldErrors, setFieldErrors] = useState({});
  const [serverError, setServerError] = useState(null);
  const [submitting, setSubmitting] = useState(false);

  function validateForm() {
    const errors = {};
    const trimmedName = name.trim();
    const trimmedEmail = email.trim();

    if (!trimmedName) {
      errors.name = 'Full name is required';
    } else if (trimmedName.length > 100) {
      errors.name = 'Name must not exceed 100 characters';
    }

    if (!trimmedEmail) {
      errors.email = 'Email is required';
    } else if (!SIMPLE_EMAIL_REGEX.test(trimmedEmail)) {
      errors.email = 'Enter a valid email address';
    } else if (trimmedEmail.length > 254) {
      errors.email = 'Email must not exceed 254 characters';
    }

    if (!password) {
      errors.password = 'Password is required';
    } else if (password.length < 8) {
      errors.password = 'Password must be at least 8 characters';
    } else if (new TextEncoder().encode(password).length > 72) {
      errors.password = 'Password must not exceed 72 UTF-8 bytes';
    }

    if (!confirmPassword) {
      errors.confirmPassword = 'Confirm your password';
    } else if (password !== confirmPassword) {
      errors.confirmPassword = 'Passwords do not match';
    }

    if (role !== 'STUDENT' && role !== 'STAFF') {
      errors.role = 'Role must be Student or Staff';
    }

    return errors;
  }

  async function handleSubmit(event) {
    event.preventDefault();
    if (submitting) {
      return;
    }

    setServerError(null);
    const errors = validateForm();
    setFieldErrors(errors);
    if (Object.keys(errors).length > 0) {
      return;
    }

    setSubmitting(true);
    try {
      await register({
        name: name.trim(),
        email: email.trim(),
        password,
        role,
      });
      navigate('/login', {
        replace: true,
        state: {
          successMessage: 'Account created successfully. Please sign in with your credentials.',
        },
      });
    } catch (err) {
      setServerError({
        message: err.message || 'Unable to create account.',
        errors: err.errors || null,
      });
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <main className="ir-auth-page">
      <section className="ir-auth-card" aria-labelledby="register-heading">
        <div className="ir-auth-header">
          <div className="ir-auth-logo" aria-hidden="true">IR</div>
          <div>
            <p className="ir-auth-brand">InfraResolve</p>
            <p className="ir-auth-subtitle">Infrastructure Issue Tracking and Resolution</p>
          </div>
        </div>

        <h1 id="register-heading" className="ir-auth-title">Create Account</h1>
        <p className="ir-auth-desc">
          Register as a Student or Staff member to report and track campus issues.
        </p>

        {serverError && (
          <div className="stack-sm" style={{ marginBottom: '14px' }}>
            <ErrorMessage
              title="Registration failed"
              message={serverError.message}
              errors={serverError.errors}
            />
          </div>
        )}

        <form className="ir-auth-form" onSubmit={handleSubmit} noValidate>
          <Input
            id="register-name"
            name="name"
            type="text"
            label="Full Name"
            autoComplete="name"
            placeholder="Enter your full name"
            value={name}
            onChange={(e) => setName(e.target.value)}
            error={fieldErrors.name}
            required
          />

          <Input
            id="register-email"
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
            <label htmlFor="register-role" className="ir-label">
              Role <span className="ir-required" aria-hidden="true">*</span>
            </label>
            <select
              id="register-role"
              name="role"
              className="ir-select"
              value={role}
              onChange={(e) => setRole(e.target.value)}
            >
              <option value="STUDENT">Student</option>
              <option value="STAFF">Staff</option>
            </select>
            {fieldErrors.role && (
              <p className="ir-field-error" role="alert">
                {fieldErrors.role}
              </p>
            )}
          </div>

          <div className="ir-field">
            <label htmlFor="register-password" className="ir-label">
              Password <span className="ir-required" aria-hidden="true">*</span>
            </label>
            <div className="ir-password-wrap">
              <input
                id="register-password"
                name="password"
                type={showPassword ? 'text' : 'password'}
                className={`ir-input ${fieldErrors.password ? 'ir-input-error' : ''}`.trim()}
                autoComplete="new-password"
                placeholder="At least 8 characters"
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
            {fieldErrors.password ? (
              <p className="ir-field-error" role="alert">
                {fieldErrors.password}
              </p>
            ) : (
              <p className="ir-field-helper">
                Minimum 8 characters, maximum 72 UTF-8 bytes.
              </p>
            )}
          </div>

          <Input
            id="register-confirm-password"
            name="confirmPassword"
            type={showPassword ? 'text' : 'password'}
            label="Confirm Password"
            autoComplete="new-password"
            placeholder="Re-enter your password"
            value={confirmPassword}
            onChange={(e) => setConfirmPassword(e.target.value)}
            error={fieldErrors.confirmPassword}
            required
          />

          <Button
            type="submit"
            variant="primary"
            className="ir-auth-submit"
            loading={submitting}
          >
            Create Account
          </Button>
        </form>

        <p className="ir-auth-footer">
          Already have an account?{' '}
          <Link to="/login" className="ir-auth-link">
            Sign in
          </Link>
        </p>
      </section>
    </main>
  );
}
