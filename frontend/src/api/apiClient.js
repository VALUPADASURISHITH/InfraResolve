export class ApiError extends Error {
  constructor(status, message, errors = null) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
    this.errors = errors;
  }
}

let cachedCsrfToken = null;
let cachedCsrfHeader = 'X-CSRF-TOKEN';
let unauthorizedHandler = null;

export function setUnauthorizedHandler(handler) {
  unauthorizedHandler = handler;
}

export async function fetchCsrfToken() {
  const response = await fetch('/api/auth/csrf', {
    method: 'GET',
    credentials: 'include',
  });

  if (!response.ok) {
    throw new ApiError(response.status, 'Unable to initialize CSRF protection');
  }

  const data = await response.json();
  cachedCsrfToken = data.token;
  cachedCsrfHeader = data.headerName || 'X-CSRF-TOKEN';
  return { token: cachedCsrfToken, headerName: cachedCsrfHeader };
}

export async function refreshCsrfToken() {
  cachedCsrfToken = null;
  return fetchCsrfToken();
}

export function clearCsrfToken() {
  cachedCsrfToken = null;
}

export async function apiRequest(path, options = {}) {
  const method = (options.method || 'GET').toUpperCase();
  const headers = new Headers(options.headers || {});
  const needsCsrf = method === 'POST' || method === 'PUT' || method === 'DELETE' || method === 'PATCH';

  if (needsCsrf) {
    if (!cachedCsrfToken) {
      await fetchCsrfToken();
    }
    headers.set(cachedCsrfHeader, cachedCsrfToken);
  }

  let body = options.body;
  const isFormData = typeof FormData !== 'undefined' && body instanceof FormData;

  if (body !== undefined && body !== null && !isFormData && typeof body !== 'string') {
    if (!headers.has('Content-Type')) {
      headers.set('Content-Type', 'application/json');
    }
    body = JSON.stringify(body);
  }

  const response = await fetch(path, {
    method,
    headers,
    body,
    credentials: 'include',
  });

  if (response.status === 204) {
    return null;
  }

  const contentType = response.headers.get('content-type') || '';
  const isJson = contentType.includes('application/json');
  const payload = isJson ? await response.json() : await response.text();

  if (!response.ok) {
    if (response.status === 401 && unauthorizedHandler && !options.skipUnauthorizedHandler) {
      unauthorizedHandler();
    }
    const message =
      (isJson && payload && payload.message) ||
      `Request failed with status ${response.status}`;
    const errors = isJson && payload ? payload.errors || null : null;
    throw new ApiError(response.status, message, errors);
  }

  return payload;
}

export function apiGet(path, options = {}) {
  return apiRequest(path, { ...options, method: 'GET' });
}

export function apiPost(path, body, options = {}) {
  return apiRequest(path, { ...options, method: 'POST', body });
}

export function apiPut(path, body, options = {}) {
  return apiRequest(path, { ...options, method: 'PUT', body });
}

export function apiDelete(path, options = {}) {
  return apiRequest(path, { ...options, method: 'DELETE' });
}
