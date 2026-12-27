import { NavLink } from 'react-router-dom';
import { useAuth } from '../context/useAuth.js';
import { getNavItemsForRole, getRoleLabel } from '../utils/roleConfig.js';

export function Sidebar({ isOpen, onClose }) {
  const { user } = useAuth();
  const navItems = getNavItemsForRole(user?.role);

  return (
    <>
      {isOpen && (
        <div
          className="ir-sidebar-backdrop"
          onClick={onClose}
          aria-hidden="true"
        />
      )}
      <aside
        className={`ir-sidebar ${isOpen ? 'ir-sidebar-open' : ''}`.trim()}
        aria-label="Primary navigation"
      >
        <div className="ir-sidebar-brand">
          <div className="ir-brand-mark" aria-hidden="true">IR</div>
          <div>
            <p className="ir-brand-name">InfraResolve</p>
            <p className="ir-brand-tag">Issue Management</p>
          </div>
          <button
            type="button"
            className="ir-sidebar-close"
            onClick={onClose}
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
                onClick={onClose}
                className={({ isActive }) =>
                  `ir-nav-link ${isActive ? 'ir-nav-link-active' : ''}`.trim()
                }
              >
                {item.label}
              </NavLink>
            ),
          )}

          {import.meta.env.DEV && (
            <>
              <p className="ir-nav-section" style={{ marginTop: '16px' }}>
                Developer Tools
              </p>
              <NavLink
                to="/_dev/foundation"
                onClick={onClose}
                className={({ isActive }) =>
                  `ir-nav-link ${isActive ? 'ir-nav-link-active' : ''}`.trim()
                }
              >
                Foundation Overview
              </NavLink>
              <NavLink
                to="/_dev/design-system"
                onClick={onClose}
                className={({ isActive }) =>
                  `ir-nav-link ${isActive ? 'ir-nav-link-active' : ''}`.trim()
                }
              >
                UI Design System
              </NavLink>
            </>
          )}
        </nav>

        <div className="ir-sidebar-footer">
          <p className="ir-sidebar-meta">
            {user ? getRoleLabel(user.role) : 'Not signed in'}
          </p>
        </div>
      </aside>
    </>
  );
}
