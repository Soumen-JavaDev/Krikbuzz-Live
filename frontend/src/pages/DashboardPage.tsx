import { useEffect, useState } from 'react';
import { Activity, CalendarClock, Lock, MessageSquare, Radio, ShieldCheck, Sparkles, Trophy } from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { api } from '../lib/api';

export function DashboardPage() {
  const { user } = useAuth();
  const [healthStatus, setHealthStatus] = useState<'loading' | 'ok' | 'error'>('loading');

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

  const upcomingModules = [
    {
      day: 'Day 2',
      title: 'Live Scoreboard & WebSocket Feed',
      description: 'Real-time demo match simulator, ball-by-ball commentary, and reconnect replay.',
      icon: Radio,
    },
    {
      day: 'Day 3',
      title: 'Predictions & Leaderboard',
      description: 'Predict run buckets before each over locks and compete with other fans.',
      icon: Trophy,
    },
    {
      day: 'Day 3',
      title: 'Moderated Fan Chat',
      description: 'Per-match live fan chat with rate limiting and AI moderation.',
      icon: MessageSquare,
    },
    {
      day: 'Day 4',
      title: 'Gemini AI Commentary & Ask the Match',
      description: 'Grounded Q&A and asynchronous ball commentary powered strictly by match data.',
      icon: Sparkles,
    },
  ];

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

      <section aria-label="Upcoming modules">
        <div className="mb-4 flex items-center gap-2">
          <CalendarClock className="h-4 w-4 text-slate-400" aria-hidden="true" />
          <h2 className="text-sm font-semibold uppercase tracking-wider text-slate-400">
            Dashboard Modules (Scheduled)
          </h2>
        </div>

        <div className="grid gap-4 sm:grid-cols-2">
          {upcomingModules.map(({ day, title, description, icon: Icon }) => (
            <div
              key={title}
              className="rounded-2xl border border-slate-800/80 bg-slate-900/40 p-5"
            >
              <div className="flex items-center justify-between">
                <div className="flex h-9 w-9 items-center justify-center rounded-lg bg-slate-800 text-slate-300">
                  <Icon className="h-4 w-4" aria-hidden="true" />
                </div>
                <span className="rounded-md bg-slate-800 px-2 py-0.5 font-mono text-[11px] font-medium text-slate-300">
                  {day}
                </span>
              </div>
              <h3 className="mt-3 text-base font-semibold text-white">{title}</h3>
              <p className="mt-1 text-sm text-slate-400">{description}</p>
            </div>
          ))}
        </div>
      </section>
    </main>
  );
}
