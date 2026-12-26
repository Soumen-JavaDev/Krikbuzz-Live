import { useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { LogOut, Menu, ShieldCheck, User as UserIcon, X } from 'lucide-react';
import { useAuth } from '../context/AuthContext';

export function Navbar() {
  const { user, logout } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [mobileOpen, setMobileOpen] = useState(false);

  async function handleLogout() {
    await logout();
    setMobileOpen(false);
    navigate('/');
  }

  const isActive = (path: string) => location.pathname === path;

  return (
    <header className="sticky top-0 z-40 border-b-2 border-brass bg-pitch text-chalk">
      <div className="mx-auto flex h-14 max-w-7xl items-center justify-between px-4 sm:px-6">
        <Link
          to="/"
          className="flex items-center gap-2.5 transition hover:opacity-90"
          aria-label="Krikbuzz Live home"
        >
          <span className="flex h-8 w-8 items-center justify-center rounded-full bg-crimson ring-2 ring-chalk/25">
            <svg viewBox="0 0 24 24" className="h-5 w-5" aria-hidden="true">
              <circle cx="12" cy="12" r="9" fill="#B83227" />
              <path
                d="M6 6 C10 10, 14 14, 18 18"
                stroke="#F7F3EA"
                strokeWidth="1.6"
                strokeDasharray="2 2"
                fill="none"
                strokeLinecap="round"
              />
            </svg>
          </span>
          <span className="flex items-baseline gap-1.5">
            <span className="font-display text-2xl font-extrabold uppercase tracking-wide text-chalk">
              Krikbuzz
            </span>
            <span className="inline-flex items-center gap-1 rounded bg-crimson px-1.5 py-0.5 font-mono text-[10px] font-bold uppercase tracking-widest text-chalk">
              <span className="h-1.5 w-1.5 rounded-full bg-chalk animate-live-dot" aria-hidden="true" />
              Live
            </span>
          </span>
        </Link>

        <nav className="hidden items-center gap-1 md:flex" aria-label="Main navigation">
          <Link
            to="/"
            className={`px-3 py-1.5 text-xs font-semibold uppercase tracking-wider transition ${
              isActive('/') ? 'border-b-2 border-brass text-chalk' : 'text-chalk/75 hover:text-chalk'
            }`}
          >
            Edition
          </Link>

          {user ? (
            <>
              <Link
                to="/dashboard"
                className={`px-3 py-1.5 text-xs font-semibold uppercase tracking-wider transition ${
                  isActive('/dashboard')
                    ? 'border-b-2 border-brass text-chalk'
                    : 'text-chalk/75 hover:text-chalk'
                }`}
              >
                Match Centre
              </Link>
              <div className="ml-3 flex items-center gap-3 border-l border-chalk/20 pl-4">
                <div className="flex items-center gap-2 text-xs">
                  <span className="flex h-6 w-6 items-center justify-center rounded-full bg-pitch-soft text-brass ring-1 ring-chalk/15">
                    {user.role === 'ADMIN' ? (
                      <ShieldCheck className="h-3.5 w-3.5" aria-hidden="true" />
                    ) : (
                      <UserIcon className="h-3.5 w-3.5 text-chalk" aria-hidden="true" />
                    )}
                  </span>
                  <span className="font-semibold text-chalk">{user.name}</span>
                  <span
                    className={`rounded px-1.5 py-0.5 font-mono text-[10px] font-bold uppercase tracking-wider ${
                      user.role === 'ADMIN'
                        ? 'bg-brass text-pitch'
                        : 'bg-pitch-soft text-chalk/85 ring-1 ring-chalk/20'
                    }`}
                  >
                    {user.role}
                  </span>
                </div>
                <button
                  type="button"
                  onClick={() => void handleLogout()}
                  className="inline-flex cursor-pointer items-center gap-1.5 rounded border border-chalk/25 px-2.5 py-1 text-xs font-semibold uppercase tracking-wider text-chalk/85 transition hover:border-chalk hover:bg-pitch-soft hover:text-chalk"
                >
                  <LogOut className="h-3 w-3" aria-hidden="true" />
                  Exit
                </button>
              </div>
            </>
          ) : (
            <div className="ml-3 flex items-center gap-2">
              <Link
                to="/login"
                className="rounded px-3 py-1.5 text-xs font-semibold uppercase tracking-wider text-chalk/85 transition hover:bg-pitch-soft hover:text-chalk"
              >
                Log in
              </Link>
              <Link
                to="/signup"
                className="rounded bg-brass px-3.5 py-1.5 text-xs font-bold uppercase tracking-wider text-pitch transition hover:bg-brass/90"
              >
                Join Stand
              </Link>
            </div>
          )}
        </nav>

        <button
          type="button"
          className="inline-flex cursor-pointer items-center justify-center rounded p-1.5 text-chalk hover:bg-pitch-soft md:hidden"
          onClick={() => setMobileOpen((open) => !open)}
          aria-expanded={mobileOpen}
          aria-label="Toggle navigation menu"
        >
          {mobileOpen ? <X className="h-5 w-5" /> : <Menu className="h-5 w-5" />}
        </button>
      </div>

      {mobileOpen && (
        <nav className="border-t border-chalk/15 bg-pitch px-4 py-3 md:hidden" aria-label="Mobile navigation">
          <div className="flex flex-col gap-1">
            <Link
              to="/"
              onClick={() => setMobileOpen(false)}
              className="rounded px-3 py-2 text-xs font-semibold uppercase tracking-wider text-chalk/90 hover:bg-pitch-soft"
            >
              Edition
            </Link>
            {user ? (
              <>
                <Link
                  to="/dashboard"
                  onClick={() => setMobileOpen(false)}
                  className="rounded px-3 py-2 text-xs font-semibold uppercase tracking-wider text-chalk/90 hover:bg-pitch-soft"
                >
                  Match Centre
                </Link>
                <div className="my-2 flex items-center justify-between border-t border-chalk/15 pt-3">
                  <div>
                    <p className="text-sm font-semibold text-chalk">{user.name}</p>
                    <p className="text-xs text-chalk/65">{user.email}</p>
                  </div>
                  <span className="rounded bg-brass px-2 py-0.5 font-mono text-[10px] font-bold text-pitch">
                    {user.role}
                  </span>
                </div>
                <button
                  type="button"
                  onClick={() => void handleLogout()}
                  className="flex cursor-pointer items-center justify-center gap-2 rounded border border-chalk/25 px-3 py-2 text-xs font-semibold uppercase tracking-wider text-chalk hover:bg-pitch-soft"
                >
                  <LogOut className="h-3.5 w-3.5" aria-hidden="true" />
                  Exit
                </button>
              </>
            ) : (
              <div className="mt-2 flex flex-col gap-2 border-t border-chalk/15 pt-3">
                <Link
                  to="/login"
                  onClick={() => setMobileOpen(false)}
                  className="rounded border border-chalk/25 px-3 py-2 text-center text-xs font-semibold uppercase tracking-wider text-chalk hover:bg-pitch-soft"
                >
                  Log in
                </Link>
                <Link
                  to="/signup"
                  onClick={() => setMobileOpen(false)}
                  className="rounded bg-brass px-3 py-2 text-center text-xs font-bold uppercase tracking-wider text-pitch"
                >
                  Join Stand
                </Link>
              </div>
            )}
          </div>
        </nav>
      )}
    </header>
  );
}
