import type { ReactNode } from 'react';
import { AlertTriangle, Info, Inbox, RefreshCw } from 'lucide-react';
import { Button } from './Button';

export function ResponsiveContainer({
  children,
  className = '',
}: {
  children: ReactNode;
  className?: string;
}) {
  return (
    <div className={`mx-auto w-full max-w-[1380px] px-4 sm:px-6 ${className}`}>
      {children}
    </div>
  );
}

export function LoadingSkeleton({
  rows = 3,
  className = '',
}: {
  rows?: number;
  className?: string;
}) {
  return (
    <div className={`space-y-2.5 ${className}`} role="status" aria-label="Loading content">
      {Array.from({ length: rows }).map((_, i) => (
        <div
          key={i}
          className="skeleton h-11 w-full rounded-[6px] border border-line"
        />
      ))}
    </div>
  );
}

export function EmptyState({
  title,
  description,
  icon,
  action,
}: {
  title: string;
  description: string;
  icon?: ReactNode;
  action?: ReactNode;
}) {
  return (
    <div className="flex flex-col items-center justify-center rounded-[8px] border border-dashed border-line-strong bg-surface/60 px-5 py-10 text-center">
      <div className="mb-3 flex h-10 w-10 items-center justify-center rounded-[6px] border border-line bg-elevated text-ink-muted">
        {icon ?? <Inbox className="h-5 w-5" aria-hidden="true" />}
      </div>
      <h3 className="text-sm font-semibold text-ink-primary">{title}</h3>
      <p className="mt-1 max-w-md text-xs leading-relaxed text-ink-secondary">{description}</p>
      {action && <div className="mt-4">{action}</div>}
    </div>
  );
}

export function ErrorState({
  title = 'Unable to load data',
  message,
  onRetry,
}: {
  title?: string;
  message: string;
  onRetry?: () => void;
}) {
  return (
    <div
      role="alert"
      className="flex flex-col items-start gap-3 rounded-[8px] border border-wicket/35 bg-wicket/8 p-4 sm:flex-row sm:items-center sm:justify-between"
    >
      <div className="flex items-start gap-3">
        <AlertTriangle className="mt-0.5 h-4 w-4 shrink-0 text-red-400" aria-hidden="true" />
        <div>
          <p className="text-sm font-semibold text-ink-primary">{title}</p>
          <p className="mt-0.5 text-xs text-ink-secondary">{message}</p>
        </div>
      </div>
      {onRetry && (
        <Button variant="secondary" size="sm" onClick={onRetry}>
          <RefreshCw className="h-3.5 w-3.5" aria-hidden="true" />
          Retry
        </Button>
      )}
    </div>
  );
}

export function DataLimitationBanner({
  endpoint,
  note,
}: {
  endpoint: string;
  note: string;
}) {
  return (
    <div className="flex items-start gap-2.5 rounded-[6px] border border-amber/30 bg-amber/8 px-3.5 py-2.5 text-xs text-ink-secondary">
      <Info className="mt-0.5 h-3.5 w-3.5 shrink-0 text-amber" aria-hidden="true" />
      <p className="leading-relaxed">
        <span className="font-mono font-semibold text-amber">{endpoint}</span> — {note}
      </p>
    </div>
  );
}
