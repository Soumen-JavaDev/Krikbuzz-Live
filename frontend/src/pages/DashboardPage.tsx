import { useEffect, useRef, useState, type FormEvent } from 'react';
import { Activity, Lock, Radio, Send, ShieldCheck, Sparkles } from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { api } from '../lib/api';
import { buildWsUrl, formatBallLabel, formatOvers, formatRunRate, splitMatchTeams } from '../lib/cricket';
import type { BallEvent, MatchSummary } from '../types/match';

export function DashboardPage() {
  const { user } = useAuth();
  const [healthStatus, setHealthStatus] = useState<'loading' | 'ok' | 'error'>('loading');
  const [match, setMatch] = useState<MatchSummary | null>(null);
  const [balls, setBalls] = useState<BallEvent[]>([]);
  const [commentary, setCommentary] = useState<string | null>(null);
  const [question, setQuestion] = useState('');
  const [answer, setAnswer] = useState<string | null>(null);
  const [askError, setAskError] = useState<string | null>(null);
  const [asking, setAsking] = useState(false);
  const [connection, setConnection] = useState<'connecting' | 'live' | 'reconnecting' | 'disconnected'>('connecting');
  const lastSequence = useRef(0);
  const socketRef = useRef<WebSocket | null>(null);
  const reconnectTimer = useRef<number | null>(null);
  const replayTimer = useRef<number | null>(null);

  useEffect(() => {
    let active = true;
    api
      .health()
      .then((res) => {
        if (active) setHealthStatus(res.status === 'ok' ? 'ok' : 'error');
      })
      .catch(() => {
        if (active) setHealthStatus('error');
      });
    return () => {
      active = false;
    };
  }, []);

  useEffect(() => {
    let active = true;

    const loadMatch = async () => {
      try {
        const [matchResponse, replay] = await Promise.all([
          api.match('demo'),
          api.matchBalls('demo', lastSequence.current),
        ]);
        if (!active) return;
        setMatch(matchResponse);
        if (replay.balls.length > 0) {
          setBalls((current) => {
            const merged = new Map(current.map((ball) => [ball.seq, ball]));
            replay.balls.forEach((ball) => merged.set(ball.seq, ball));
            return Array.from(merged.values()).sort((a, b) => a.seq - b.seq).slice(-30);
          });
          const latestCommentary = [...replay.balls].reverse().find((ball) => ball.commentary)?.commentary;
          if (latestCommentary) setCommentary(latestCommentary);
          lastSequence.current = Math.max(lastSequence.current, replay.balls.at(-1)?.seq ?? 0);
        }
      } catch {
        // The reconnect loop below will retry when the socket is restored.
      }
    };

    const connect = () => {
      setConnection(socketRef.current?.readyState === WebSocket.OPEN ? 'live' : 'connecting');
      const socket = new WebSocket(buildWsUrl('demo', lastSequence.current));
      socketRef.current = socket;

      socket.onopen = () => {
        setConnection('live');
      };
      socket.onmessage = (event) => {
        try {
          const ball = JSON.parse(event.data) as BallEvent;
          if (ball.type === 'commentary') {
            setCommentary(ball.commentary ?? null);
            setBalls((current) => current.map((item) => (
              item.seq === ball.seq ? { ...item, commentary: ball.commentary } : item
            )));
            return;
          }
          if (ball.type && ball.type !== 'ball') return;
          if (!ball.seq || ball.seq <= lastSequence.current) return;
          lastSequence.current = ball.seq;
          setBalls((current) => [...current.filter((item) => item.seq !== ball.seq), ball].slice(-30));
          setMatch((current) => current
            ? {
                ...current,
                totalRuns: (current.totalRuns ?? 0) + ball.totalRuns,
                totalWickets: current.totalWickets + (ball.wicket ? 1 : 0),
                legalBalls: current.legalBalls + (ball.extraType === 'WIDE' || ball.extraType === 'NO_BALL'
                  ? 0
                  : 1),
              }
            : current);
        } catch {
          // Ignore malformed socket messages; HTTP replay remains available.
        }
      };
      socket.onerror = () => {
        setConnection('reconnecting');
      };
      socket.onclose = () => {
        if (!active) return;
        setConnection('reconnecting');
        void loadMatch();
        if (reconnectTimer.current) window.clearTimeout(reconnectTimer.current);
        reconnectTimer.current = window.setTimeout(connect, 1500);
      };
    };

    void loadMatch();
    replayTimer.current = window.setInterval(() => {
      if (socketRef.current?.readyState !== WebSocket.OPEN) {
        void loadMatch();
      }
    }, 5000);
    connect();

    return () => {
      active = false;
      socketRef.current?.close();
      if (reconnectTimer.current) window.clearTimeout(reconnectTimer.current);
      if (replayTimer.current) window.clearInterval(replayTimer.current);
    };
  }, []);

  const teams = splitMatchTeams(match?.name ?? 'India vs Australia');
  const overs = formatOvers(match?.legalBalls ?? 0);
  const runRate = formatRunRate(match?.totalRuns ?? 0, match?.legalBalls ?? 0);

  const simulate = async () => {
    await api.simulateBall('demo');
  };

  const askMatch = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    const trimmedQuestion = question.trim();
    if (!trimmedQuestion || asking) return;

    setAsking(true);
    setAskError(null);
    setAnswer(null);
    try {
      const response = await api.askMatch('demo', trimmedQuestion);
      setAnswer(response.answer);
    } catch (error) {
      setAskError(error instanceof Error ? error.message : 'Unable to answer right now.');
    } finally {
      setAsking(false);
    }
  };

  return (
    <main className="mx-auto max-w-6xl px-4 py-8 sm:px-6">
      <div className="mb-8 flex flex-col justify-between gap-4 rounded-2xl border border-slate-800 bg-slate-900/60 p-6 sm:flex-row sm:items-center">
        <div>
          <p className="text-xs font-semibold uppercase tracking-wider text-emerald-400">
            Authenticated Dashboard
          </p>
          <h1 className="mt-1 text-2xl font-bold tracking-tight text-white sm:text-3xl">
            Welcome, {user?.name}
          </h1>
          <p className="mt-1 text-sm text-slate-400">{user?.email}</p>
        </div>

        <div className="flex flex-wrap items-center gap-3">
          <div className="flex items-center gap-2 rounded-xl border border-slate-800 bg-slate-950 px-3.5 py-2 text-xs">
            <ShieldCheck
              className={`h-4 w-4 ${user?.role === 'ADMIN' ? 'text-amber-400' : 'text-emerald-400'}`}
              aria-hidden="true"
            />
            <span className="text-slate-400">Role:</span>
            <span className="font-mono font-semibold text-white">{user?.role}</span>
          </div>

          <div className="flex items-center gap-2 rounded-xl border border-slate-800 bg-slate-950 px-3.5 py-2 text-xs">
            <Activity
              className={`h-4 w-4 ${
                healthStatus === 'ok'
                  ? 'text-emerald-400'
                  : healthStatus === 'error'
                    ? 'text-rose-400'
                    : 'text-slate-400'
              }`}
              aria-hidden="true"
            />
            <span className="text-slate-400">API:</span>
            <span className="font-mono font-semibold text-white">
              {healthStatus === 'ok' ? 'ok' : healthStatus === 'error' ? 'offline' : '...'}
            </span>
          </div>
        </div>
      </div>

      <section className="mb-8 rounded-2xl border border-emerald-500/20 bg-emerald-500/5 p-5">
        <div className="flex items-start gap-3">
          <Lock className="mt-0.5 h-5 w-5 shrink-0 text-emerald-400" aria-hidden="true" />
          <div>
            <h2 className="text-sm font-semibold text-emerald-300">Session Security Active</h2>
            <p className="mt-1 text-sm text-slate-300">
              Your browser session is authenticated using an <code className="font-mono text-xs text-emerald-300">HttpOnly</code>{' '}
              JWT cookie sent automatically with requests. No JWT is stored in <code className="font-mono text-xs text-slate-200">localStorage</code>.
            </p>
          </div>
        </div>
      </section>

      <section aria-label="Live cricket scoreboard" className="grid gap-4 lg:grid-cols-[1.55fr_0.45fr]">
        <div className="rounded-2xl border border-slate-800 bg-slate-900/60 p-5 sm:p-6">
          <div className="flex items-center justify-between">
            <div>
              <p className="text-xs font-semibold uppercase tracking-[0.18em] text-emerald-400">Live Demo Match</p>
              <h2 className="mt-2 text-xl font-bold text-white sm:text-2xl">
                {teams.teamA} <span className="text-slate-500">vs</span> {teams.teamB}
              </h2>
            </div>
            <div className={`flex items-center gap-2 rounded-full px-3 py-1.5 text-xs font-semibold ${
              connection === 'live' ? 'bg-emerald-500/15 text-emerald-300' : 'bg-amber-500/15 text-amber-300'
            }`}>
              <Radio className="h-3.5 w-3.5" aria-hidden="true" />
              {connection === 'live' ? 'Live' : connection === 'reconnecting' ? 'Reconnecting' : connection}
            </div>
          </div>

          <div className="mt-6 flex flex-wrap items-end gap-x-5 gap-y-2">
            <div>
              <span className="text-5xl font-black tracking-tight text-white sm:text-6xl">
                {match?.totalRuns ?? 0}
              </span>
              <span className="ml-2 text-2xl font-bold text-emerald-400">
                / {match?.totalWickets ?? 0}
              </span>
            </div>
            <div className="mb-1 text-sm text-slate-400">
              <span className="font-semibold text-white">{overs}</span> overs
            </div>
          </div>

          <div className="mt-5 grid grid-cols-2 gap-3 sm:grid-cols-4">
            <div className="rounded-xl border border-slate-800 bg-slate-950/70 p-3">
              <p className="text-xs text-slate-500">Run rate</p>
              <p className="mt-1 font-mono text-lg font-bold text-white">{runRate}</p>
            </div>
            <div className="rounded-xl border border-slate-800 bg-slate-950/70 p-3">
              <p className="text-xs text-slate-500">Innings</p>
              <p className="mt-1 font-mono text-lg font-bold text-white">{match?.currentInnings ?? 1}</p>
            </div>
            <div className="rounded-xl border border-slate-800 bg-slate-950/70 p-3">
              <p className="text-xs text-slate-500">Status</p>
              <p className="mt-1 text-sm font-bold text-emerald-300">{match?.status ?? 'LIVE'}</p>
            </div>
            <div className="rounded-xl border border-slate-800 bg-slate-950/70 p-3">
              <p className="text-xs text-slate-500">Legal balls</p>
              <p className="mt-1 font-mono text-lg font-bold text-white">{match?.legalBalls ?? 0}</p>
            </div>
          </div>

          {user?.role === 'ADMIN' && (
            <button
              type="button"
              onClick={() => void simulate()}
              className="mt-4 rounded-lg border border-emerald-500/30 bg-emerald-500/10 px-4 py-2 text-sm font-semibold text-emerald-300"
            >
              Simulate one ball
            </button>
          )}
        </div>

        <aside className="rounded-2xl border border-slate-800 bg-slate-900/60 p-5" aria-label="Recent balls">
          <h2 className="text-sm font-semibold uppercase tracking-wider text-slate-400">Recent balls</h2>
          <div className="mt-4 flex min-h-16 flex-wrap gap-2">
            {balls.length === 0 ? (
              <p className="text-sm text-slate-500">Waiting for the first delivery...</p>
            ) : (
              [...balls].reverse().slice(0, 12).map((ball) => (
                <div
                  key={ball.seq}
                  className={`flex h-10 w-10 items-center justify-center rounded-full border text-xs font-bold ${
                    ball.wicket
                      ? 'border-rose-500/50 bg-rose-500/15 text-rose-300'
                      : ball.runs === 6
                        ? 'border-emerald-500/50 bg-emerald-500/15 text-emerald-300'
                        : ball.runs === 4
                          ? 'border-sky-500/50 bg-sky-500/15 text-sky-300'
                          : 'border-slate-700 bg-slate-950 text-slate-300'
                  }`}
                  title={`Delivery ${ball.seq}: ${ball.overNumber}.${ball.ballNumber}`}
                >
                  {formatBallLabel(ball)}
                </div>
              ))
            )}
          </div>
          <div className="mt-5 space-y-2 border-t border-slate-800 pt-4">
            {[...balls].reverse().slice(0, 5).map((ball) => (
              <div key={`feed-${ball.seq}`} className="flex items-start justify-between gap-3 text-xs">
                <span className="shrink-0 font-mono text-slate-500">
                  {ball.overNumber}.{ball.ballNumber}
                </span>
                <span className="text-right text-slate-300">
                  {ball.wicket ? 'Wicket' : (ball.extraType && ball.extraType !== 'NONE') ? ball.extraType.replace('_', ' ') : `${ball.runs} run${ball.runs === 1 ? '' : 's'}`}
                </span>
              </div>
            ))}
          </div>
        </aside>
      </section>

      <section className="mt-4 grid gap-4 lg:grid-cols-2">
        <div className="rounded-2xl border border-slate-800 bg-slate-900/60 p-5">
          <div className="flex items-center gap-2">
            <Sparkles className="h-4 w-4 text-emerald-400" aria-hidden="true" />
            <h2 className="text-sm font-semibold uppercase tracking-wider text-slate-300">AI commentary</h2>
          </div>
          <p className="mt-3 min-h-12 text-sm leading-relaxed text-slate-200" aria-live="polite">
            {commentary ?? 'Commentary appears after a boundary, wicket, or completed over when Gemini is configured.'}
          </p>
        </div>

        <div className="rounded-2xl border border-slate-800 bg-slate-900/60 p-5">
          <div className="flex items-center gap-2">
            <Sparkles className="h-4 w-4 text-emerald-400" aria-hidden="true" />
            <h2 className="text-sm font-semibold uppercase tracking-wider text-slate-300">Ask the Match</h2>
          </div>
          <form className="mt-3 flex gap-2" onSubmit={(event) => void askMatch(event)}>
            <label className="sr-only" htmlFor="match-question">Question about the match</label>
            <input
              id="match-question"
              value={question}
              onChange={(event) => setQuestion(event.target.value)}
              maxLength={300}
              placeholder="Ask about the current score..."
              className="min-w-0 flex-1 rounded-lg border border-slate-700 bg-slate-950 px-3 py-2 text-sm text-white placeholder:text-slate-500 focus:border-emerald-500 focus:outline-none"
            />
            <button
              type="submit"
              disabled={asking || !question.trim()}
              className="inline-flex items-center gap-2 rounded-lg bg-emerald-500 px-3 py-2 text-sm font-semibold text-slate-950 transition hover:bg-emerald-400 disabled:cursor-not-allowed disabled:opacity-50"
            >
              <Send className="h-4 w-4" aria-hidden="true" />
              {asking ? 'Thinking' : 'Ask'}
            </button>
          </form>
          {answer && <p className="mt-3 text-sm leading-relaxed text-slate-200" aria-live="polite">{answer}</p>}
          {askError && <p className="mt-3 text-sm text-rose-300" role="alert">{askError}</p>}
        </div>
      </section>
    </main>
  );
}
