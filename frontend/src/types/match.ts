export type MatchStatus = 'UPCOMING' | 'LIVE' | 'COMPLETED';

export type ExtraType = 'NONE' | 'WIDE' | 'NO_BALL' | 'BYE' | 'LEG_BYE';

export interface MatchSummary {
  id: string;
  name: string;
  teamA?: string;
  teamB?: string;
  status: MatchStatus;
  cycle?: number;
  currentInnings: number;
  totalRuns: number;
  totalWickets: number;
  legalBalls: number;
  firstInningsRuns?: number | null;
  firstInningsWickets?: number | null;
  currentOverStarted?: boolean;
  currentBatter?: string | null;
  currentBowler?: string | null;
  fours?: number;
  sixes?: number;
  extrasTotal?: number;
  createdAt?: string;
}

export interface BallEvent {
  type?: 'ball' | 'commentary' | 'chat' | 'innings_summary';
  seq: number;
  cycle?: number;
  innings: number;
  overNumber: number;
  ballNumber: number;
  runs: number;
  extras: number;
  extraType?: ExtraType;
  totalRuns: number;
  wicket: boolean;
  dismissalType?: string | null;
  batterName?: string | null;
  bowlerName?: string | null;
  commentary?: string | null;
  commentarySource?: string | null;
  source?: string | null;
  createdAt?: string;
}

export interface BallsResponse {
  balls: BallEvent[];
}

export interface BatterStat {
  name: string;
  runs: number;
  ballsFaced: number;
  fours: number;
  sixes: number;
  out: boolean;
}

export interface BowlerStat {
  name: string;
  wickets: number;
  runsConceded: number;
  legalBalls: number;
}

export interface InningsScorecard {
  totalRuns: number;
  totalWickets: number;
  legalBalls: number;
  fours: number;
  sixes: number;
  extrasTotal: number;
  wides: number;
  noBalls: number;
  byes: number;
  legByes: number;
  batters: BatterStat[];
  bowlers: BowlerStat[];
  lastBatter?: string | null;
  lastBowler?: string | null;
}

export interface InningsSummary {
  type?: 'innings_summary';
  id: string;
  matchId: string;
  cycle: number;
  innings: number;
  totalRuns: number;
  totalWickets: number;
  legalBalls: number;
  highlights: string[];
  source: string;
  createdAt: string;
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

export interface ChatEvent {
  type: 'chat';
  matchId: string;
  message: ChatMessage;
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
