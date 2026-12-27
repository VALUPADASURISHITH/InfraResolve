import { useRef, useState } from 'react';
import { Outlet } from 'react-router-dom';
import { Navbar } from '../components/Navbar.jsx';
import { Sidebar } from '../components/Sidebar.jsx';

export function DashboardLayout() {
  const [sidebarOpen, setSidebarOpen] = useState(false);
  const menuButtonRef = useRef(null);

  function handleCloseSidebar(restoreFocus = false) {
    setSidebarOpen(false);
    if (restoreFocus && menuButtonRef.current) {
      menuButtonRef.current.focus();
    }
  }

  return (
    <div className="ir-shell">
      <Sidebar
        isOpen={sidebarOpen}
        onClose={handleCloseSidebar}
      />
      <div className="ir-main-column">
        <Navbar
          isSidebarOpen={sidebarOpen}
          menuButtonRef={menuButtonRef}
          onMenuToggle={() => setSidebarOpen((prev) => !prev)}
          onBrandNavigate={() => setSidebarOpen(false)}
        />
        <main className="ir-content">
          <div className="ir-content-inner">
            <Outlet />
          </div>
        </main>
      </div>
    </div>
  );
}
