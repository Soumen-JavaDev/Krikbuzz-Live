export type MatchStatus = 'UPCOMING' | 'LIVE' | 'COMPLETED';

export type ExtraType = 'NONE' | 'WIDE' | 'NO_BALL' | 'BYE' | 'LEG_BYE';

export interface MatchSummary {
  id: string;
  name: string;
  teamA?: string;
  teamB?: string;
  status: MatchStatus;
  currentInnings: number;
  totalRuns: number;
  totalWickets: number;
  legalBalls: number;
  createdAt?: string;
}

export interface BallEvent {
  type?: 'ball' | 'commentary' | 'chat';
  seq: number;
  innings: number;
  overNumber: number;
  ballNumber: number;
  runs: number;
  extras: number;
  extraType?: ExtraType;
  totalRuns: number;
  wicket: boolean;
  dismissalType?: string | null;
  commentary?: string | null;
  createdAt?: string;
}

export interface BallsResponse {
  balls: BallEvent[];
}

export type PredictionBucket = '0-5' | '6-10' | '11+';

export interface PredictionRequest {
  innings: number;
  over: number;
  bucket: PredictionBucket;
}

export interface PredictionRecord {
  id?: string;
  innings: number;
  overNumber?: number;
  over?: number;
  bucket: PredictionBucket;
  points?: number | null;
  status?: 'PENDING' | 'SCORED' | 'LOCKED';
  createdAt?: string;
}

export interface LeaderboardEntry {
  rank: number;
  userId?: string;
  name: string;
  points: number;
  correctPredictions: number;
  totalPredictions: number;
}

export interface ChatMessage {
  id: string;
  userId?: string;
  userName?: string;
  senderName?: string;
  text: string;
  createdAt: string;
  moderationStatus?: string;
}

export interface AskResponse {
  answer: string;
}

export interface AdminStatusResponse {
  status: string;
  role: string;
  email: string;
  timestamp: string;
}

export type ConnectionState = 'connecting' | 'live' | 'reconnecting' | 'unavailable' | 'disconnected';
