import { useQuery } from '@tanstack/react-query';
import { Link } from 'react-router-dom';
import {
  BarChart3, Users, Crown, Star, TrendingUp, AlertTriangle, UserPlus, Moon, RefreshCw,
} from 'lucide-react';
import { apiGet, getErrorMessage } from '@/lib/api';
import { useAuthStore } from '@/stores/authStore';
import type { CrmAnalytics } from '@/types';
import { PageHeader } from '@/components/AppLayout';
import { Badge, Button, Card, EmptyState, PageLoader, StatCard } from '@/components/ui';
import { money, num, smartLabel } from '@/lib/format';
import { useQueryClient } from '@tanstack/react-query';

const SEGMENT_ORDER = ['VIP', 'FREQUENT', 'REGULAR', 'NEW', 'DORMANT'];

/**
 * CRM RFM / CLV dashboard: segment mix, visit distribution, at-risk guests and top
 * customers ranked by customer lifetime value.
 */
export function CrmAnalyticsPage() {
  const queryClient = useQueryClient();
  const { hasPermission } = useAuthStore();
  const canView = hasPermission('CUSTOMER_VIEW');
  const { data, isLoading, isError, error, refetch, isFetching } = useQuery<CrmAnalytics>({
    queryKey: ['crm-analytics'],
    queryFn: () => apiGet<CrmAnalytics>('/crm/analytics'),
    // Without CUSTOMER_VIEW the endpoint always answers 403 — don't hammer it.
    enabled: canView,
    // Auto-heal transient failures while the error card is visible.
    refetchInterval: (q) => (q.state.status === 'error' && (q.state.error as { status?: number } | null)?.status !== 403 ? 4000 : false),
  });

  const totalSegments = Object.values(data?.segmentDistribution ?? {}).reduce((s, n) => s + n, 0) || 1;
  const maxVisit = Math.max(1, ...(data?.visitDistribution ?? []).map((v) => v.count));

  return (
    <>
      <PageHeader
        eyebrow="Guests"
        title="Customer Analytics"
        subtitle="RFM segmentation, lifetime value and churn risk"
        actions={
          <Button variant="ghost" size="sm" icon={<RefreshCw className="h-4 w-4" />} onClick={() => queryClient.invalidateQueries({ queryKey: ['crm-analytics'] })}>
            Refresh
          </Button>
        }
      />

      {isLoading ? (
        <PageLoader />
      ) : !data ? (
        <Card>
          <div className="mx-auto max-w-md p-8 text-center">
            <div className="mx-auto mb-4 flex h-12 w-12 items-center justify-center rounded-2xl border border-b9-warning/30 bg-b9-warning/10 text-b9-warning">
              <BarChart3 className="h-5 w-5" />
            </div>
            <p className="text-sm font-semibold text-b9-ivory">
              {!canView ? 'Customer analytics needs customer-view access' : 'Analytics is taking a moment to load'}
            </p>
            <p className="mt-1 text-xs leading-relaxed text-b9-muted">
              {!canView
                ? 'Your role can run CRM actions but cannot read customer profiles. Ask an admin for the Customer View permission.'
                : isError ? getErrorMessage(error) : 'No analytics data available yet.'}
            </p>
            {canView && (
              <div className="mt-4 flex justify-center">
                <Button size="sm" variant="secondary" icon={<RefreshCw className={`h-4 w-4 ${isFetching ? 'animate-spin' : ''}`} />} loading={isFetching} onClick={() => refetch()}>
                  Try again
                </Button>
              </div>
            )}
          </div>
        </Card>
      ) : (
        <div className="space-y-4">
          <div className="grid gap-3 sm:grid-cols-2 xl:grid-cols-4">
            <StatCard label="Total guests" value={num(data.totalCustomers)} sub={`${num(data.newGuests30d)} new in 30 days`} icon={<Users className="h-5 w-5" />} />
            <StatCard label="VIP members" value={num(data.vip)} sub={`${num(data.repeat)} repeat guests`} icon={<Crown className="h-5 w-5" />} accent="gold" />
            <StatCard label="Avg lifetime value" value={money(data.avgClv, { compact: true })} sub={`avg spend ${money(data.avgSpend)}`} icon={<TrendingUp className="h-5 w-5" />} accent="green" />
            <StatCard label="At risk / dormant" value={num(data.atRisk + data.dormant)} sub="needs win-back" icon={<AlertTriangle className="h-5 w-5" />} accent="red" />
          </div>

          <div className="grid gap-4 lg:grid-cols-2">
            <Card title="Segment mix">
              <div className="space-y-3 p-4">
                {SEGMENT_ORDER.map((seg) => {
                  const count = data.segmentDistribution[seg] ?? 0;
                  const pct = Math.round((count / totalSegments) * 100);
                  return (
                    <div key={seg}>
                      <div className="mb-1 flex items-center justify-between text-xs">
                        <span className="flex items-center gap-2 text-b9-ivory">
                          <Badge status={seg} />
                        </span>
                        <span className="text-b9-muted">{count} · {pct}%</span>
                      </div>
                      <div className="h-2 overflow-hidden rounded-full bg-b9-surface2">
                        <div
                          className="h-full rounded-full bg-b9-gold transition-all"
                          style={{ width: `${pct}%` }}
                        />
                      </div>
                    </div>
                  );
                })}
              </div>
            </Card>

            <Card title="Visit frequency distribution">
              <div className="p-4">
                {data.visitDistribution.length === 0 ? (
                  <EmptyState title="No visit data" hint="Visit distribution appears once guests start visiting." icon={<BarChart3 className="h-6 w-6" />} />
                ) : (
                  <div className="flex h-52 items-end gap-3">
                    {data.visitDistribution.map((v) => (
                      <div key={v.label} className="flex flex-1 flex-col items-center gap-1.5">
                        <span className="text-[10px] font-semibold text-b9-gold">{v.count}</span>
                        <div
                          className="w-full rounded-t-md bg-gradient-to-t from-b9-gold/30 to-b9-gold/70"
                          style={{ height: `${Math.max(4, (v.count / maxVisit) * 150)}px` }}
                        />
                        <span className="text-[10px] text-b9-muted">{v.label}</span>
                      </div>
                    ))}
                  </div>
                )}
                <p className="mt-3 text-[11px] text-b9-muted">Average visits per guest: {(data.avgVisits ?? 0).toFixed(1)}</p>
              </div>
            </Card>
          </div>

          <Card
            title="Top customers by lifetime value"
            action={
              <Link to="/customers" className="text-xs font-medium text-b9-gold hover:underline">
                View all guests →
              </Link>
            }
          >
            {data.topCustomers.length === 0 ? (
              <EmptyState title="No customers yet" hint="Add guests to start building lifetime value scores." icon={<Users className="h-6 w-6" />} />
            ) : (
              <div className="overflow-x-auto">
                <table className="b9-table">
                  <thead>
                    <tr>
                      <th>#</th>
                      <th>Guest</th>
                      <th>Segment</th>
                      <th>Visits</th>
                      <th>Total spend</th>
                      <th>CLV</th>
                      <th>Churn risk</th>
                    </tr>
                  </thead>
                  <tbody>
                    {data.topCustomers.map((c, i) => (
                      <tr key={c.id}>
                        <td className="text-xs text-b9-muted">{i + 1}</td>
                        <td>
                          <p className="text-sm font-medium text-b9-ivory">{c.fullName}</p>
                          <p className="text-[10px] text-b9-muted">{c.customerCode}</p>
                        </td>
                        <td>{c.segment ? <Badge status={c.segment} /> : '—'}</td>
                        <td className="text-xs">{num(c.totalVisits ?? 0)}</td>
                        <td className="text-xs text-b9-gold">{money(c.totalSpend ?? 0)}</td>
                        <td className="text-xs font-semibold text-b9-ivory">{money(c.clv ?? 0)}</td>
                        <td>
                          {c.churnRisk ? (
                            <Badge
                              status={c.churnRisk === 'HIGH' ? 'URGENT' : c.churnRisk === 'MEDIUM' ? 'WARNING' : c.churnRisk === 'LOW' ? 'RESOLVED' : 'NEW'}
                            >
                              {smartLabel(c.churnRisk)}
                            </Badge>
                          ) : (
                            '—'
                          )}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </Card>

          <div className="grid gap-3 sm:grid-cols-3">
            <StatCard label="New guests (30d)" value={num(data.newGuests30d)} icon={<UserPlus className="h-5 w-5" />} accent="blue" />
            <StatCard label="Dormant" value={num(data.dormant)} icon={<Moon className="h-5 w-5" />} accent="amber" />
            <StatCard label="Avg visits / guest" value={(data.avgVisits ?? 0).toFixed(1)} icon={<Star className="h-5 w-5" />} accent="gold" />
          </div>
        </div>
      )}
    </>
  );
}
