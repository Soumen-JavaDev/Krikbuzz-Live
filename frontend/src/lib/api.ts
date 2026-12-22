import type {
  ApiErrorPayload,
  AuthResponse,
  HealthResponse,
  LoginPayload,
  SignupPayload,
  User,
} from '../types/auth';

const API_BASE_URL = (import.meta.env.VITE_API_BASE_URL as string | undefined) ?? '';

export class ApiError extends Error {
  readonly status: number;
  readonly fieldErrors: Record<string, string> | null;

  constructor(status: number, message: string, fieldErrors: Record<string, string> | null = null) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
    this.fieldErrors = fieldErrors;
  }
}

async function request<T>(path: string, init: RequestInit = {}): Promise<T> {
  const headers = new Headers(init.headers);
  if (init.body && !headers.has('Content-Type')) {
    headers.set('Content-Type', 'application/json');
  }
  headers.set('Accept', 'application/json');

  const response = await fetch(`${API_BASE_URL}${path}`, {
    ...init,
    headers,
    // Sends and accepts the HttpOnly JWT cookie automatically without touching localStorage.
    credentials: 'include',
  });

  if (!response.ok) {
    let message = `Request failed (${response.status})`;
    let fieldErrors: Record<string, string> | null = null;
    try {
      const data = (await response.json()) as Partial<ApiErrorPayload>;
      if (data.message) message = data.message;
      if (data.fieldErrors) fieldErrors = data.fieldErrors;
    } catch {
      // Response body was not JSON; keep default message.
    }
    throw new ApiError(response.status, message, fieldErrors);
  }

  return (await response.json()) as T;
}

export const api = {
  health(): Promise<HealthResponse> {
    return request<HealthResponse>('/api/health');
  },
  signup(payload: SignupPayload): Promise<AuthResponse> {
    return request<AuthResponse>('/api/auth/signup', {
      method: 'POST',
      body: JSON.stringify(payload),
    });
  },
  login(payload: LoginPayload): Promise<AuthResponse> {
    return request<AuthResponse>('/api/auth/login', {
      method: 'POST',
      body: JSON.stringify(payload),
    });
  },
  logout(): Promise<{ status: string }> {
    return request<{ status: string }>('/api/auth/logout', {
      method: 'POST',
    });
  },
  me(): Promise<User> {
    return request<User>('/api/auth/me');
  },
};
