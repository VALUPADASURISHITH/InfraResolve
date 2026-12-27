import { useEffect } from 'react';
import { BrowserRouter, Navigate, Route, Routes, useLocation } from 'react-router-dom';
import { LoadingSpinner } from './components/LoadingSpinner.jsx';
import { ProtectedRoute, PublicOnlyRoute } from './components/RouteGuards.jsx';
import { AuthProvider } from './context/AuthContext.jsx';
import { useAuth } from './context/useAuth.js';
import { DashboardLayout } from './layouts/DashboardLayout.jsx';
import { AdminComplaintDetailPage } from './pages/AdminComplaintDetailPage.jsx';
import { AdminComplaintsPage } from './pages/AdminComplaintsPage.jsx';
import { AdminDashboardPage } from './pages/AdminDashboardPage.jsx';
import { AdminEscalatedComplaintsPage } from './pages/AdminEscalatedComplaintsPage.jsx';
import { AdminUsersPage } from './pages/AdminUsersPage.jsx';
import { AssignedComplaintsPage } from './pages/AssignedComplaintsPage.jsx';
import { DepartmentComplaintDetailPage } from './pages/DepartmentComplaintDetailPage.jsx';
import { DepartmentDashboardPage } from './pages/DepartmentDashboardPage.jsx';
import { DiscoverIssuesPage } from './pages/DiscoverIssuesPage.jsx';
import { LoginPage } from './pages/LoginPage.jsx';
import { MyComplaintsPage } from './pages/MyComplaintsPage.jsx';
import { NotFoundPage } from './pages/NotFoundPage.jsx';
import { ProfilePage } from './pages/ProfilePage.jsx';
import { RegisterPage } from './pages/RegisterPage.jsx';
import { ReportIssuePage } from './pages/ReportIssuePage.jsx';
import { StudentComplaintDetailPage } from './pages/StudentComplaintDetailPage.jsx';
import { StudentDashboardPage } from './pages/StudentDashboardPage.jsx';
import { VotedIssuesPage } from './pages/VotedIssuesPage.jsx';
import { getDashboardPathForRole, getPageTitleForPath } from './utils/roleConfig.js';

function RouteTitleSync() {
  const { pathname } = useLocation();

  useEffect(() => {
    const label = getPageTitleForPath(pathname);
    document.title = label === 'InfraResolve' ? 'InfraResolve' : `${label} | InfraResolve`;
  }, [pathname]);

  return null;
}

function HomeRedirect() {
  const { user, isInitializing } = useAuth();
  if (isInitializing) {
    return (
      <div className="ir-route-loading">
        <LoadingSpinner label="Verifying session..." />
      </div>
    );
  }
  if (!user) {
    return <Navigate to="/login" replace />;
  }
  return <Navigate to={getDashboardPathForRole(user.role)} replace />;
}

function App() {
  return (
    <AuthProvider>
      <BrowserRouter>
        <RouteTitleSync />
        <Routes>
          <Route path="/" element={<HomeRedirect />} />

          <Route element={<PublicOnlyRoute />}>
            <Route path="/login" element={<LoginPage />} />
            <Route path="/register" element={<RegisterPage />} />
          </Route>

          <Route element={<ProtectedRoute allowedRoles={['STUDENT', 'STAFF']} />}>
            <Route element={<DashboardLayout />}>
              <Route path="/student/dashboard" element={<StudentDashboardPage />} />
              <Route path="/student/report-issue" element={<ReportIssuePage />} />
              <Route path="/student/my-complaints" element={<MyComplaintsPage />} />
              <Route path="/student/complaints/:id" element={<StudentComplaintDetailPage />} />
              <Route path="/student/discover" element={<DiscoverIssuesPage />} />
              <Route path="/student/voted-issues" element={<VotedIssuesPage />} />
            </Route>
          </Route>

          <Route element={<ProtectedRoute allowedRoles={['DEPARTMENT_OFFICIAL']} />}>
            <Route element={<DashboardLayout />}>
              <Route path="/department/dashboard" element={<DepartmentDashboardPage />} />
              <Route path="/department/complaints" element={<AssignedComplaintsPage />} />
              <Route path="/department/complaints/:id" element={<DepartmentComplaintDetailPage />} />
            </Route>
          </Route>

          <Route element={<ProtectedRoute allowedRoles={['ADMIN']} />}>
            <Route element={<DashboardLayout />}>
              <Route path="/admin/dashboard" element={<AdminDashboardPage />} />
              <Route path="/admin/complaints" element={<AdminComplaintsPage />} />
              <Route path="/admin/complaints/:id" element={<AdminComplaintDetailPage />} />
              <Route path="/admin/escalated-complaints" element={<AdminEscalatedComplaintsPage />} />
              <Route path="/admin/users" element={<AdminUsersPage />} />
            </Route>
          </Route>

          <Route
            element={
              <ProtectedRoute
                allowedRoles={['STUDENT', 'STAFF', 'DEPARTMENT_OFFICIAL', 'ADMIN']}
              />
            }
          >
            <Route element={<DashboardLayout />}>
              <Route path="/profile" element={<ProfilePage />} />
            </Route>
          </Route>

          <Route path="*" element={<NotFoundPage />} />
        </Routes>
      </BrowserRouter>
    </AuthProvider>
  );
}

export default App;
