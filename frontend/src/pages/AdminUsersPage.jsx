import { useEffect, useState } from 'react';
import {
  createAdminUser,
  getAdminDepartments,
  getAdminUsers,
  updateAdminUserActive,
} from '../api/adminApi.js';
import { Button } from '../components/Button.jsx';
import { EmptyState } from '../components/EmptyState.jsx';
import { ErrorMessage } from '../components/ErrorMessage.jsx';
import { Input } from '../components/Input.jsx';
import { LoadingSpinner } from '../components/LoadingSpinner.jsx';
import { PageHeader } from '../components/PageHeader.jsx';
import { useAuth } from '../context/useAuth.js';
import { getRoleLabel } from '../utils/roleConfig.js';
import './AuthPages.css';

const SIMPLE_EMAIL_REGEX = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

export function AdminUsersPage() {
  const { user: currentUser } = useAuth();

  const [users, setUsers] = useState([]);
  const [departments, setDepartments] = useState([]);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState(null);

  const [searchQuery, setSearchQuery] = useState('');
  const [roleFilter, setRoleFilter] = useState('');
  const [statusFilter, setStatusFilter] = useState('');

  const [showCreateForm, setShowCreateForm] = useState(false);
  const [name, setName] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [role, setRole] = useState('STUDENT');
  const [departmentId, setDepartmentId] = useState('');
  const [fieldErrors, setFieldErrors] = useState({});
  const [createError, setCreateError] = useState(null);
  const [creating, setCreating] = useState(false);
  const [successMessage, setSuccessMessage] = useState('');

  const [pendingToggleUser, setPendingToggleUser] = useState(null);
  const [togglingUserId, setTogglingUserId] = useState(null);
  const [toggleError, setToggleError] = useState(null);

  async function loadUsersAndDepartments() {
    setLoading(true);
    setLoadError(null);
    try {
      const [allUsers, allDepts] = await Promise.all([
        getAdminUsers(),
        getAdminDepartments(),
      ]);
      setUsers(Array.isArray(allUsers) ? allUsers : []);
      setDepartments(Array.isArray(allDepts) ? allDepts : []);
    } catch (err) {
      setLoadError(err.message || 'Unable to load user accounts.');
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    let active = true;
    async function fetchInitial() {
      try {
        const [allUsers, allDepts] = await Promise.all([
          getAdminUsers(),
          getAdminDepartments(),
        ]);
        if (active) {
          setUsers(Array.isArray(allUsers) ? allUsers : []);
          setDepartments(Array.isArray(allDepts) ? allDepts : []);
          setLoadError(null);
        }
      } catch (err) {
        if (active) {
          setLoadError(err.message || 'Unable to load user accounts.');
        }
      } finally {
        if (active) {
          setLoading(false);
        }
      }
    }
    fetchInitial();
    return () => {
      active = false;
    };
  }, []);

  function handleRoleChange(nextRole) {
    setRole(nextRole);
    if (nextRole !== 'DEPARTMENT_OFFICIAL') {
      setDepartmentId('');
      if (fieldErrors.departmentId) {
        const nextErrors = { ...fieldErrors };
        delete nextErrors.departmentId;
        setFieldErrors(nextErrors);
      }
    }
  }

  function validateCreateForm() {
    const errors = {};
    const trimmedName = name.trim();
    const trimmedEmail = email.trim();

    if (!trimmedName) {
      errors.name = 'Name is required';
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
      errors.confirmPassword = 'Confirm password is required';
    } else if (password !== confirmPassword) {
      errors.confirmPassword = 'Passwords do not match';
    }

    if (role === 'DEPARTMENT_OFFICIAL' && !departmentId) {
      errors.departmentId = 'Department is required for Department Official accounts';
    }

    return errors;
  }

  async function handleCreateSubmit(event) {
    event.preventDefault();
    if (creating) {
      return;
    }

    setCreateError(null);
    setSuccessMessage('');
    const errors = validateCreateForm();
    setFieldErrors(errors);
    if (Object.keys(errors).length > 0) {
      return;
    }

    setCreating(true);
    try {
      const created = await createAdminUser({
        name: name.trim(),
        email: email.trim(),
        password,
        role,
        departmentId: role === 'DEPARTMENT_OFFICIAL' ? Number(departmentId) : null,
      });

      setUsers((prev) => [...prev, created]);
      setName('');
      setEmail('');
      setPassword('');
      setConfirmPassword('');
      setRole('STUDENT');
      setDepartmentId('');
      setFieldErrors({});
      setShowCreateForm(false);
      setSuccessMessage(`Account created for ${created.name} (${created.email}).`);
    } catch (err) {
      setCreateError({
        message: err.message || 'Unable to create user.',
        errors: err.errors || null,
      });
    } finally {
      setCreating(false);
    }
  }

  async function handleConfirmToggle() {
    if (!pendingToggleUser || togglingUserId !== null) {
      return;
    }

    const target = pendingToggleUser;
    const nextActive = !target.active;
    setToggleError(null);
    setSuccessMessage('');
    setTogglingUserId(target.id);

    try {
      const updated = await updateAdminUserActive(target.id, nextActive);
      setUsers((prev) => prev.map((u) => (u.id === updated.id ? updated : u)));
      setPendingToggleUser(null);
      setSuccessMessage(
        `${updated.name} has been ${updated.active ? 'activated' : 'deactivated'}.`,
      );
    } catch (err) {
      setToggleError({
        message: err.message || 'Unable to update account status.',
        errors: err.errors || null,
      });
    } finally {
      setTogglingUserId(null);
    }
  }

  const normalizedQuery = searchQuery.trim().toLowerCase();
  const filteredUsers = users.filter((u) => {
    if (normalizedQuery) {
      const matchesName = u.name.toLowerCase().includes(normalizedQuery);
      const matchesEmail = u.email.toLowerCase().includes(normalizedQuery);
      if (!matchesName && !matchesEmail) {
        return false;
      }
    }
    if (roleFilter && u.role !== roleFilter) {
      return false;
    }
    if (statusFilter === 'active' && !u.active) {
      return false;
    }
    if (statusFilter === 'inactive' && u.active) {
      return false;
    }
    return true;
  });

  return (
    <div className="stack-lg">
      <PageHeader
        title="User Management"
        subtitle="Create accounts for any role and manage account activation status."
        actions={
          <div className="row-wrap">
            <Button
              variant="secondary"
              size="sm"
              onClick={loadUsersAndDepartments}
              disabled={loading}
            >
              Refresh
            </Button>
            <Button
              variant="primary"
              size="sm"
              onClick={() => {
                setShowCreateForm((prev) => !prev);
                setCreateError(null);
              }}
            >
              {showCreateForm ? 'Close Create Form' : 'Create User'}
            </Button>
          </div>
        }
      />

      {successMessage && (
        <div className="ir-alert-success" role="status">
          {successMessage}
        </div>
      )}

      {toggleError && (
        <ErrorMessage
          title="Status update failed"
          message={toggleError.message}
          errors={toggleError.errors}
        />
      )}

      {pendingToggleUser && (
        <section className="card stack-sm" role="alertdialog" aria-labelledby="confirm-toggle-title">
          <h2 id="confirm-toggle-title" className="card-title">
            Confirm Account {pendingToggleUser.active ? 'Deactivation' : 'Activation'}
          </h2>
          <p className="ir-field-helper" style={{ color: 'var(--color-text-primary)' }}>
            {pendingToggleUser.active
              ? `Are you sure you want to deactivate ${pendingToggleUser.name} (${pendingToggleUser.email})? Inactive users cannot access the application and any active session will be rejected.`
              : `Are you sure you want to reactivate ${pendingToggleUser.name} (${pendingToggleUser.email})?`}
          </p>
          <div className="row-wrap">
            <Button
              variant={pendingToggleUser.active ? 'danger' : 'primary'}
              size="sm"
              loading={togglingUserId === pendingToggleUser.id}
              onClick={handleConfirmToggle}
            >
              Confirm {pendingToggleUser.active ? 'Deactivate' : 'Activate'}
            </Button>
            <Button
              variant="secondary"
              size="sm"
              disabled={togglingUserId !== null}
              onClick={() => setPendingToggleUser(null)}
            >
              Cancel
            </Button>
          </div>
        </section>
      )}

      {showCreateForm && (
        <section className="card stack-md">
          <div>
            <h2 className="card-title">Create User Account</h2>
            <p className="card-subtitle" style={{ marginBottom: 0 }}>
              Assign any role. Department selection is required for Department Officials.
            </p>
          </div>

          {createError && (
            <ErrorMessage
              title="Unable to create user"
              message={createError.message}
              errors={createError.errors}
            />
          )}

          <form className="stack-md" onSubmit={handleCreateSubmit} noValidate>
            <div className="grid-2">
              <Input
                id="admin-create-name"
                label="Full Name"
                value={name}
                onChange={(e) => setName(e.target.value)}
                error={fieldErrors.name}
                required
              />
              <Input
                id="admin-create-email"
                type="email"
                label="Email"
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                error={fieldErrors.email}
                required
              />
            </div>

            <div className="grid-2">
              <div className="ir-field">
                <label htmlFor="admin-create-role" className="ir-label">
                  Role <span className="ir-required" aria-hidden="true">*</span>
                </label>
                <select
                  id="admin-create-role"
                  className="ir-select"
                  value={role}
                  onChange={(e) => handleRoleChange(e.target.value)}
                >
                  <option value="STUDENT">Student</option>
                  <option value="STAFF">Staff</option>
                  <option value="DEPARTMENT_OFFICIAL">Department Official</option>
                  <option value="ADMIN">Administrator</option>
                </select>
              </div>

              {role === 'DEPARTMENT_OFFICIAL' && (
                <div className="ir-field">
                  <label htmlFor="admin-create-dept" className="ir-label">
                    Department <span className="ir-required" aria-hidden="true">*</span>
                  </label>
                  <select
                    id="admin-create-dept"
                    className="ir-select"
                    value={departmentId}
                    onChange={(e) => setDepartmentId(e.target.value)}
                  >
                    <option value="">Select department</option>
                    {departments.map((dept) => (
                      <option key={dept.id} value={dept.id}>
                        {dept.name}
                      </option>
                    ))}
                  </select>
                  {fieldErrors.departmentId && (
                    <p className="ir-field-error" role="alert">
                      {fieldErrors.departmentId}
                    </p>
                  )}
                </div>
              )}
            </div>

            <div className="grid-2">
              <div className="ir-field">
                <label htmlFor="admin-create-password" className="ir-label">
                  Password <span className="ir-required" aria-hidden="true">*</span>
                </label>
                <div className="ir-password-wrap">
                  <input
                    id="admin-create-password"
                    type={showPassword ? 'text' : 'password'}
                    className={`ir-input ${fieldErrors.password ? 'ir-input-error' : ''}`.trim()}
                    autoComplete="new-password"
                    value={password}
                    onChange={(e) => setPassword(e.target.value)}
                    required
                  />
                  <button
                    type="button"
                    className="ir-password-toggle"
                    onClick={() => setShowPassword((prev) => !prev)}
                    aria-label={showPassword ? 'Hide password' : 'Show password'}
                  >
                    {showPassword ? 'Hide' : 'Show'}
                  </button>
                </div>
                {fieldErrors.password ? (
                  <p className="ir-field-error" role="alert">
                    {fieldErrors.password}
                  </p>
                ) : (
                  <p className="ir-field-helper">Minimum 8 characters, max 72 UTF-8 bytes.</p>
                )}
              </div>

              <Input
                id="admin-create-confirm"
                type={showPassword ? 'text' : 'password'}
                label="Confirm Password"
                autoComplete="new-password"
                value={confirmPassword}
                onChange={(e) => setConfirmPassword(e.target.value)}
                error={fieldErrors.confirmPassword}
                required
              />
            </div>

            <div className="row-wrap">
              <Button type="submit" variant="primary" loading={creating}>
                Create Account
              </Button>
              <Button
                type="button"
                variant="secondary"
                disabled={creating}
                onClick={() => setShowCreateForm(false)}
              >
                Cancel
              </Button>
            </div>
          </form>
        </section>
      )}

      <section className="card">
        <div className="ir-filter-bar">
          <div className="ir-filter-item">
            <Input
              id="admin-user-search"
              label="Search Users"
              placeholder="Search by name or email..."
              value={searchQuery}
              onChange={(e) => setSearchQuery(e.target.value)}
            />
          </div>
          <div className="ir-filter-item">
            <div className="ir-field">
              <label htmlFor="admin-user-role-filter" className="ir-label">Role</label>
              <select
                id="admin-user-role-filter"
                className="ir-select"
                value={roleFilter}
                onChange={(e) => setRoleFilter(e.target.value)}
              >
                <option value="">All Roles</option>
                <option value="STUDENT">Student</option>
                <option value="STAFF">Staff</option>
                <option value="DEPARTMENT_OFFICIAL">Department Official</option>
                <option value="ADMIN">Administrator</option>
              </select>
            </div>
          </div>
          <div className="ir-filter-item">
            <div className="ir-field">
              <label htmlFor="admin-user-status-filter" className="ir-label">Account Status</label>
              <select
                id="admin-user-status-filter"
                className="ir-select"
                value={statusFilter}
                onChange={(e) => setStatusFilter(e.target.value)}
              >
                <option value="">All</option>
                <option value="active">Active</option>
                <option value="inactive">Inactive</option>
              </select>
            </div>
          </div>
          {(searchQuery || roleFilter || statusFilter) && (
            <Button
              variant="secondary"
              size="md"
              onClick={() => {
                setSearchQuery('');
                setRoleFilter('');
                setStatusFilter('');
              }}
            >
              Clear Filters
            </Button>
          )}
        </div>
      </section>

      {loading && <LoadingSpinner label="Loading user accounts..." />}

      {!loading && loadError && (
        <ErrorMessage
          title="Unable to load users"
          message={loadError}
          onRetry={loadUsersAndDepartments}
        />
      )}

      {!loading && !loadError && filteredUsers.length === 0 && (
        <EmptyState
          title="No matching users"
          description="No user accounts match your current search or filter criteria."
        />
      )}

      {!loading && !loadError && filteredUsers.length > 0 && (
        <section className="card">
          <div className="ir-table-wrap">
            <table className="ir-table">
              <thead>
                <tr>
                  <th>ID</th>
                  <th>Name</th>
                  <th>Email</th>
                  <th>Role</th>
                  <th>Department</th>
                  <th>Status</th>
                  <th>Action</th>
                </tr>
              </thead>
              <tbody>
                {filteredUsers.map((u) => {
                  const isSelf = currentUser && u.id === currentUser.id;
                  return (
                    <tr key={u.id}>
                      <td>#{u.id}</td>
                      <td><strong>{u.name}</strong></td>
                      <td>{u.email}</td>
                      <td>{getRoleLabel(u.role)}</td>
                      <td>{u.departmentName || '—'}</td>
                      <td>
                        <span
                          className={`ir-badge ${u.active ? 'ir-status-resolved' : 'ir-badge-escalated'}`}
                        >
                          {u.active ? 'Active' : 'Inactive'}
                        </span>
                      </td>
                      <td>
                        {isSelf ? (
                          <span className="ir-pill-neutral">Current account</span>
                        ) : (
                          <Button
                            variant={u.active ? 'secondary' : 'primary'}
                            size="sm"
                            disabled={togglingUserId !== null}
                            onClick={() => {
                              setToggleError(null);
                              setPendingToggleUser(u);
                            }}
                          >
                            {u.active ? 'Deactivate' : 'Activate'}
                          </Button>
                        )}
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        </section>
      )}
    </div>
  );
}
