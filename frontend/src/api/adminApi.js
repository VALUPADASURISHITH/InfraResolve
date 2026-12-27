import { apiGet, apiPost, apiPut } from './apiClient.js';

export function getAdminComplaints({ status = '', categoryId = '', sort = 'newest' } = {}) {
  const params = new URLSearchParams();
  if (status) {
    params.set('status', status);
  }
  if (categoryId) {
    params.set('categoryId', String(categoryId));
  }
  if (sort) {
    params.set('sort', sort);
  }
  const qs = params.toString();
  return apiGet(`/api/admin/complaints${qs ? `?${qs}` : ''}`);
}

export function getEscalatedComplaints({ status = '', categoryId = '' } = {}) {
  const params = new URLSearchParams();
  if (status) {
    params.set('status', status);
  }
  if (categoryId) {
    params.set('categoryId', String(categoryId));
  }
  const qs = params.toString();
  return apiGet(`/api/admin/complaints/escalated${qs ? `?${qs}` : ''}`);
}

export function getAdminUsers() {
  return apiGet('/api/admin/users');
}

export function createAdminUser({ name, email, password, role, departmentId }) {
  return apiPost('/api/admin/users', {
    name,
    email,
    password,
    role,
    departmentId: role === 'DEPARTMENT_OFFICIAL' ? Number(departmentId) : null,
  });
}

export function updateAdminUserActive(id, active) {
  return apiPut(`/api/admin/users/${encodeURIComponent(id)}/active`, { active });
}

export function getAdminDepartments() {
  return apiGet('/api/admin/departments');
}
