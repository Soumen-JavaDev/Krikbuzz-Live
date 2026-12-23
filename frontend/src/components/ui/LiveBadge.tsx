import type { ConnectionState, MatchStatus } from '../../types/match';

interface LiveBadgeProps {
  variant?: 'live' | 'reconnecting' | 'offline' | 'pending' | 'locked' | 'open' | 'amber' | 'neutral';
  label: string;
  pulse?: boolean;
  className?: string;
}

const styles: Record<NonNullable<LiveBadgeProps['variant']>, { wrap: string; dot: string }> = {
  live: {
    wrap: 'border-lime/40 bg-lime/10 text-lime',
    dot: 'bg-lime',
  },
  reconnecting: {
    wrap: 'border-amber/40 bg-amber/10 text-amber',
    dot: 'bg-amber',
  },
  offline: {
    wrap: 'border-wicket/40 bg-wicket/10 text-red-400',
    dot: 'bg-wicket',
  },
  pending: {
    wrap: 'border-sky/35 bg-sky/10 text-sky',
    dot: 'bg-sky',
  },
  locked: {
    wrap: 'border-wicket/35 bg-wicket/10 text-red-300',
    dot: 'bg-wicket',
  },
  open: {
    wrap: 'border-live/40 bg-live/10 text-emerald-300',
    dot: 'bg-live',
  },
  amber: {
    wrap: 'border-amber/35 bg-amber/10 text-amber',
    dot: 'bg-amber',
  },
  neutral: {
    wrap: 'border-line-strong bg-elevated text-ink-secondary',
    dot: 'bg-ink-muted',
  },
};

export function LiveBadge({ variant = 'neutral', label, pulse = false, className = '' }: LiveBadgeProps) {
  const s = styles[variant];
  return (
    <span
      className={`inline-flex items-center gap-1.5 rounded-[4px] border px-2 py-0.5 font-mono text-[10px] font-semibold uppercase tracking-[0.1em] ${s.wrap} ${className}`}
    >
      <span
        className={`h-1.5 w-1.5 rounded-full ${s.dot} ${pulse ? 'animate-live-dot' : ''}`}
        aria-hidden="true"
      />
      {label}
    </span>
  );
}

export function MatchStatusBadge({ status }: { status: MatchStatus }) {
  if (status === 'LIVE') return <LiveBadge variant="live" label="LIVE" pulse />;
  if (status === 'UPCOMING') return <LiveBadge variant="amber" label="UPCOMING" />;
  return <LiveBadge variant="neutral" label="COMPLETED" />;
}

export function ConnectionBadge({ state }: { state: ConnectionState }) {
  const map: Record<ConnectionState, { variant: LiveBadgeProps['variant']; label: string; pulse: boolean }> = {
    live: { variant: 'live', label: 'WS LIVE', pulse: true },
    connecting: { variant: 'pending', label: 'CONNECTING', pulse: true },
    reconnecting: { variant: 'reconnecting', label: 'RECONNECTING', pulse: true },
    unavailable: { variant: 'amber', label: 'API PENDING', pulse: false },
    disconnected: { variant: 'offline', label: 'OFFLINE', pulse: false },
  };
  const cfg = map[state];
  return <LiveBadge variant={cfg.variant} label={cfg.label} pulse={cfg.pulse} />;
}
