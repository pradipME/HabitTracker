import type { ApiErrorPayload } from '@/types';
import { tokenStore, UNAUTHORIZED_EVENT } from './tokenStore';

// Vite proxies /api to the Spring Boot backend in development.
const API_BASE_URL = '/api';

export class ApiRequestError extends Error {
  readonly status: number;
  readonly fieldErrors: Record<string, string>;
  readonly detail?: string;

  constructor(
    message: string,
    status: number,
    fieldErrors: Record<string, string> = {},
    detail?: string,
  ) {
    super(message);
    this.name = 'ApiRequestError';
    this.status = status;
    this.fieldErrors = fieldErrors;
    this.detail = detail;
  }
}

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null;
}

function parseErrorPayload(payload: unknown, fallbackStatus: number): ApiErrorPayload {
  if (!isRecord(payload)) {
    return { status: fallbackStatus };
  }

  const fieldErrors: Record<string, string> = {};
  if (isRecord(payload.fieldErrors)) {
    for (const [key, value] of Object.entries(payload.fieldErrors)) {
      if (typeof value === 'string') {
        fieldErrors[key] = value;
      }
    }
  }

  return {
    status: typeof payload.status === 'number' ? payload.status : fallbackStatus,
    message: typeof payload.message === 'string' ? payload.message : undefined,
    detail: typeof payload.detail === 'string' ? payload.detail : undefined,
    path: typeof payload.path === 'string' ? payload.path : undefined,
    fieldErrors,
  };
}

function buildHeaders(init: RequestInit): Headers {
  const headers = new Headers(init.headers);
  // Let the browser set the multipart boundary for uploads.
  if (!(init.body instanceof FormData) && !headers.has('Content-Type')) {
    headers.set('Content-Type', 'application/json');
  }

  const token = tokenStore.getAccessToken();
  if (token && !headers.has('Authorization')) {
    headers.set('Authorization', `Bearer ${token}`);
  }
  return headers;
}

function handleFailure(response: Response, payload: unknown): never {
  const parsed = parseErrorPayload(payload, response.status);

  // A 401 while holding a token means it expired or was rejected.
  if (response.status === 401 && tokenStore.getAccessToken()) {
    tokenStore.clear();
    window.dispatchEvent(new CustomEvent(UNAUTHORIZED_EVENT));
  }

  throw new ApiRequestError(
    parsed.message ?? 'Something went wrong. Please try again.',
    parsed.status ?? response.status,
    parsed.fieldErrors,
    parsed.detail,
  );
}

async function send(path: string, init: RequestInit): Promise<Response> {
  try {
    return await fetch(`${API_BASE_URL}${path}`, {
      ...init,
      headers: buildHeaders(init),
    });
  } catch {
    throw new ApiRequestError('Unable to reach the server. Please try again.', 0);
  }
}

/** Central HTTP helper: bearer token injection and structured API errors. */
export async function apiRequest<T>(path: string, init: RequestInit = {}): Promise<T> {
  const response = await send(path, init);
  if (response.status === 204) {
    return undefined as T;
  }

  const payload: unknown = await response.json().catch(() => null);
  if (!response.ok) {
    handleFailure(response, payload);
  }
  return payload as T;
}

/** Fetches binary resources (such as the current user's avatar) with the bearer token. */
export async function apiRequestBlob(path: string): Promise<Blob> {
  const response = await send(path, { method: 'GET' });
  if (!response.ok) {
    const payload: unknown = await response.json().catch(() => null);
    handleFailure(response, payload);
  }
  return response.blob();
}
