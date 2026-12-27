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
