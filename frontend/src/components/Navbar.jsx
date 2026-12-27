export function Navbar({ onMenuToggle }) {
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
        <span className="ir-session-pill">Session Auth Ready</span>
      </div>
    </header>
  );
}
