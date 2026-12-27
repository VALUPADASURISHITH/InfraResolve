export const ROLE_LABELS = {
  STUDENT: 'Student',
  STAFF: 'Staff',
  DEPARTMENT_OFFICIAL: 'Department Official',
  ADMIN: 'Administrator',
};

export function getRoleLabel(role) {
  return ROLE_LABELS[role] || role || 'User';
}

export function getDashboardPathForRole(role) {
  if (role === 'STUDENT' || role === 'STAFF') {
    return '/student/dashboard';
  }
  if (role === 'DEPARTMENT_OFFICIAL') {
    return '/department/dashboard';
  }
  if (role === 'ADMIN') {
    return '/admin/dashboard';
  }
  return '/login';
}

export function getNavItemsForRole(role) {
  if (role === 'STUDENT' || role === 'STAFF') {
    return [
      { to: '/student/dashboard', label: 'Dashboard', end: true },
      { to: '/student/report-issue', label: 'Report Issue', end: true },
      { to: '/student/my-complaints', label: 'My Complaints', end: true },
      { to: '/student/discover', label: 'Discover Issues', end: true },
      { to: '/student/voted-issues', label: 'Voted Issues', end: true },
    ];
  }
  if (role === 'DEPARTMENT_OFFICIAL') {
    return [
      { to: '/department/dashboard', label: 'Dashboard', end: true },
      { to: '/department/complaints', label: 'Assigned Complaints', end: true },
    ];
  }
  if (role === 'ADMIN') {
    return [
      { to: '/admin/dashboard', label: 'Dashboard', end: true },
      { to: '/admin/complaints', label: 'All Complaints', end: true },
      { to: '/admin/escalated-complaints', label: 'Escalated Complaints', end: true },
      { to: '/admin/users', label: 'User Management', end: true },
    ];
  }
  return [];
}

export function getUserInitials(name) {
  if (!name || typeof name !== 'string') {
    return 'U';
  }
  const parts = name.trim().split(/\s+/).filter(Boolean);
  if (parts.length === 0) {
    return 'U';
  }
  if (parts.length === 1) {
    return parts[0].slice(0, 2).toUpperCase();
  }
  return `${parts[0][0]}${parts[parts.length - 1][0]}`.toUpperCase();
}

export function getPageTitleForPath(pathname) {
  if (pathname === '/login') {
    return 'Sign In';
  }
  if (pathname === '/register') {
    return 'Create Account';
  }
  if (pathname.endsWith('/dashboard')) {
    return 'Dashboard';
  }
  if (pathname === '/student/report-issue') {
    return 'Report Issue';
  }
  if (pathname === '/student/my-complaints') {
    return 'My Complaints';
  }
  if (pathname === '/student/discover') {
    return 'Discover Issues';
  }
  if (pathname === '/student/voted-issues') {
    return 'Voted Issues';
  }
  if (pathname === '/department/complaints') {
    return 'Assigned Complaints';
  }
  if (pathname === '/admin/complaints') {
    return 'All Complaints';
  }
  if (pathname === '/admin/escalated-complaints') {
    return 'Escalated Complaints';
  }
  if (pathname === '/admin/users') {
    return 'User Management';
  }
  if (pathname === '/profile') {
    return 'My Profile';
  }
  if (pathname.includes('/complaints/')) {
    return 'Complaint Details';
  }
  if (pathname === '/') {
    return 'InfraResolve';
  }
  return 'Page Not Found';
}
