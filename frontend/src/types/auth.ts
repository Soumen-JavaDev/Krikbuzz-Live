export type UserRole = 'FAN' | 'ADMIN';

export interface User {
  id: string;
  name: string;
  email: string;
  role: UserRole;
}

export interface AuthResponse {
  token: string;
  user: User;
}

export interface LoginPayload {
  email: string;
  password: string;
}

export interface SignupPayload {
  name: string;
  email: string;
  password: string;
}

export interface HealthResponse {
  status: string;
}

export interface ApiErrorPayload {
  status: number;
  error: string;
  message: string;
  timestamp?: string;
  fieldErrors?: Record<string, string> | null;
}
