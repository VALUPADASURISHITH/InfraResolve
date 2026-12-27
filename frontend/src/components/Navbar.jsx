import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { Button } from './Button.jsx';
import { useAuth } from '../context/useAuth.js';
import { getRoleLabel } from '../utils/roleConfig.js';

export function Navbar({ onMenuToggle }) {
  const { user, logout } = useAuth();
  const navigate = useNavigate();
  const [loggingOut, setLoggingOut] = useState(false);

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
    <header className="ir-navbar">
      <div className="ir-navbar-left">
        <button
          type="button"
          className="ir-menu-btn"
          onClick={onMenuToggle}
          aria-label="Open navigation menu"
        >
          &#9776;
        </button>
        <div className="ir-navbar-title-group">
          <span className="ir-navbar-brand">InfraResolve</span>
          <span className="ir-navbar-context">
            Infrastructure Issue Tracking &amp; Resolution
          </span>
        </div>
      </div>

      <div className="ir-navbar-right">
        {user && (
          <>
            <div className="ir-user-meta">
              <span className="ir-user-name">{user.name}</span>
              <span className="ir-user-role">
                {getRoleLabel(user.role)}
                {user.departmentName ? ` · ${user.departmentName}` : ''}
              </span>
            </div>
            <Button
              variant="secondary"
              size="sm"
              onClick={handleLogout}
              loading={loggingOut}
            >
              Logout
            </Button>
          </>
        )}
      </div>
    </header>
  );
}
