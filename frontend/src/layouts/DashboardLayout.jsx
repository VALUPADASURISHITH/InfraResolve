import { useState } from 'react';
import { Outlet } from 'react-router-dom';
import { Navbar } from '../components/Navbar.jsx';
import { Sidebar } from '../components/Sidebar.jsx';

export function DashboardLayout() {
  const [sidebarOpen, setSidebarOpen] = useState(false);

  return (
    <div className="ir-shell">
      <Sidebar
        isOpen={sidebarOpen}
        onClose={() => setSidebarOpen(false)}
      />
      <div className="ir-main-column">
        <Navbar onMenuToggle={() => setSidebarOpen((prev) => !prev)} />
        <main className="ir-content">
          <div className="ir-content-inner">
            <Outlet />
          </div>
        </main>
      </div>
    </div>
  );
}
