import { useEffect, useRef, useState } from 'react';
import { useLocation, useNavigate } from 'react-router-dom';
import { useAuth } from '../context/useAuth.js';
import { getPageTitleForPath, getUserInitials } from '../utils/roleConfig.js';

export function Navbar({ isSidebarOpen, menuButtonRef, onMenuToggle, onBrandNavigate }) {
  const { user, logout } = useAuth();
  const { pathname } = useLocation();
  const navigate = useNavigate();

  const [menuPath, setMenuPath] = useState(null);
  const [loggingOut, setLoggingOut] = useState(false);

  const menuOpen = menuPath === pathname;

  const dropdownRef = useRef(null);
  const avatarBtnRef = useRef(null);
  const menuListRef = useRef(null);

  const currentPageTitle = getPageTitleForPath(pathname);
  const initials = getUserInitials(user?.name);

  useEffect(() => {
    if (!menuOpen) {
      return undefined;
    }

    function handleOutsideClick(event) {
      if (dropdownRef.current && !dropdownRef.current.contains(event.target)) {
        setMenuPath(null);
      }
    }

    function handleKeyDown(event) {
      if (event.key === 'Escape') {
        setMenuPath(null);
        avatarBtnRef.current?.focus();
      } else if (event.key === 'ArrowDown' || event.key === 'ArrowUp') {
        const items = menuListRef.current?.querySelectorAll('[role="menuitem"]');
        if (!items || items.length === 0) {
          return;
        }
        event.preventDefault();
        const currentIndex = Array.from(items).indexOf(document.activeElement);
        const nextIndex =
          event.key === 'ArrowDown'
            ? (currentIndex + 1) % items.length
            : (currentIndex - 1 + items.length) % items.length;
        items[nextIndex].focus();
      }
    }

    document.addEventListener('mousedown', handleOutsideClick);
    window.addEventListener('keydown', handleKeyDown);
    return () => {
      document.removeEventListener('mousedown', handleOutsideClick);
      window.removeEventListener('keydown', handleKeyDown);
    };
  }, [menuOpen]);

  function handleNavigateProfile() {
    setMenuPath(null);
    if (onBrandNavigate) {
      onBrandNavigate();
    }
    navigate('/profile');
  }

  async function handleLogout() {
    if (loggingOut) {
      return;
    }
    setLoggingOut(true);
    try {
      await logout();
      setMenuPath(null);
      navigate('/login', { replace: true });
    } finally {
      setLoggingOut(false);
    }
  }

  return (
    <header className="ir-navbar">
      <div className="ir-navbar-left">
        <button
          ref={menuButtonRef}
          type="button"
          className="ir-menu-btn"
          onClick={onMenuToggle}
          aria-expanded={Boolean(isSidebarOpen)}
          aria-controls="ir-primary-sidebar"
          aria-label="Open navigation menu"
        >
          &#9776;
        </button>
        <p className="ir-navbar-page-title">{currentPageTitle}</p>
      </div>

      <div className="ir-navbar-right">
        {user && (
          <div className="ir-navbar-menu-wrap" ref={dropdownRef}>
            <button
              ref={avatarBtnRef}
              type="button"
              className="ir-navbar-avatar-btn"
              onClick={() => setMenuPath((prev) => (prev === pathname ? null : pathname))}
              aria-haspopup="menu"
              aria-expanded={menuOpen}
              aria-label={`Account menu for ${user.name}`}
            >
              <span className="ir-avatar ir-avatar-navbar" aria-hidden="true">
                {initials}
              </span>
            </button>

            {menuOpen && (
              <div
                ref={menuListRef}
                className="ir-navbar-dropdown"
                role="menu"
                aria-label="Account actions"
              >
                <button
                  type="button"
                  role="menuitem"
                  className="ir-dropdown-item"
                  onClick={handleNavigateProfile}
                >
                  My Profile
                </button>
                <button
                  type="button"
                  role="menuitem"
                  className="ir-dropdown-item ir-dropdown-item-danger"
                  onClick={handleLogout}
                  disabled={loggingOut}
                >
                  {loggingOut ? 'Logging out...' : 'Logout'}
                </button>
              </div>
            )}
          </div>
        )}
      </div>
    </header>
  );
}
