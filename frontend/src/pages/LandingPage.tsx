import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { Activity, ArrowRight, MessageSquare, ShieldCheck, Sparkles, Trophy, Zap } from 'lucide-react';
import { api } from '../lib/api';
import { useAuth } from '../context/AuthContext';

export function LandingPage() {
  const { user } = useAuth();
  const [health, setHealth] = useState<'loading' | 'ok' | 'down'>('loading');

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
    return () => {
      active = false;
    };
  }, []);

  const features = [
    {
      icon: Zap,
      title: 'Live Ball-by-Ball Engine',
      description: 'Persistent PostgreSQL deliveries streamed over native WebSockets with sequence replay.',
    },
    {
      icon: Trophy,
      title: 'Over Predictions & Leaderboard',
      description: 'Pick run buckets before each over locks and climb the real-time match leaderboard.',
    },
    {
      icon: MessageSquare,
      title: 'Moderated Fan Chat',
      description: 'Instant per-match chat protected by backend rate limiting and AI moderation.',
    },
    {
      icon: Sparkles,
      title: 'Grounded AI Commentary',
      description: 'Asynchronous commentary and Ask the Match powered strictly by persisted match data.',
    },
  ];

  return (
    <main className="mx-auto max-w-6xl px-4 py-14 sm:px-6 sm:py-20">
      <section className="mx-auto max-w-3xl text-center">
        <div className="mb-6 inline-flex items-center gap-2 rounded-full border border-slate-800 bg-slate-900/80 px-3.5 py-1.5 text-xs font-medium text-slate-300">
          <Activity
            className={`h-3.5 w-3.5 ${
              health === 'ok'
                ? 'text-emerald-400'
                : health === 'down'
                  ? 'text-rose-400'
                  : 'text-slate-400'
            }`}
            aria-hidden="true"
          />
          <span>
            Backend API:{' '}
            <span
              className={`font-mono font-semibold ${
                health === 'ok'
                  ? 'text-emerald-400'
                  : health === 'down'
                    ? 'text-rose-400'
                    : 'text-slate-400'
              }`}
            >
              {health === 'ok' ? 'ONLINE' : health === 'down' ? 'OFFLINE' : 'CHECKING...'}
            </span>
          </span>
        </div>

        <h1 className="text-4xl font-extrabold tracking-tight text-white sm:text-5xl lg:text-6xl">
          Every Ball. Every Stat.{' '}
          <span className="bg-gradient-to-r from-emerald-400 to-teal-300 bg-clip-text text-transparent">
            Live &amp; Grounded.
          </span>
        </h1>

        <p className="mx-auto mt-6 max-w-2xl text-base leading-relaxed text-slate-400 sm:text-lg">
          Krikbuzz Live is a real-time cricket platform built with Java 21, Spring Boot, PostgreSQL,
          WebSockets, and React — featuring secure JWT authentication, persistent scoring, fan
          predictions, and grounded AI intelligence.
        </p>

        <div className="mt-8 flex flex-col items-center justify-center gap-3 sm:flex-row">
          {user ? (
            <Link
              to="/dashboard"
              className="inline-flex w-full items-center justify-center gap-2 rounded-xl bg-emerald-500 px-6 py-3 text-sm font-semibold text-slate-950 transition hover:bg-emerald-400 sm:w-auto"
            >
              Open Dashboard
              <ArrowRight className="h-4 w-4" aria-hidden="true" />
            </Link>
          ) : (
            <>
              <Link
                to="/signup"
                className="inline-flex w-full items-center justify-center gap-2 rounded-xl bg-emerald-500 px-6 py-3 text-sm font-semibold text-slate-950 transition hover:bg-emerald-400 sm:w-auto"
              >
                Create Fan Account
                <ArrowRight className="h-4 w-4" aria-hidden="true" />
              </Link>
              <Link
                to="/login"
                className="inline-flex w-full items-center justify-center rounded-xl border border-slate-700 bg-slate-900 px-6 py-3 text-sm font-semibold text-slate-200 transition hover:border-slate-600 hover:bg-slate-800 sm:w-auto"
              >
                Log in
              </Link>
            </>
          )}
        </div>
      </section>

      <section className="mt-16 grid gap-4 sm:grid-cols-2 lg:grid-cols-4" aria-label="Platform capabilities">
        {features.map(({ icon: Icon, title, description }) => (
          <div
            key={title}
            className="rounded-2xl border border-slate-800/80 bg-slate-900/50 p-5 transition hover:border-emerald-500/30 hover:bg-slate-900/80"
          >
            <div className="mb-3 flex h-10 w-10 items-center justify-center rounded-xl bg-emerald-500/10 text-emerald-400 ring-1 ring-emerald-500/20">
              <Icon className="h-5 w-5" aria-hidden="true" />
            </div>
            <h2 className="text-sm font-semibold text-white">{title}</h2>
            <p className="mt-1.5 text-sm leading-relaxed text-slate-400">{description}</p>
          </div>
        ))}
      </section>

      <section className="mt-12 flex items-center justify-center gap-2 text-xs text-slate-500">
        <ShieldCheck className="h-4 w-4 text-emerald-500/70" aria-hidden="true" />
        <span>Day 1 Foundation active: PostgreSQL + Flyway + BCrypt + HttpOnly JWT Auth</span>
      </section>
    </main>
  );
}
