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
      { label: 'Report Issue', upcoming: true },
      { label: 'My Complaints', upcoming: true },
      { label: 'Discover Issues', upcoming: true },
      { label: 'Voted Issues', upcoming: true },
    ];
  }
  if (role === 'DEPARTMENT_OFFICIAL') {
    return [
      { to: '/department/dashboard', label: 'Dashboard', end: true },
      { label: 'Assigned Complaints', upcoming: true },
    ];
  }
  if (role === 'ADMIN') {
    return [
      { to: '/admin/dashboard', label: 'Dashboard', end: true },
      { label: 'All Complaints', upcoming: true },
      { label: 'Escalated Complaints', upcoming: true },
      { label: 'User Management', upcoming: true },
    ];
  }
  return [];
}
