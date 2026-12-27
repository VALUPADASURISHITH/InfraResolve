import { Navigate, Outlet, useLocation } from 'react-router-dom';
import { LoadingSpinner } from './LoadingSpinner.jsx';
import { useAuth } from '../context/useAuth.js';
import { getDashboardPathForRole } from '../utils/roleConfig.js';

export function ProtectedRoute({ allowedRoles }) {
  const { user, isInitializing } = useAuth();
  const location = useLocation();

  if (isInitializing) {
    return (
      <div className="ir-route-loading">
        <LoadingSpinner label="Verifying session..." />
      </div>
    );
  }

  if (!user) {
    return <Navigate to="/login" replace state={{ from: location.pathname }} />;
  }

  if (allowedRoles && !allowedRoles.includes(user.role)) {
    return <Navigate to={getDashboardPathForRole(user.role)} replace />;
  }

  return <Outlet />;
}

export function PublicOnlyRoute() {
  const { user, isInitializing } = useAuth();

  if (isInitializing) {
    return (
      <div className="ir-route-loading">
        <LoadingSpinner label="Loading..." />
      </div>
    );
  }

  if (user) {
    return <Navigate to={getDashboardPathForRole(user.role)} replace />;
  }

  return <Outlet />;
}
