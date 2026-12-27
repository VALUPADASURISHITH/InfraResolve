import { NavLink } from 'react-router-dom';

const NAV_ITEMS = [
  { to: '/', label: 'Workspace Overview', end: true },
  { to: '/design-system', label: 'UI Design System', end: false },
];

export function Sidebar({ isOpen, onClose }) {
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
          <p className="ir-nav-section">Foundation</p>
          {NAV_ITEMS.map((item) => (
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
          ))}
        </nav>

        <div className="ir-sidebar-footer">
          <p className="ir-sidebar-meta">Phase 10A &middot; UI Foundation</p>
        </div>
      </aside>
    </>
  );
}
