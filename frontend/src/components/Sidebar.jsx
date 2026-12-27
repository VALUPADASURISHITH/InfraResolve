import { useEffect, useRef } from 'react';
import { Link, NavLink } from 'react-router-dom';
import { useAuth } from '../context/useAuth.js';
import {
  getDashboardPathForRole,
  getNavItemsForRole,
  getRoleLabel,
  getUserInitials,
} from '../utils/roleConfig.js';

function NavIcon({ to }) {
  const props = {
    viewBox: '0 0 24 24',
    fill: 'none',
    stroke: 'currentColor',
    strokeWidth: '1.8',
    strokeLinecap: 'round',
    strokeLinejoin: 'round',
    className: 'ir-nav-icon',
    'aria-hidden': true,
  };

  if (to.endsWith('/dashboard')) {
    return (
      <svg {...props}>
        <rect x="3" y="3" width="7" height="7" rx="1.5" />
        <rect x="14" y="3" width="7" height="7" rx="1.5" />
        <rect x="3" y="14" width="7" height="7" rx="1.5" />
        <rect x="14" y="14" width="7" height="7" rx="1.5" />
      </svg>
    );
  }
  if (to.includes('report-issue')) {
    return (
      <svg {...props}>
        <circle cx="12" cy="12" r="9" />
        <path d="M12 8v8" />
        <path d="M8 12h8" />
      </svg>
    );
  }
  if (to.includes('discover')) {
    return (
      <svg {...props}>
        <circle cx="11" cy="11" r="7" />
        <path d="m20 20-3.5-3.5" />
      </svg>
    );
  }
  if (to.includes('voted-issues')) {
    return (
      <svg {...props}>
        <path d="M12 19V5" />
        <path d="m5 12 7-7 7 7" />
      </svg>
    );
  }
  if (to.includes('escalated')) {
    return (
      <svg {...props}>
        <path d="m12 3 9 16H3L12 3Z" />
        <path d="M12 9v4" />
        <path d="M12 16h.01" />
      </svg>
    );
  }
  if (to.includes('users')) {
    return (
      <svg {...props}>
        <path d="M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2" />
        <circle cx="9" cy="7" r="4" />
        <path d="M22 21v-2a4 4 0 0 0-3-3.87" />
        <path d="M16 3.13a4 4 0 0 1 0 7.75" />
      </svg>
    );
  }
  return (
    <svg {...props}>
      <rect x="4" y="4" width="16" height="16" rx="2" />
      <path d="M8 9h8" />
      <path d="M8 13h8" />
      <path d="M8 17h5" />
    </svg>
  );
}

export function Sidebar({ isOpen, onClose }) {
  const { user } = useAuth();
  const navItems = getNavItemsForRole(user?.role);
  const dashboardPath = user ? getDashboardPathForRole(user.role) : '/';
  const initials = getUserInitials(user?.name);
  const closeButtonRef = useRef(null);

  useEffect(() => {
    if (!isOpen) {
      return undefined;
    }

    if (closeButtonRef.current) {
      closeButtonRef.current.focus();
    }

    function handleKeyDown(event) {
      if (event.key === 'Escape') {
        onClose(true);
      }
    }

    window.addEventListener('keydown', handleKeyDown);
    return () => {
      window.removeEventListener('keydown', handleKeyDown);
    };
  }, [isOpen, onClose]);

  return (
    <>
      {isOpen && (
        <div
          className="ir-sidebar-backdrop"
          onClick={() => onClose(true)}
          aria-hidden="true"
        />
      )}
      <aside
        id="ir-primary-sidebar"
        className={`ir-sidebar ${isOpen ? 'ir-sidebar-open' : ''}`.trim()}
        aria-label="Primary navigation"
      >
        <div className="ir-sidebar-brand">
          <Link
            to={dashboardPath}
            onClick={() => onClose(false)}
            className="ir-brand-link"
            aria-label="InfraResolve home dashboard"
          >
            <div className="ir-brand-mark" aria-hidden="true">IR</div>
            <div>
              <p className="ir-brand-name">InfraResolve</p>
              <p className="ir-brand-tag">Issue Management</p>
            </div>
          </Link>
          <button
            ref={closeButtonRef}
            type="button"
            className="ir-sidebar-close"
            onClick={() => onClose(true)}
            aria-label="Close navigation menu"
          >
            &times;
          </button>
        </div>

        <nav className="ir-nav">
          <p className="ir-nav-section">Workspace</p>
          {navItems.map((item) =>
            item.upcoming ? (
              <div
                key={item.label}
                className="ir-nav-upcoming"
                aria-disabled="true"
              >
                <span>{item.label}</span>
                <span className="ir-soon-pill">Upcoming</span>
              </div>
            ) : (
              <NavLink
                key={item.to}
                to={item.to}
                end={item.end}
                onClick={() => onClose(false)}
                className={({ isActive }) =>
                  `ir-nav-link ${isActive ? 'ir-nav-link-active' : ''}`.trim()
                }
              >
                <NavIcon to={item.to} />
                <span>{item.label}</span>
              </NavLink>
            ),
          )}
        </nav>

        <div className="ir-sidebar-footer">
          {user ? (
            <NavLink
              to="/profile"
              end
              onClick={() => onClose(false)}
              className={({ isActive }) =>
                `ir-sidebar-profile ${isActive ? 'ir-sidebar-profile-active' : ''}`.trim()
              }
              aria-label={`View profile for ${user.name}`}
            >
              <div className="ir-avatar" aria-hidden="true">
                {initials}
              </div>
              <div className="ir-sidebar-profile-text">
                <p className="ir-sidebar-profile-name">{user.name}</p>
                <p className="ir-sidebar-profile-role">{getRoleLabel(user.role)}</p>
              </div>
              <span className="ir-sidebar-chevron" aria-hidden="true">&rsaquo;</span>
            </NavLink>
          ) : (
            <p className="ir-sidebar-meta">Not signed in</p>
          )}
        </div>
      </aside>
    </>
  );
}
