import { useMemo, useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { Link } from 'react-router-dom';
import {
  ResponsiveContainer, AreaChart, Area, XAxis, YAxis, Tooltip, CartesianGrid,
  PieChart, Pie, Cell, BarChart, Bar,
} from 'recharts';
import {
  IndianRupee, ReceiptText, Table2, ChefHat, Users, Package, ShieldCheck, TrendingUp, CalendarRange, Star,
} from 'lucide-react';
import { apiGet } from '@/lib/api';
import { useAuthStore } from '@/stores/authStore';
import type { DashboardData } from '@/types';
import { PageHeader } from '@/components/AppLayout';
import { Card, PageLoader, StatCard, EmptyState } from '@/components/ui';
import { money, num, todayISO, dateISO } from '@/lib/format';

const MIX_COLORS = ['#C49A56', '#3D9B75', '#D69B42', '#8B7BD8', '#D45B5B', '#4A9EBF'];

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

  const { data, isLoading, isError, refetch } = useQuery<DashboardData>({
    queryKey: ['dashboard', range_],
    queryFn: () => apiGet('/dashboard', range_),
    refetchInterval: 60000,
  });

  const canFinancials = hasPermission('REPORT_VIEW') || hasPermission('ANALYTICS_VIEW');
  const today = todayISO();

  if (isLoading) return <PageLoader />;

  if (isError || !data) {
    return (
      <div className="b9-card p-8 text-center">
        <p className="text-sm text-b9-muted">Dashboard could not be loaded.</p>
        <button onClick={() => refetch()} className="mt-3 text-xs text-b9-gold hover:underline">
          Try again
        </button>
      </div>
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
        actions={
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
        }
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
                        <stop offset="0%" stopColor="#C49A56" stopOpacity={0.45} />
                        <stop offset="100%" stopColor="#C49A56" stopOpacity={0.02} />
                      </linearGradient>
                    </defs>
                    <CartesianGrid stroke="#33383F" strokeDasharray="3 3" vertical={false} />
                    <XAxis dataKey="date" tick={{ fill: '#A6A6A6', fontSize: 11 }} tickFormatter={(d) => String(d).slice(5)} axisLine={false} tickLine={false} />
                    <YAxis tick={{ fill: '#A6A6A6', fontSize: 11 }} axisLine={false} tickLine={false} tickFormatter={(v) => `₹${(Number(v) / 1000).toFixed(0)}k`} />
                    <Tooltip
                      contentStyle={{ background: '#202329', border: '1px solid #33383F', borderRadius: 10, fontSize: 12 }}
                      labelStyle={{ color: '#F0E8DA' }}
                      formatter={(v: number, name: string) => [name === 'sales' ? money(v) : v, name === 'sales' ? 'Sales' : 'Orders']}
                    />
                    <Area type="monotone" dataKey="sales" stroke="#C49A56" strokeWidth={2} fill="url(#salesFill)" />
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
                    <Pie data={data.paymentMix} dataKey="amount" nameKey="mode" innerRadius={54} outerRadius={86} paddingAngle={3} stroke="none">
                      {data.paymentMix.map((_, i) => (
                        <Cell key={i} fill={MIX_COLORS[i % MIX_COLORS.length]} />
                      ))}
                    </Pie>
                    <Tooltip
                      contentStyle={{ background: '#202329', border: '1px solid #33383F', borderRadius: 10, fontSize: 12 }}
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
                    <CartesianGrid stroke="#33383F" strokeDasharray="3 3" horizontal={false} />
                    <XAxis type="number" tick={{ fill: '#A6A6A6', fontSize: 11 }} axisLine={false} tickLine={false} />
                    <YAxis type="category" dataKey="name" width={130} tick={{ fill: '#F0E8DA', fontSize: 11 }} axisLine={false} tickLine={false} />
                    <Tooltip
                      contentStyle={{ background: '#202329', border: '1px solid #33383F', borderRadius: 10, fontSize: 12 }}
                      formatter={(v: number) => [money(v), 'Revenue']}
                    />
                    <Bar dataKey="revenue" fill="#C49A56" radius={[0, 6, 6, 0]} barSize={14} />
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
                { to: '/tables', label: 'Floor Plan', perms: ['FLOOR_VIEW'] },
                { to: '/orders', label: 'Orders', perms: ['ORDER_VIEW', 'ORDER_CREATE'] },
                { to: '/reservations', label: 'New Booking', perms: ['RESERVATION_VIEW'] },
                { to: '/billing', label: 'Billing', perms: ['BILLING_MANAGE', 'PAYMENT_MANAGE'] },
                { to: '/qr-codes', label: 'QR Codes', perms: ['QR_MANAGE'] },
                { to: '/reports', label: 'Reports', perms: ['REPORT_VIEW', 'ANALYTICS_VIEW'] },
              ]
                // Only show shortcuts the signed-in role can actually open — otherwise the
                // button leads straight to the "You don't have permission" screen.
                .filter((q) => hasAny(...q.perms))
                .map((q) => (
                  <Link
                    key={q.to + q.label}
                    to={q.to}
                    className="rounded-lg border border-b9-border bg-b9-surface2/50 px-3 py-2 text-center text-xs font-medium text-b9-ivory transition hover:border-b9-gold/50 hover:text-b9-gold"
                  >
                    {q.label}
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
