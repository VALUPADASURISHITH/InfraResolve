import { apiDelete, apiGet, apiPost, apiPut } from './apiClient.js';

export function getCategories() {
  return apiGet('/api/categories');
}

export function createComplaint(formData) {
  return apiPost('/api/complaints', formData);
}

export function getMyComplaints(status = '') {
  const query = status ? `?status=${encodeURIComponent(status)}` : '';
  return apiGet(`/api/complaints/my${query}`);
}

export function getComplaintById(id) {
  return apiGet(`/api/complaints/${encodeURIComponent(id)}`);
}

export function discoverComplaints({ keyword = '', location = '', categoryId = '' } = {}) {
  const params = new URLSearchParams();
  if (keyword && keyword.trim()) {
    params.set('keyword', keyword.trim());
  }
  if (location && location.trim()) {
    params.set('location', location.trim());
  }
  if (categoryId) {
    params.set('categoryId', String(categoryId));
  }
  const queryString = params.toString();
  return apiGet(`/api/complaints/discover${queryString ? `?${queryString}` : ''}`);
}

export function castVote(complaintId) {
  return apiPost(`/api/complaints/${encodeURIComponent(complaintId)}/votes`);
}

export function removeVote(complaintId) {
  return apiDelete(`/api/complaints/${encodeURIComponent(complaintId)}/votes`);
}

export function getVotedComplaints() {
  return apiGet('/api/complaints/voted');
}

export function getComplaintHistory(id) {
  return apiGet(`/api/complaints/${encodeURIComponent(id)}/history`);
}

export function confirmComplaintResolution(id, expectedResolvedAt) {
  return apiPut(`/api/complaints/${encodeURIComponent(id)}/confirm`, {
    expectedResolvedAt,
  });
}

export function reopenComplaint(id, reason, expectedResolvedAt) {
  return apiPut(`/api/complaints/${encodeURIComponent(id)}/reopen`, {
    reason,
    expectedResolvedAt,
  });
}
