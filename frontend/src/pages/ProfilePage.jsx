import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { Button } from '../components/Button.jsx';
import { PageHeader } from '../components/PageHeader.jsx';
import { useAuth } from '../context/useAuth.js';
import {
  getDashboardPathForRole,
  getRoleLabel,
  getUserInitials,
} from '../utils/roleConfig.js';

export function ProfilePage() {
  const { user, logout } = useAuth();
  const navigate = useNavigate();
  const [loggingOut, setLoggingOut] = useState(false);

  if (!user) {
    return null;
  }

  const dashboardPath = getDashboardPathForRole(user.role);
  const initials = getUserInitials(user.name);

  async function handleLogout() {
    if (loggingOut) {
      return;
    }
    setLoggingOut(true);
    try {
      await logout();
      navigate('/login', { replace: true });
    } finally {
      setLoggingOut(false);
    }
  }

  return (
    <div className="stack-lg">
      <PageHeader
        title="My Profile"
        subtitle="Authenticated account details."
        actions={
          <Link to={dashboardPath}>
            <Button variant="secondary" size="sm">Back to Dashboard</Button>
          </Link>
        }
      />

      <section className="card stack-md" style={{ padding: 0, overflow: 'hidden' }}>
        <div className="ir-profile-banner">
          <div className="ir-avatar ir-avatar-lg" aria-hidden="true">
            {initials}
          </div>
          <div className="ir-profile-identity">
            <h2 className="ir-profile-name">{user.name}</h2>
            <div className="row-wrap" style={{ marginTop: '6px' }}>
              <span className="ir-profile-role-pill">{getRoleLabel(user.role)}</span>
              <span
                className={`ir-badge ${user.active ? 'ir-status-resolved' : 'ir-status-reopened'}`}
              >
                {user.active ? 'Active' : 'Inactive'}
              </span>
            </div>
          </div>
        </div>

        <div className="stack-md" style={{ padding: '0 20px 20px' }}>
          <div className="ir-detail-grid">
            <div>
              <p className="ir-detail-label">Full Name</p>
              <p className="ir-detail-value">{user.name}</p>
            </div>
            <div>
              <p className="ir-detail-label">Registered Email</p>
              <p className="ir-detail-value">{user.email}</p>
            </div>
            <div>
              <p className="ir-detail-label">Role</p>
              <p className="ir-detail-value">{getRoleLabel(user.role)}</p>
            </div>
            <div>
              <p className="ir-detail-label">Account Status</p>
              <p className="ir-detail-value">{user.active ? 'Active' : 'Inactive'}</p>
            </div>
            {user.role === 'DEPARTMENT_OFFICIAL' && (
              <div>
                <p className="ir-detail-label">Department</p>
                <p className="ir-detail-value">{user.departmentName || 'Unassigned'}</p>
              </div>
            )}
          </div>

          <div className="ir-profile-actions">
            <Button variant="danger" onClick={handleLogout} loading={loggingOut}>
              Logout
            </Button>
          </div>
        </div>
      </section>
    </div>
  );
}
