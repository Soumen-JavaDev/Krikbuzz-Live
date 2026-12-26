import { useState, type FormEvent } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { AlertCircle, Loader2, UserPlus } from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { ApiError } from '../lib/api';

export function SignupPage() {
  const { signup } = useAuth();
  const navigate = useNavigate();

  const [name, setName] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});
  const [isSubmitting, setIsSubmitting] = useState(false);

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setError(null);
    setFieldErrors({});
    setIsSubmitting(true);

    try {
      await signup({ name: name.trim(), email: email.trim(), password });
      navigate('/dashboard', { replace: true });
    } catch (err) {
      if (err instanceof ApiError) {
        setError(err.message);
        if (err.fieldErrors) {
          setFieldErrors(err.fieldErrors);
        }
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
            <UserPlus className="h-4 w-4" aria-hidden="true" />
            <span className="font-mono text-[11px] font-bold uppercase tracking-[0.18em]">Fan Registration</span>
          </div>
          <h1 className="mt-1 font-display text-3xl font-extrabold uppercase tracking-wide">
            Join The Stand
          </h1>
          <p className="mt-0.5 text-xs text-chalk/75">
            Sign up as a fan. Admin privileges are enforced server-side.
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
              <label htmlFor="signup-name" className="mb-1.5 block text-xs font-bold uppercase tracking-wider text-ink-muted">
                Full name
              </label>
              <input
                id="signup-name"
                type="text"
                autoComplete="name"
                required
                value={name}
                onChange={(e) => setName(e.target.value)}
                placeholder="Virat Fan"
                aria-invalid={Boolean(fieldErrors.name)}
                className="w-full rounded border border-rule-strong bg-white px-3.5 py-2.5 text-sm text-ink placeholder-ink-soft outline-none transition focus:border-turf focus:ring-2 focus:ring-turf/20"
              />
              {fieldErrors.name && (
                <p className="mt-1 text-xs font-medium text-crimson">{fieldErrors.name}</p>
              )}
            </div>

            <div>
              <label htmlFor="signup-email" className="mb-1.5 block text-xs font-bold uppercase tracking-wider text-ink-muted">
                Email address
              </label>
              <input
                id="signup-email"
                type="email"
                autoComplete="email"
                required
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                placeholder="fan@example.com"
                aria-invalid={Boolean(fieldErrors.email)}
                className="w-full rounded border border-rule-strong bg-white px-3.5 py-2.5 text-sm text-ink placeholder-ink-soft outline-none transition focus:border-turf focus:ring-2 focus:ring-turf/20"
              />
              {fieldErrors.email && (
                <p className="mt-1 text-xs font-medium text-crimson">{fieldErrors.email}</p>
              )}
            </div>

            <div>
              <label htmlFor="signup-password" className="mb-1.5 block text-xs font-bold uppercase tracking-wider text-ink-muted">
                Password
              </label>
              <input
                id="signup-password"
                type="password"
                autoComplete="new-password"
                required
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                placeholder="At least 8 characters"
                aria-invalid={Boolean(fieldErrors.password)}
                className="w-full rounded border border-rule-strong bg-white px-3.5 py-2.5 text-sm text-ink placeholder-ink-soft outline-none transition focus:border-turf focus:ring-2 focus:ring-turf/20"
              />
              {fieldErrors.password && (
                <p className="mt-1 text-xs font-medium text-crimson">{fieldErrors.password}</p>
              )}
            </div>

            <button
              type="submit"
              disabled={isSubmitting}
              className="mt-2 inline-flex w-full cursor-pointer items-center justify-center gap-2 rounded bg-turf px-4 py-2.5 text-sm font-bold uppercase tracking-wider text-chalk transition hover:bg-turf-deep disabled:cursor-not-allowed disabled:opacity-60"
            >
              {isSubmitting && <Loader2 className="h-4 w-4 animate-spin" aria-hidden="true" />}
              {isSubmitting ? 'Issuing pass...' : 'Create Fan Account'}
            </button>
          </form>

          <p className="mt-6 border-t border-rule pt-4 text-center text-sm text-ink-muted">
            Already have a pass?{' '}
            <Link to="/login" className="font-semibold text-crimson hover:underline">
              Log in
            </Link>
          </p>
        </div>
      </div>
    </main>
  );
}
