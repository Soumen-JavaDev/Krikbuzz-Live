import type { BallEvent, ExtraType } from '../types/match';

/**
 * Formats legal balls into cricket over notation (e.g., 14 legal balls -> "2.2").
 */
export function formatOvers(legalBalls: number): string {
  const safeBalls = Math.max(0, Math.floor(legalBalls));
  const overs = Math.floor(safeBalls / 6);
  const remainder = safeBalls % 6;
  return `${overs}.${remainder}`;
}

/**
 * Computes run rate from legal balls (never from decimal over representation).
 */
export function formatRunRate(totalRuns: number, legalBalls: number): string {
  if (legalBalls <= 0) return '0.00';
  const rate = (totalRuns * 6) / legalBalls;
  return rate.toFixed(2);
}

export function getTeamInitials(name: string): string {
  const cleaned = name.trim();
  if (!cleaned) return 'TM';
  const parts = cleaned.split(/\s+/).filter(Boolean);
  if (parts.length === 1) {
    return parts[0].slice(0, 3).toUpperCase();
  }
  return parts
    .slice(0, 3)
    .map((p) => p[0])
    .join('')
    .toUpperCase();
}

export function splitMatchTeams(matchName: string): { teamA: string; teamB: string } {
  const separator = /\s+vs\.?\s+|\s+v\s+/i;
  const parts = matchName.split(separator).map((s) => s.trim()).filter(Boolean);
  if (parts.length >= 2) {
    return { teamA: parts[0], teamB: parts[1] };
  }
  return { teamA: matchName || 'Match Feed', teamB: '' };
}

export type BallCategory = 'wicket' | 'six' | 'four' | 'extra' | 'run' | 'dot';

export function classifyBall(ball: BallEvent): BallCategory {
  if (ball.wicket) return 'wicket';
  if (ball.extraType && ball.extraType !== 'NONE') return 'extra';
  if (ball.runs === 6) return 'six';
  if (ball.runs === 4) return 'four';
  if (ball.totalRuns > 0 || ball.runs > 0) return 'run';
  return 'dot';
}

export function formatBallLabel(ball: BallEvent): string {
  if (ball.wicket) return 'W';
  const extra: ExtraType = ball.extraType ?? 'NONE';
  if (extra === 'WIDE') return ball.extras > 1 ? `${ball.extras}WD` : 'WD';
  if (extra === 'NO_BALL') return ball.totalRuns > 1 ? `${ball.totalRuns}NB` : 'NB';
  if (extra === 'BYE') return `${ball.extras}B`;
  if (extra === 'LEG_BYE') return `${ball.extras}LB`;
  if (ball.totalRuns === 0) return '•';
  return String(ball.totalRuns);
}

export function formatShortTime(iso?: string): string {
  if (!iso) return '';
  const date = new Date(iso);
  if (Number.isNaN(date.getTime())) return '';
  return date.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' });
}

export function buildWsUrl(matchId: string, since: number): string {
  const protocol = window.location.protocol === 'https:' ? 'wss:' : 'ws:';
  const configured = (import.meta.env.VITE_WS_BASE_URL as string | undefined)?.trim();
  const base = configured || `${protocol}//${window.location.host}`;
  return `${base}/ws?matchId=${encodeURIComponent(matchId)}&since=${encodeURIComponent(String(since))}`;
}
