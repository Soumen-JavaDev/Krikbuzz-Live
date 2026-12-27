import type {
  ApiErrorPayload,
  AuthResponse,
  HealthResponse,
  LoginPayload,
  SignupPayload,
  User,
} from '../types/auth';
import type {
  AdminStatusResponse,
  AskResponse,
  BallsResponse,
  ChatMessage,
  InningsScorecard,
  InningsSummary,
  LeaderboardEntry,
  MatchSummary,
  PredictionRecord,
  PredictionRequest,
} from '../types/match';

const API_BASE_URL = (import.meta.env.VITE_API_BASE_URL as string | undefined) ?? '';

// In-memory JWT keeps auth working in strict Incognito / third-party-cookie-blocking
// browsers without ever persisting tokens to localStorage.
let authToken: string | null = null;

export function setAuthToken(token: string | null) {
  authToken = token;
}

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
  if (authToken && !headers.has('Authorization')) {
    headers.set('Authorization', `Bearer ${authToken}`);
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
  adminStatus(): Promise<AdminStatusResponse> {
    return request<AdminStatusResponse>('/api/admin/status');
  },

  async matches(): Promise<MatchSummary[]> {
    const data = await request<MatchSummary[] | { matches: MatchSummary[] }>('/api/matches');
    return Array.isArray(data) ? data : (data.matches ?? []);
  },
  match(matchId: string): Promise<MatchSummary> {
    return request<MatchSummary>(`/api/matches/${encodeURIComponent(matchId)}`);
  },
  matchBalls(matchId: string, since = 0): Promise<BallsResponse> {
    return request<BallsResponse>(
      `/api/matches/${encodeURIComponent(matchId)}/balls?since=${encodeURIComponent(String(since))}`
    );
  },
  scorecard(matchId: string): Promise<InningsScorecard> {
    return request<InningsScorecard>(`/api/matches/${encodeURIComponent(matchId)}/scorecard`);
  },
  summaries(matchId: string): Promise<InningsSummary[]> {
    return request<InningsSummary[]>(`/api/matches/${encodeURIComponent(matchId)}/summaries`);
  },
  submitPrediction(matchId: string, payload: PredictionRequest): Promise<PredictionRecord> {
    return request<PredictionRecord>(`/api/matches/${encodeURIComponent(matchId)}/predictions`, {
      method: 'POST',
      body: JSON.stringify(payload),
    });
  },
  myPredictions(matchId: string): Promise<PredictionRecord[]> {
    return request<PredictionRecord[]>(`/api/matches/${encodeURIComponent(matchId)}/predictions`);
  },
  async leaderboard(matchId: string): Promise<LeaderboardEntry[]> {
    const data = await request<LeaderboardEntry[] | { leaderboard: LeaderboardEntry[] }>(
      `/api/matches/${encodeURIComponent(matchId)}/leaderboard`
    );
    return Array.isArray(data) ? data : (data.leaderboard ?? []);
  },
  sendChat(matchId: string, text: string): Promise<ChatMessage> {
    return request<ChatMessage>(`/api/matches/${encodeURIComponent(matchId)}/chat`, {
      method: 'POST',
      body: JSON.stringify({ text }),
    });
  },
  chatMessages(matchId: string): Promise<ChatMessage[]> {
    return request<ChatMessage[]>(`/api/matches/${encodeURIComponent(matchId)}/chat`);
  },
  askMatch(matchId: string, question: string): Promise<AskResponse> {
    return request<AskResponse>(`/api/matches/${encodeURIComponent(matchId)}/ask`, {
      method: 'POST',
      body: JSON.stringify({ question }),
    });
  },
  simulateBall(matchId: string): Promise<unknown> {
    return request<unknown>(`/api/matches/${encodeURIComponent(matchId)}/simulate`, {
      method: 'POST',
    });
  },
};
