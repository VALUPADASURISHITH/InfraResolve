import { apiGet, apiPost, clearCsrfToken, refreshCsrfToken } from './apiClient.js';

export function getCurrentUser() {
  return apiGet('/api/auth/me', { skipUnauthorizedHandler: true });
}

export async function loginUser({ email, password }) {
  const user = await apiPost(
    '/api/auth/login',
    { email, password },
    { skipUnauthorizedHandler: true },
  );
  await refreshCsrfToken();
  return user;
}

export function registerUser({ name, email, password, role }) {
  return apiPost(
    '/api/auth/register',
    { name, email, password, role },
    { skipUnauthorizedHandler: true },
  );
}

export async function logoutUser() {
  try {
    await apiPost('/api/auth/logout', undefined, { skipUnauthorizedHandler: true });
  } finally {
    clearCsrfToken();
    try {
      await refreshCsrfToken();
    } catch {
      // Ignore CSRF refresh errors during logout cleanup
    }
  }
}
