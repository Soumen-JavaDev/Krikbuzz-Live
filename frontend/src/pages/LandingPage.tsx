import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { ArrowRight, MessageSquare, Mic, Sparkles, Trophy, Wifi, Zap } from 'lucide-react';
import { api } from '../lib/api';
import { formatOvers, formatRunRate, splitMatchTeams } from '../lib/cricket';
import { useAuth } from '../context/AuthContext';
import type { MatchSummary } from '../types/match';

export function LandingPage() {
  const { user } = useAuth();
  const [health, setHealth] = useState<'loading' | 'ok' | 'down'>('loading');
  const [liveMatch, setLiveMatch] = useState<MatchSummary | null>(null);

  useEffect(() => {
    let active = true;
    api
      .health()
      .then((res) => {
        if (active) setHealth(res.status === 'ok' ? 'ok' : 'down');
      })
      .catch(() => {
        if (active) setHealth('down');
      });

    api
      .match('demo')
      .then((match) => {
        if (active) setLiveMatch(match);
      })
      .catch(() => undefined);

    const timer = window.setInterval(() => {
      api
        .match('demo')
        .then((match) => {
          if (active) setLiveMatch(match);
        })
        .catch(() => undefined);
    }, 5000);

    return () => {
      active = false;
      window.clearInterval(timer);
    };
  }, []);

  const teams = splitMatchTeams(liveMatch?.name ?? 'India vs Australia');

  return (
    <main className="mx-auto max-w-7xl px-4 py-8 sm:px-6 sm:py-12">
      {/* Broadsheet masthead rule */}
      <div className="mb-8 flex flex-wrap items-center justify-between gap-3 border-y border-rule py-2 text-[11px] font-semibold uppercase tracking-[0.16em] text-ink-muted">
        <span className="flex items-center gap-2">
          <span
            className={`h-2 w-2 rounded-full ${
              health === 'ok' ? 'bg-turf animate-live-dot' : health === 'down' ? 'bg-crimson' : 'bg-brass'
            }`}
            aria-hidden="true"
          />
          {health === 'ok' ? 'Feed Online · Sub-Second Sync' : health === 'down' ? 'Feed Offline' : 'Connecting...'}
        </span>
        <span className="font-mono tabular">EDITION · {new Date().toLocaleDateString('en-IN', { weekday: 'short', day: 'numeric', month: 'short' }).toUpperCase()}</span>
        <span>Mobile Match Centre · PWA Ready</span>
      </div>

      {/* Hero Editorial Split */}
      <section className="grid gap-8 lg:grid-cols-[1.25fr_0.95fr] lg:items-center">
        <div>
          <p className="mb-3 inline-flex items-center gap-2 border-l-4 border-crimson pl-3 text-xs font-bold uppercase tracking-[0.2em] text-crimson">
            The Pavilion Broadcast
          </p>
          <h1 className="font-display text-5xl font-extrabold uppercase leading-[0.94] tracking-tight text-pitch sm:text-7xl">
            Every Ball.
            <br />
            Every Over.
            <br />
            <span className="text-turf">Call It Live.</span>
          </h1>
          <p className="mt-5 max-w-xl text-base leading-relaxed text-ink-muted sm:text-lg">
            Built for phones on the commute and fans on the edge of their seat. Real-time sequenced deliveries,
            zero-miss WebSocket replay, over predictions, moderated fan chat, and grounded AI commentary.
          </p>

          <div className="mt-7 flex flex-col gap-3 sm:flex-row">
            {user ? (
              <Link
                to="/dashboard"
                className="inline-flex items-center justify-center gap-2 rounded bg-pitch px-6 py-3 text-sm font-bold uppercase tracking-wider text-chalk transition hover:bg-pitch-soft"
              >
                Enter Match Centre
                <ArrowRight className="h-4 w-4" aria-hidden="true" />
              </Link>
            ) : (
              <>
                <Link
                  to="/signup"
                  className="inline-flex items-center justify-center gap-2 rounded bg-pitch px-6 py-3 text-sm font-bold uppercase tracking-wider text-chalk transition hover:bg-pitch-soft"
                >
                  Join The Stand
                  <ArrowRight className="h-4 w-4" aria-hidden="true" />
                </Link>
                <Link
                  to="/login"
                  className="inline-flex items-center justify-center rounded border border-pitch/30 bg-sheet px-6 py-3 text-sm font-bold uppercase tracking-wider text-pitch transition hover:border-pitch hover:bg-paper-deep"
                >
                  Log in
                </Link>
              </>
            )}
          </div>
        </div>

        {/* Live Stadium Telegraph Card */}
        <aside className="overflow-hidden rounded border-2 border-pitch bg-pitch text-chalk shadow-lg" aria-label="Live match preview">
          <div className="flex items-center justify-between border-b border-chalk/15 bg-pitch-soft px-5 py-2.5">
            <span className="inline-flex items-center gap-2 text-[11px] font-bold uppercase tracking-[0.18em] text-brass">
              <span className="h-2 w-2 rounded-full bg-crimson animate-live-dot" aria-hidden="true" />
              {liveMatch?.status ?? 'LIVE'} · Demo Match
            </span>
            <span className="font-mono text-[11px] text-chalk/70 tabular">
              INN {liveMatch?.currentInnings ?? 1} · CYC {liveMatch?.cycle ?? 1}
            </span>
          </div>

          <div className="pitch-stripes p-6">
            <div className="flex items-baseline justify-between gap-2">
              <h2 className="font-display text-3xl font-extrabold uppercase tracking-wide text-chalk sm:text-4xl">
                {teams.teamA}
              </h2>
              <span className="text-xs font-semibold uppercase tracking-widest text-chalk/55">vs</span>
              <h2 className="font-display text-3xl font-extrabold uppercase tracking-wide text-chalk/80 sm:text-4xl">
                {teams.teamB || 'AUS'}
              </h2>
            </div>

            <div className="mt-6 flex items-end justify-between border-b border-chalk/15 pb-5">
              <div>
                <p className="font-display text-6xl font-extrabold leading-none tracking-tight text-chalk tabular sm:text-7xl">
                  {liveMatch?.totalRuns ?? 0}
                  <span className="text-brass">/</span>
                  <span className="text-crimson">{liveMatch?.totalWickets ?? 0}</span>
                </p>
              </div>
              <div className="text-right font-mono tabular">
                <p className="text-2xl font-bold text-chalk">
                  {formatOvers(liveMatch?.legalBalls ?? 0)}
                  <span className="ml-1 text-xs font-normal uppercase text-chalk/60">ov</span>
                </p>
                <p className="mt-0.5 text-xs text-brass">
                  CRR {formatRunRate(liveMatch?.totalRuns ?? 0, liveMatch?.legalBalls ?? 0)}
                </p>
              </div>
            </div>

            <div className="mt-4 flex flex-wrap items-center justify-between gap-2 text-xs text-chalk/80">
              <span>
                BAT:{' '}
                <strong className="font-semibold text-chalk">
                  {liveMatch?.currentBatter ?? 'Opening Stand'}
                </strong>
              </span>
              <span>
                BOWL:{' '}
                <strong className="font-semibold text-chalk">
                  {liveMatch?.currentBowler ?? 'New Spell'}
                </strong>
              </span>
            </div>
          </div>

          <div className="border-t border-chalk/15 bg-crimson px-5 py-2 text-center text-[11px] font-bold uppercase tracking-[0.18em] text-chalk">
            One delivery every 3 seconds · Sequence-guaranteed replay
          </div>
        </aside>
      </section>

      {/* Editorial Feature Ledger */}
      <section className="mt-14 border-t-2 border-pitch pt-8" aria-label="Match centre features">
        <div className="grid gap-0 divide-y divide-rule border border-rule bg-sheet sm:grid-cols-2 sm:divide-x lg:grid-cols-4 lg:divide-y-0">
          {[
            {
              icon: Zap,
              num: '01',
              title: 'Zero-Miss Replay',
              desc: 'Every ball carries a monotonic sequence ID. Drop signal on the metro? Reconnect and replay every missed delivery first.',
            },
            {
              icon: Trophy,
              num: '02',
              title: 'Over Predictions',
              desc: 'Pick 0–5, 6–10, or 11+ before the over begins. Hard-locked at ball one. Exact hits earn 10 pts; adjacent buckets earn 3.',
            },
            {
              icon: MessageSquare,
              num: '03',
              title: 'Moderated Stand Chat',
              desc: 'Live match-room banter guarded by a 5-per-10s rate limit and AI safety moderation returning HTTP 422 on abuse.',
            },
            {
              icon: Sparkles,
              num: '04',
              title: 'Grounded AI Desk',
              desc: 'Per-ball commentary, 3-highlight innings summaries, and Ask the Match powered strictly by persisted database stats.',
            },
          ].map(({ icon: Icon, num, title, desc }) => (
            <article key={num} className="p-6">
              <div className="flex items-center justify-between">
                <span className="font-mono text-xs font-bold text-crimson">{num}</span>
                <Icon className="h-4 w-4 text-turf" aria-hidden="true" />
              </div>
              <h2 className="mt-3 font-display text-2xl font-bold uppercase tracking-wide text-pitch">
                {title}
              </h2>
              <p className="mt-2 text-sm leading-relaxed text-ink-muted">{desc}</p>
            </article>
          ))}
        </div>
      </section>

      {/* Bonus Strip */}
      <footer className="mt-8 flex flex-wrap items-center justify-center gap-x-6 gap-y-2 text-xs font-semibold uppercase tracking-wider text-ink-muted">
        <span className="inline-flex items-center gap-1.5">
          <Wifi className="h-3.5 w-3.5 text-turf" aria-hidden="true" />
          Offline PWA Scorecard
        </span>
        <span className="inline-flex items-center gap-1.5">
          <Mic className="h-3.5 w-3.5 text-crimson" aria-hidden="true" />
          Voice Ask The Match
        </span>
        <span className="inline-flex items-center gap-1.5">
          <Zap className="h-3.5 w-3.5 text-brass" aria-hidden="true" />
          Wicket Push Alerts
        </span>
      </footer>
    </main>
  );
}
