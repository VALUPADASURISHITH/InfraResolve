import { apiGet, apiPut } from './apiClient.js';

export function getDepartmentComplaints({ status = '', sort = 'newest' } = {}) {
  const params = new URLSearchParams();
  if (status) {
    params.set('status', status);
  }
  if (sort) {
    params.set('sort', sort);
  }
  const queryString = params.toString();
  return apiGet(`/api/department/complaints${queryString ? `?${queryString}` : ''}`);
}

export function acknowledgeComplaint(id) {
  return apiPut(`/api/department/complaints/${encodeURIComponent(id)}/acknowledge`);
}

export function updateExpectedResolution(id, expectedResolutionAt) {
  return apiPut(
    `/api/department/complaints/${encodeURIComponent(id)}/expected-resolution`,
    { expectedResolutionAt },
  );
}

export function resolveComplaint(id, formData) {
  return apiPut(`/api/department/complaints/${encodeURIComponent(id)}/resolve`, formData);
}
