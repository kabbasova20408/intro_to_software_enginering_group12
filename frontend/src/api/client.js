import { API_BASE, API_PREFIX } from '../config';
import { SESSION_EXPIRED_EVENT, clearSession, loadSession } from './session';

export class ApiError extends Error {
  constructor(status, code, message, details = []) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
    this.code = code;
    this.details = details;
  }
}

function buildUrl(path, params) {
  const query = new URLSearchParams();
  Object.entries(params ?? {}).forEach(([key, value]) => {
    if (value !== undefined && value !== null && String(value).trim() !== '') {
      query.set(key, String(value).trim());
    }
  });
  const text = query.toString();
  return `${API_BASE}${API_PREFIX}${path}${text ? `?${text}` : ''}`;
}

export async function request(path, options = {}) {
  const { method = 'GET', params, body, auth = false, signal } = options;
  const headers = { Accept: 'application/json' };

  if (body !== undefined) {
    headers['Content-Type'] = 'application/json';
  }

  if (auth) {
    const session = loadSession();
    if (session) {
      headers.Authorization = `Bearer ${session.token}`;
    }
  }

  let response;
  try {
    response = await fetch(buildUrl(path, params), {
      method,
      headers,
      signal,
      body: body === undefined ? undefined : JSON.stringify(body)
    });
  } catch (error) {
    if (error.name === 'AbortError') throw error;
    throw new ApiError(
      0,
      'NETWORK_ERROR',
      'Cannot reach the CineMatch server. Please make sure the backend is running.'
    );
  }

  const payload = await response.json().catch(() => null);

  if (!response.ok || !payload || payload.success === false) {
    if (response.status === 401 && headers.Authorization) {
      clearSession();
      window.dispatchEvent(new Event(SESSION_EXPIRED_EVENT));
    }
    const error = payload?.error;
    throw new ApiError(
      response.status,
      error?.code ?? 'UNKNOWN_ERROR',
      error?.message ?? 'Something went wrong. Please try again.',
      error?.details ?? []
    );
  }

  return payload;
}
