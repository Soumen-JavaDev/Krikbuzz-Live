import { useState, type FormEvent } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { AlertCircle, Loader2, LogIn } from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { ApiError } from '../lib/api';

interface LocationState {
  from?: string;
}

export function LoginPage() {
  const { login } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const redirectTo = (location.state as LocationState | null)?.from ?? '/dashboard';

  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [isSubmitting, setIsSubmitting] = useState(false);

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setError(null);
    setIsSubmitting(true);

    try {
      await login({ email: email.trim(), password });
      navigate(redirectTo, { replace: true });
    } catch (err) {
      if (err instanceof ApiError) {
        setError(err.message);
      } else {
        setError('Unable to reach the server. Please try again.');
      }
    } finally {
      setIsSubmitting(false);
    }
  }

  return (
    <main className="mx-auto flex min-h-[calc(100vh-3.5rem)] max-w-md items-center px-4 py-12">
      <div className="sheet-card w-full overflow-hidden rounded">
        <div className="border-b-2 border-brass bg-pitch px-6 py-4 text-chalk">
          <div className="flex items-center gap-2 text-brass">
            <LogIn className="h-4 w-4" aria-hidden="true" />
            <span className="font-mono text-[11px] font-bold uppercase tracking-[0.18em]">Member Pass</span>
          </div>
          <h1 className="mt-1 font-display text-3xl font-extrabold uppercase tracking-wide">
            Welcome Back
          </h1>
          <p className="mt-0.5 text-xs text-chalk/75">
            Log in to follow the live match, predict overs, and join fan chat.
          </p>
        </div>

        <div className="p-6 sm:p-7">
          {error && (
            <div
              role="alert"
              className="mb-5 flex items-start gap-2.5 rounded border border-crimson/40 bg-leather-tint p-3 text-sm text-crimson-deep"
            >
              <AlertCircle className="mt-0.5 h-4 w-4 shrink-0 text-crimson" aria-hidden="true" />
              <span>{error}</span>
            </div>
          )}

          <form onSubmit={(e) => void handleSubmit(e)} className="space-y-4" noValidate>
            <div>
              <label htmlFor="login-email" className="mb-1.5 block text-xs font-bold uppercase tracking-wider text-ink-muted">
                Email address
              </label>
              <input
                id="login-email"
                type="email"
                autoComplete="email"
                required
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                placeholder="fan@example.com"
                className="w-full rounded border border-rule-strong bg-white px-3.5 py-2.5 text-sm text-ink placeholder-ink-soft outline-none transition focus:border-turf focus:ring-2 focus:ring-turf/20"
              />
            </div>

            <div>
              <label htmlFor="login-password" className="mb-1.5 block text-xs font-bold uppercase tracking-wider text-ink-muted">
                Password
              </label>
              <input
                id="login-password"
                type="password"
                autoComplete="current-password"
                required
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                placeholder="••••••••"
                className="w-full rounded border border-rule-strong bg-white px-3.5 py-2.5 text-sm text-ink placeholder-ink-soft outline-none transition focus:border-turf focus:ring-2 focus:ring-turf/20"
              />
            </div>

            <button
              type="submit"
              disabled={isSubmitting}
              className="mt-2 inline-flex w-full cursor-pointer items-center justify-center gap-2 rounded bg-pitch px-4 py-2.5 text-sm font-bold uppercase tracking-wider text-chalk transition hover:bg-pitch-soft disabled:cursor-not-allowed disabled:opacity-60"
            >
              {isSubmitting && <Loader2 className="h-4 w-4 animate-spin" aria-hidden="true" />}
              {isSubmitting ? 'Checking pass...' : 'Enter Match Centre'}
            </button>
          </form>

          <p className="mt-6 border-t border-rule pt-4 text-center text-sm text-ink-muted">
            New to Krikbuzz Live?{' '}
            <Link to="/signup" className="font-semibold text-crimson hover:underline">
              Create a fan account
            </Link>
          </p>
        </div>
      </div>
    </main>
  );
}
