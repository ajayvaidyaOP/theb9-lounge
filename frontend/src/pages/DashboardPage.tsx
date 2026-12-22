import { useEffect, useMemo, useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { Link } from 'react-router-dom';
import {
  ResponsiveContainer, AreaChart, Area, XAxis, YAxis, Tooltip, CartesianGrid,
  PieChart, Pie, Cell, BarChart, Bar,
} from 'recharts';
import {
  IndianRupee, ReceiptText, Table2, ChefHat, Users, Package, ShieldCheck, TrendingUp, CalendarRange, Star,
  RefreshCw, WifiOff, AlertTriangle,
} from 'lucide-react';
import { apiGet, getErrorMessage } from '@/lib/api';
import { useAuthStore } from '@/stores/authStore';
import type { DashboardData } from '@/types';
import { PageHeader } from '@/components/AppLayout';
import { Card, PageLoader, StatCard, EmptyState } from '@/components/ui';
import { money, num, todayISO, dateISO } from '@/lib/format';

// Chart palette is mirrored from the "Midnight Brass" tokens in tailwind.config.js
// (kept in JS because Recharts needs raw colour values, not class names).
const VIZ = {
  gold: '#D4A35F',
  goldSoft: '#E8C48A',
  success: '#46B389',
  warning: '#E0A34A',
  error: '#E26D6D',
  info: '#6FA8DC',
  violet: '#9A86E0',
  teal: '#57B6AC',
  rose: '#D97B9B',
  surface: '#16191F',
  surfaceBorder: '#2F3542',
  grid: '#242A35',
  tick: '#9BA1AE',
  ivory: '#F5EFE3',
} as const;

const MIX_COLORS = [VIZ.gold, VIZ.teal, VIZ.info, VIZ.violet, VIZ.rose, VIZ.success];

const CHART_TOOLTIP = {
  contentStyle: {
    background: '#1B1F27',
    border: '1px solid #2F3542',
    borderRadius: 12,
    fontSize: 12,
    boxShadow: '0 12px 32px -8px rgba(0,0,0,0.7)',
  },
  labelStyle: { color: VIZ.ivory, fontWeight: 600 },
  itemStyle: { color: VIZ.tick },
};

const RANGES = [
  { id: 'today', label: 'Today' },
  { id: 'week', label: '7 days' },
  { id: 'month', label: '30 days' },
] as const;
type RangeId = (typeof RANGES)[number]['id'];

function rangeDates(id: RangeId): { from: string; to: string } {
  const to = new Date();
  const from = new Date();
  if (id === 'week') from.setDate(to.getDate() - 6);
  if (id === 'month') from.setDate(to.getDate() - 29);
  return { from: dateISO(from), to: dateISO(to) };
}

export function DashboardPage() {
  const [range, setRange] = useState<RangeId>('today');
  const { user, hasPermission, hasAny } = useAuthStore();
  const range_ = useMemo(() => rangeDates(range), [range]);

  const { data, isLoading, isError, error, refetch, isFetching, dataUpdatedAt } = useQuery<DashboardData>({
    queryKey: ['dashboard', range_],
    queryFn: () => apiGet('/dashboard', range_),
    // A failed load is almost always transient (API restarting, network blip, rate limit),
    // so retry quickly with backoff and keep polling in the background until data arrives.
    retry: 2,
    retryDelay: (attempt) => Math.min(1000 * 2 ** attempt, 5000),
    refetchInterval: (query) => (query.state.status === 'error' ? 4000 : 60000),
    refetchIntervalInBackground: true,
  });

  const canFinancials = hasPermission('REPORT_VIEW') || hasPermission('ANALYTICS_VIEW');
  const today = todayISO();

  // While the error screen is up, retry automatically every few seconds and show a
  // countdown so the user can see the dashboard is healing by itself.
  const [retryIn, setRetryIn] = useState(5);
  useEffect(() => {
    if (!isError) {
      setRetryIn(5);
      return;
    }
    setRetryIn(5);
    const tick = window.setInterval(() => setRetryIn((n) => (n <= 1 ? 0 : n - 1)), 1000);
    return () => window.clearInterval(tick);
  }, [isError, dataUpdatedAt]);

  const rangePills = (
    <div className="flex rounded-xl border border-b9-border bg-b9-surface p-1">
      {RANGES.map((r) => (
        <button
          key={r.id}
          onClick={() => setRange(r.id)}
          className={`rounded-lg px-3 py-1.5 text-xs font-medium transition ${
            range === r.id ? 'bg-b9-gold text-b9-bg' : 'text-b9-muted hover:text-b9-ivory'
          }`}
        >
          {r.label}
        </button>
      ))}
    </div>
  );

  if (isLoading) return <PageLoader />;

  // Never hide data we already have behind an error card: if a background refresh fails
  // but we still hold a previous snapshot, keep showing it (with a subtle stale notice).
  if (!data) {
    const message = isError ? getErrorMessage(error) : '';
    const looksOffline = /network|failed to fetch|unable to reach|timeout/i.test(message) || !navigator.onLine;
    return (
      <>
        <PageHeader
          eyebrow={user?.roleName ? `${user.roleName} overview` : 'Overview'}
          title="Dashboard"
          subtitle="Live snapshot of sales, floor operations and guest activity"
          actions={rangePills}
        />
        <div className="b9-card mx-auto max-w-xl p-8 text-center">
          <div className="mx-auto mb-4 flex h-12 w-12 items-center justify-center rounded-2xl border border-b9-warning/30 bg-b9-warning/10 text-b9-warning">
            {looksOffline ? <WifiOff className="h-5 w-5" /> : <AlertTriangle className="h-5 w-5" />}
          </div>
          <p className="text-sm font-semibold text-b9-ivory">
            {looksOffline ? 'Cannot reach the server' : 'Dashboard is taking a moment to load'}
          </p>
          <p className="mt-1 text-xs leading-relaxed text-b9-muted">
            {message || 'The server may still be starting up. Retrying automatically — no need to refresh.'}
          </p>
          <div className="mt-5 flex items-center justify-center gap-2">
            <button
              onClick={() => refetch()}
              disabled={isFetching}
              className="inline-flex h-9 items-center gap-2 rounded-lg bg-b9-gold-grad px-4 text-xs font-semibold text-b9-bg transition hover:brightness-110 disabled:opacity-60"
            >
              <RefreshCw className={`h-3.5 w-3.5 ${isFetching ? 'animate-spin' : ''}`} />
              {isFetching ? 'Retrying…' : 'Try again now'}
            </button>
            <span className="text-[11px] text-b9-faint">
              {isFetching ? 'Connecting…' : retryIn > 0 ? `Auto-retry in ${retryIn}s` : 'Retrying…'}
            </span>
          </div>
        </div>
      </>
    );
  }

  const k = data.kpis ?? {};
  const ops = data.operations ?? {};

  return (
    <>
      <PageHeader
        eyebrow={user?.roleName ? `${user.roleName} overview` : 'Overview'}
        title="Dashboard"
        subtitle="Live snapshot of sales, floor operations and guest activity"
        actions={rangePills}
      />

      {/* Range chip */}
      <div className="mb-4 flex flex-wrap items-center gap-2 text-[11px] text-b9-muted">
        <CalendarRange className="h-3.5 w-3.5 text-b9-gold" />
        <span>
          Showing <span className="text-b9-ivory">{data.range?.from}</span> to{' '}
          <span className="text-b9-ivory">{data.range?.to}</span>
        </span>
        <span className="text-b9-border">·</span>
        <span>Updated {new Date(data.generatedAt).toLocaleTimeString('en-IN')}</span>
        {isError && (
          <span className="inline-flex items-center gap-1.5 rounded-full border border-b9-warning/30 bg-b9-warning/10 px-2 py-0.5 text-[10px] font-medium text-b9-warning">
            <span className="h-1.5 w-1.5 animate-b9-pulse-soft rounded-full bg-b9-warning" />
            Reconnecting…
          </span>
        )}
      </div>

      {/* Financial KPIs */}
      {canFinancials && (
        <div className="mb-4 grid gap-3 sm:grid-cols-2 xl:grid-cols-4">
          <StatCard
            label="Gross Sales"
            value={money(k.grossSales)}
            sub={`Paid ${money(k.paidSales)} · Net ${money(k.netSales)}`}
            icon={<IndianRupee className="h-5 w-5" />}
            accent="gold"
          />
          <StatCard
            label="Orders"
            value={num(k.orderCount)}
            sub={`${num(k.cancelledOrders)} cancelled · Avg ticket ${money(k.avgTicket)}`}
            icon={<ReceiptText className="h-5 w-5" />}
            accent="blue"
          />
          <StatCard
            label="Discounts & Taxes"
            value={money(k.discounts)}
            sub={`GST collected ${money(k.taxes)}`}
            icon={<TrendingUp className="h-5 w-5" />}
            accent="amber"
          />
          <StatCard
            label="Expenses"
            value={money(k.expenses)}
            sub={`Refunds ${money(k.refunds)} · Est. profit ${money(k.grossProfitEstimate)}`}
            icon={<IndianRupee className="h-5 w-5" />}
            accent="green"
          />
        </div>
      )}

      {/* Operations KPIs */}
      <div className="mb-4 grid gap-3 sm:grid-cols-2 xl:grid-cols-4">
        <StatCard
          label="Floor Occupancy"
          value={`${ops.occupancyPercent ?? 0}%`}
          sub={`${num(ops.occupiedTables)} of ${num(ops.totalTables)} tables occupied`}
          icon={<Table2 className="h-5 w-5" />}
          accent="gold"
        />
        <StatCard
          label="Open Orders"
          value={num(ops.openOrders)}
          sub={`${num(ops.liveKitchen)} orders in kitchen · ${num(ops.activeSessions)} QR sessions`}
          icon={<ChefHat className="h-5 w-5" />}
          accent="amber"
        />
        <StatCard
          label="Reservations"
          value={num(ops.todayReservations)}
          sub={`${num(ops.upcomingReservations)} upcoming in 7 days`}
          icon={<CalendarRange className="h-5 w-5" />}
          accent="blue"
        />
        <StatCard
          label="Guests & Loyalty"
          value={num(data.customers?.total)}
          sub={`${num(data.customers?.vip)} VIP members · ${num(data.feedback?.total)} feedback entries`}
          icon={<Users className="h-5 w-5" />}
          accent="green"
        />
      </div>

      {/* Charts */}
      {canFinancials && (
        <div className="mb-4 grid gap-4 xl:grid-cols-3">
          <Card title="Sales Trend" className="xl:col-span-2">
            <div className="h-72 p-4">
              {(data.salesTrend ?? []).length > 0 ? (
                <ResponsiveContainer width="100%" height="100%">
                  <AreaChart data={data.salesTrend} margin={{ top: 6, right: 10, bottom: 0, left: -12 }}>
                    <defs>
                      <linearGradient id="salesFill" x1="0" y1="0" x2="0" y2="1">
                        <stop offset="0%" stopColor={VIZ.gold} stopOpacity={0.5} />
                        <stop offset="100%" stopColor={VIZ.gold} stopOpacity={0.02} />
                      </linearGradient>
                    </defs>
                    <CartesianGrid stroke={VIZ.grid} strokeDasharray="3 3" vertical={false} />
                    <XAxis dataKey="date" tick={{ fill: VIZ.tick, fontSize: 11 }} tickFormatter={(d) => String(d).slice(5)} axisLine={false} tickLine={false} />
                    <YAxis tick={{ fill: VIZ.tick, fontSize: 11 }} axisLine={false} tickLine={false} tickFormatter={(v) => `₹${(Number(v) / 1000).toFixed(0)}k`} />
                    <Tooltip
                      {...CHART_TOOLTIP}
                      formatter={(v: number, name: string) => [name === 'sales' ? money(v) : v, name === 'sales' ? 'Sales' : 'Orders']}
                    />
                    <Area type="monotone" dataKey="sales" stroke={VIZ.gold} strokeWidth={2.2} fill="url(#salesFill)" activeDot={{ r: 4, fill: VIZ.goldSoft, stroke: VIZ.surface, strokeWidth: 2 }} dot={{ r: 3, fill: VIZ.gold, strokeWidth: 0 }} />
                  </AreaChart>
                </ResponsiveContainer>
              ) : (
                <EmptyState title="No sales in this period" hint="Sales trend will populate as orders are placed and paid." />
              )}
            </div>
          </Card>

          <Card title="Payment Mix">
            <div className="h-72 p-4">
              {(data.paymentMix ?? []).length > 0 ? (
                <ResponsiveContainer width="100%" height="100%">
                  <PieChart>
                    <Pie data={data.paymentMix} dataKey="amount" nameKey="mode" innerRadius={54} outerRadius={86} paddingAngle={3} stroke={VIZ.surface} strokeWidth={2}>
                      {data.paymentMix.map((_, i) => (
                        <Cell key={i} fill={MIX_COLORS[i % MIX_COLORS.length]} />
                      ))}
                    </Pie>
                    <Tooltip
                      {...CHART_TOOLTIP}
                      formatter={(v: number, n: string) => [money(v), String(n).replace(/_/g, ' ')]}
                    />
                  </PieChart>
                </ResponsiveContainer>
              ) : (
                <EmptyState title="No payments recorded" hint="Payment mode split appears here once bills are settled." />
              )}
            </div>
            {(data.paymentMix ?? []).length > 0 && (
              <div className="flex flex-wrap gap-2 border-t border-b9-border px-4 py-3">
                {data.paymentMix.map((m, i) => (
                  <span key={m.mode} className="flex items-center gap-1.5 text-[11px] text-b9-muted">
                    <span className="h-2 w-2 rounded-full" style={{ background: MIX_COLORS[i % MIX_COLORS.length] }} />
                    {String(m.mode).replace(/_/g, ' ')} · {money(m.amount, { compact: true })}
                  </span>
                ))}
              </div>
            )}
          </Card>
        </div>
      )}

      {/* Best sellers + station split + quick links */}
      <div className="grid gap-4 xl:grid-cols-3">
        {canFinancials && (
          <Card title="Best Sellers" className="xl:col-span-2">
            <div className="h-72 p-4">
              {(data.bestSellers ?? []).length > 0 ? (
                <ResponsiveContainer width="100%" height="100%">
                  <BarChart data={data.bestSellers.slice(0, 8)} margin={{ top: 6, right: 10, bottom: 0, left: -6 }} layout="vertical">
                    <CartesianGrid stroke={VIZ.grid} strokeDasharray="3 3" horizontal={false} />
                    <XAxis type="number" tick={{ fill: VIZ.tick, fontSize: 11 }} axisLine={false} tickLine={false} />
                    <YAxis type="category" dataKey="name" width={130} tick={{ fill: VIZ.ivory, fontSize: 11 }} axisLine={false} tickLine={false} />
                    <Tooltip
                      {...CHART_TOOLTIP}
                      formatter={(v: number) => [money(v), 'Revenue']}
                    />
                    <Bar dataKey="revenue" fill={VIZ.gold} radius={[0, 6, 6, 0]} barSize={14} />
                  </BarChart>
                </ResponsiveContainer>
              ) : (
                <EmptyState title="No item sales yet" hint="Your top-selling dishes and drinks will be ranked here." icon={<Star className="h-6 w-6" />} />
              )}
            </div>
          </Card>
        )}

        <div className="space-y-4">
          <Card title="Inventory & Security">
            <div className="space-y-3 p-4">
              <div className="flex items-center justify-between rounded-lg bg-b9-surface2/60 px-3 py-2.5">
                <span className="flex items-center gap-2 text-xs text-b9-muted">
                  <Package className="h-4 w-4 text-b9-warning" /> Stock valuation
                </span>
                <span className="text-sm font-semibold text-b9-ivory">{money(data.inventory?.stockValue, { compact: true })}</span>
              </div>
              <div className="flex items-center justify-between rounded-lg bg-b9-surface2/60 px-3 py-2.5">
                <span className="flex items-center gap-2 text-xs text-b9-muted">
                  <Package className="h-4 w-4 text-b9-error" /> Low stock items
                </span>
                <span className="text-sm font-semibold text-b9-ivory">{num(data.inventory?.lowStockCount)}</span>
              </div>
              <div className="flex items-center justify-between rounded-lg bg-b9-surface2/60 px-3 py-2.5">
                <span className="flex items-center gap-2 text-xs text-b9-muted">
                  <ShieldCheck className="h-4 w-4 text-b9-success" /> QR verifications
                </span>
                <span className="text-sm font-semibold text-b9-ivory">
                  {num(data.qrSecurity?.verificationsSuccess)}{' '}
                  <span className="text-[11px] font-normal text-b9-error">
                    {data.qrSecurity?.verificationsDenied ? `(${num(data.qrSecurity.verificationsDenied)} denied)` : ''}
                  </span>
                </span>
              </div>
            </div>
          </Card>

          <Card title="Quick Actions">
            <div className="grid grid-cols-2 gap-2 p-4">
              {[
                { to: '/tables', label: 'Floor Plan', icon: <Table2 className="h-4 w-4" />, perms: ['FLOOR_VIEW'] },
                { to: '/orders', label: 'Orders', icon: <ReceiptText className="h-4 w-4" />, perms: ['ORDER_VIEW', 'ORDER_CREATE'] },
                { to: '/reservations', label: 'New Booking', icon: <CalendarRange className="h-4 w-4" />, perms: ['RESERVATION_VIEW'] },
                { to: '/billing', label: 'Billing', icon: <IndianRupee className="h-4 w-4" />, perms: ['BILLING_MANAGE', 'PAYMENT_MANAGE'] },
                { to: '/qr-codes', label: 'QR Codes', icon: <Star className="h-4 w-4" />, perms: ['QR_MANAGE'] },
                { to: '/reports', label: 'Reports', icon: <TrendingUp className="h-4 w-4" />, perms: ['REPORT_VIEW', 'ANALYTICS_VIEW'] },
              ]
                // Only show shortcuts the signed-in role can actually open — otherwise the
                // button leads straight to the "You don't have permission" screen.
                .filter((q) => hasAny(...q.perms))
                .map((q) => (
                  <Link
                    key={q.to + q.label}
                    to={q.to}
                    className="group flex items-center gap-2.5 rounded-xl border border-b9-border/80 bg-b9-surface2/50 px-3 py-2.5 text-xs font-medium text-b9-ivory transition duration-150 hover:-translate-y-px hover:border-b9-gold/45 hover:bg-b9-gold/[0.06] hover:text-b9-gold"
                  >
                    <span className="flex h-7 w-7 shrink-0 items-center justify-center rounded-lg bg-b9-bg/70 text-b9-gold transition group-hover:bg-b9-gold/15">
                      {q.icon}
                    </span>
                    <span className="truncate">{q.label}</span>
                  </Link>
                ))}
            </div>
          </Card>
        </div>
      </div>
      <p className="mt-6 text-center text-[11px] text-b9-muted/60">
        {today} · THE B9 Lounge — Premium Hospitality Management System
      </p>
    </>
  );
}
