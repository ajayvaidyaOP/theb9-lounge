import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { useMutation } from '@tanstack/react-query';
import { Eye, EyeOff, Lock, User as UserIcon, ArrowRight, Sparkles } from 'lucide-react';
import { apiPost, getErrorMessage } from '@/lib/api';
import { useAuthStore } from '@/stores/authStore';
import type { AuthResponse } from '@/types';
import { Button } from '@/components/ui';

const DEMO_ACCOUNTS = [
  { username: 'owner', password: 'B9@Owner2025', label: 'Owner — full access' },
  { username: 'manager', password: 'B9@Staff2025', label: 'General Manager' },
  { username: 'waiter1', password: 'B9@Staff2025', label: 'Waiter' },
  { username: 'kitchen1', password: 'B9@Staff2025', label: 'Kitchen' },
  { username: 'bar1', password: 'B9@Staff2025', label: 'Bar' },
  { username: 'cashier', password: 'B9@Staff2025', label: 'Cashier' },
];

export function LoginPage() {
  const navigate = useNavigate();
  const setSession = useAuthStore((s) => s.setSession);
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const login = useMutation({
    // Credentials are passed explicitly (not read from state) so the demo quick-login
    // buttons work even though setUsername/setPassword have not re-rendered yet.
    mutationFn: (creds: { username: string; password: string }) =>
      apiPost<AuthResponse>('/auth/login', { username: creds.username.trim(), password: creds.password }),
    onSuccess: (data) => {
      setSession(data);
      navigate('/', { replace: true });
    },
    onError: (err) => setError(getErrorMessage(err)),
  });

  function submit(e: React.FormEvent) {
    e.preventDefault();
    setError(null);
    if (!username.trim() || !password) {
      setError('Enter your username and password.');
      return;
    }
    login.mutate({ username, password });
  }

  function quickLogin(u: string, p: string) {
    setUsername(u);
    setPassword(p);
    setError(null);
    login.mutate({ username: u, password: p });
  }

  return (
    <div className="grid min-h-screen lg:grid-cols-[1.12fr_1fr]">
      {/* Brand panel */}
      <div className="relative hidden overflow-hidden bg-b9-bgDeep lg:block">
        <div className="absolute inset-0 bg-b9-radial" />
        <div className="absolute inset-0 opacity-[0.045] [background-image:linear-gradient(rgba(245,239,227,0.9)_1px,transparent_1px),linear-gradient(90deg,rgba(245,239,227,0.9)_1px,transparent_1px)] [background-size:64px_64px]" />
        <div className="absolute -left-24 top-1/3 h-72 w-72 rounded-full bg-b9-gold/10 blur-3xl" />
        <div className="absolute -bottom-20 right-0 h-80 w-80 rounded-full bg-b9-olive/40 blur-3xl" />
        <div className="relative flex h-full flex-col justify-between p-12">
          <div className="flex items-center gap-3">
            <div className="flex h-12 w-12 items-center justify-center rounded-2xl border border-b9-gold/50 bg-b9-gold-grad font-display text-2xl font-bold text-b9-bg shadow-[0_6px_24px_-6px_rgba(212,163,95,0.7)]">
              B9
            </div>
            <div>
              <p className="font-display text-2xl font-semibold tracking-wide text-b9-ivory">THE B9 LOUNGE</p>
              <p className="text-[10px] font-medium uppercase tracking-[0.24em] text-b9-gold/80">Premium Hospitality Management</p>
            </div>
          </div>

          <div className="max-w-lg">
            <p className="b9-eyebrow flex items-center gap-2">
              <span className="h-1 w-1 rounded-full bg-b9-gold" />
              Koregaon Park · Pune
            </p>
            <h1 className="mt-4 font-display text-[52px] font-semibold leading-[1.06] text-b9-ivory">
              One suite for every <span className="b9-gold-text">table, ticket and transaction.</span>
            </h1>
            <p className="mt-6 max-w-md text-sm leading-relaxed text-b9-muted">
              QR table ordering with geofenced verification, live kitchen and bar displays, split billing with GST
              compliance, a full CRM and loyalty engine, inventory with purchase orders, and role-based analytics —
              engineered for the floor as much as the back office.
            </p>
            <div className="mt-9 grid grid-cols-3 gap-3">
              {[
                ['QR Ordering', 'Anti-sharing proofs'],
                ['Live KDS / Bar', 'Realtime tickets'],
                ['GST Billing', 'Split & settled'],
              ].map(([t, s]) => (
                <div
                  key={t}
                  className="rounded-xl border border-b9-border/70 bg-b9-surface/60 p-3.5 backdrop-blur transition hover:border-b9-gold/40"
                >
                  <p className="text-xs font-semibold text-b9-gold">{t}</p>
                  <p className="mt-1 text-[11px] leading-relaxed text-b9-muted">{s}</p>
                </div>
              ))}
            </div>
          </div>

          <p className="text-[11px] text-b9-faint">
            © {new Date().getFullYear()} THE B9 LOUNGE · Hospitality OS v1.0
          </p>
        </div>
      </div>

      {/* Form panel */}
      <div className="relative flex items-center justify-center px-6 py-12">
        <div className="pointer-events-none absolute inset-x-0 top-0 h-56 bg-[radial-gradient(circle_at_50%_-20%,rgba(212,163,95,0.14),transparent_65%)] lg:hidden" />
        <div className="relative w-full max-w-sm">
          <div className="mb-8 lg:hidden">
            <div className="flex items-center gap-3">
              <div className="flex h-11 w-11 items-center justify-center rounded-xl border border-b9-gold/50 bg-b9-gold-grad font-display text-xl font-bold text-b9-bg">
                B9
              </div>
              <div>
                <p className="font-display text-lg font-semibold text-b9-ivory">THE B9 LOUNGE</p>
                <p className="text-[10px] uppercase tracking-[0.18em] text-b9-gold/80">Hospitality OS</p>
              </div>
            </div>
          </div>

          <p className="b9-eyebrow flex items-center gap-2">
            <span className="h-1 w-1 rounded-full bg-b9-gold" />
            Staff access
          </p>
          <h2 className="mt-2 font-display text-[34px] font-semibold leading-tight text-b9-ivory">Welcome back</h2>
          <p className="mt-1 text-sm text-b9-muted">Sign in with your B9 Lounge staff credentials.</p>

          <form onSubmit={submit} className="mt-8 space-y-4">
            <div>
              <label className="b9-label">Username</label>
              <div className="relative">
                <UserIcon className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-b9-faint" />
                <input
                  className="b9-input h-11 pl-9"
                  placeholder="owner"
                  autoComplete="username"
                  value={username}
                  onChange={(e) => setUsername(e.target.value)}
                />
              </div>
            </div>

            <div>
              <label className="b9-label">Password</label>
              <div className="relative">
                <Lock className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-b9-faint" />
                <input
                  className="b9-input h-11 pl-9 pr-10"
                  type={showPassword ? 'text' : 'password'}
                  placeholder="••••••••"
                  autoComplete="current-password"
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                />
                <button
                  type="button"
                  onClick={() => setShowPassword((s) => !s)}
                  aria-label={showPassword ? 'Hide password' : 'Show password'}
                  className="absolute right-3 top-1/2 -translate-y-1/2 text-b9-muted transition hover:text-b9-ivory"
                >
                  {showPassword ? <EyeOff className="h-4 w-4" /> : <Eye className="h-4 w-4" />}
                </button>
              </div>
            </div>

            {error && (
              <div className="rounded-lg border border-b9-error/35 bg-b9-error/10 px-3 py-2 text-xs leading-relaxed text-b9-error">
                {error}
              </div>
            )}

            <Button type="submit" size="lg" className="w-full" loading={login.isPending} icon={<ArrowRight className="h-4 w-4" />}>
              Sign in
            </Button>
          </form>

          <div className="mt-9">
            <div className="flex items-center gap-2 text-[10px] font-semibold uppercase tracking-[0.18em] text-b9-muted">
              <Sparkles className="h-3.5 w-3.5 text-b9-gold" />
              <span>Demo accounts (seeded)</span>
            </div>
            <div className="mt-3 grid grid-cols-2 gap-2">
              {DEMO_ACCOUNTS.map((a) => (
                <button
                  key={a.username}
                  type="button"
                  onClick={() => quickLogin(a.username, a.password)}
                  disabled={login.isPending}
                  className="group rounded-lg border border-b9-border/80 bg-b9-surface px-3 py-2 text-left text-xs transition duration-150 hover:border-b9-gold/45 hover:bg-b9-surface2 disabled:opacity-50"
                >
                  <p className="font-medium text-b9-ivory transition group-hover:text-b9-gold">{a.username}</p>
                  <p className="text-[10px] text-b9-muted">{a.label}</p>
                </button>
              ))}
            </div>
            <p className="mt-4 text-[11px] leading-relaxed text-b9-muted/80">
              Guest ordering: open the QR code flow from <span className="text-b9-ivory">QR Codes</span> after signing in, or visit{' '}
              <a href="/order" className="text-b9-gold hover:underline">
                /order
              </a>
              .
            </p>
          </div>
        </div>
      </div>
    </div>
  );
}
