import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { clsx } from 'clsx';
import {
  Users, Plus, Search, RefreshCw, Crown, Star, Phone, Mail, Gift, Calendar, TrendingUp,
  History, StickyNote, GitMerge, Trash2, Sparkles, Send, ShoppingBag, MessageSquareHeart, AlertTriangle,
} from 'lucide-react';
import { apiDelete, apiGet, apiPatch, apiPost, apiPut, getErrorMessage } from '@/lib/api';
import { useAuthStore } from '@/stores/authStore';
import { useUiStore } from '@/stores/uiStore';
import type { Customer, CustomerNote, DuplicatePair, PageResponse, TimelineEvent } from '@/types';
import { PageHeader } from '@/components/AppLayout';
import { Badge, Button, Card, EmptyState, Input, Modal, PageLoader, Select, StatCard, Textarea, LoadErrorCard } from '@/components/ui';
import { fmtDate, fmtDateTime, money, num, smartLabel } from '@/lib/format';

const SEGMENTS = ['NEW', 'REGULAR', 'FREQUENT', 'VIP', 'DORMANT'];

const pairKey = (d: DuplicatePair, idx: number) => `${d.primary.id}-${d.secondary.id}-${idx}`;

interface LoyaltyAccount {
  id: number;
  customerId: number;
  pointsBalance: number;
  lifetimePoints: number;
  tier: string;
  membershipPlan: string;
  isActive: boolean;
}

export function CustomersPage() {
  const queryClient = useQueryClient();
  const { hasPermission } = useAuthStore();
  const { success, error: toastError } = useUiStore();
  const [q, setQ] = useState('');
  const [segment, setSegment] = useState('');
  const [selected, setSelected] = useState<Customer | null>(null);
  const [showForm, setShowForm] = useState<Customer | 'new' | null>(null);
  const [tab, setTab] = useState<'overview' | 'loyalty' | 'visits' | 'timeline' | 'notes'>('overview');
  const [showDuplicates, setShowDuplicates] = useState(false);
  const [keepChoice, setKeepChoice] = useState<Record<string, number>>({});

  const canManage = hasPermission('CUSTOMER_MANAGE');
  const canDataManage = hasPermission('CRM_DATA_MANAGE');

  const [pageNo, setPageNo] = useState(0);
  const { data: page, isLoading, isError: custError, refetch: refetchCustomers, isFetching: fetchingCustomers } = useQuery<PageResponse<Customer>>({
    queryKey: ['customers', q, segment, pageNo],
    refetchInterval: (q) => (q.state.status === 'error' && (q.state.error as { status?: number } | null)?.status !== 403 ? 4000 : false),
    queryFn: () =>
      apiGet('/customers', {
        page: pageNo,
        size: 50,
        ...(q.trim() ? { q: q.trim() } : {}),
        ...(segment ? { segment } : {}),
      }),
  });

  const { data: detail, isError: detailError, refetch: refetchDetail, isFetching: fetchingDetail } = useQuery<{
    customer: Customer;
    loyalty: LoyaltyAccount | null;
    visits: { id: number; visitDate: string; partySize: number; spendAmount: number; notes?: string }[];
    recentOrders: { id: number; orderNumber: string; status: string; totalAmount: number; placedAt: string }[];
    notes?: CustomerNote[];
    timeline?: TimelineEvent[];
    loyaltyTransactions?: { id: number; transactionType: string; points: number; balanceAfter: number; description?: string; createdAt?: string; referenceType?: string }[];
  }>({
    queryKey: ['customer', selected?.id],
    queryFn: () => apiGet(`/customers/${selected!.id}`),
    enabled: !!selected,
  });

  const customers = page?.content ?? [];

  const stats = {
    total: page?.totalElements ?? customers.length,
    vip: customers.filter((c) => c.isVip).length,
    repeat: customers.filter((c) => (c.totalVisits ?? 0) > 1).length,
    spend: customers.reduce((s, c) => s + Number(c.totalSpend ?? 0), 0),
  };
  const paged = !!page && page.totalPages > 1;

  const toggleVip = useMutation({
    mutationFn: (c: Customer) =>
      apiPut(`/customers/${c.id}`, {
        fullName: c.fullName,
        mobile: c.mobile,
        email: c.email ?? undefined,
        gender: c.gender ?? undefined,
        dateOfBirth: c.dateOfBirth ?? undefined,
        anniversaryDate: c.anniversaryDate ?? undefined,
        notes: c.notes ?? undefined,
        segment: c.isVip ? 'REGULAR' : 'VIP',
        isVip: !c.isVip,
        marketingConsent: c.marketingConsent,
        consentWhatsapp: c.consentWhatsapp,
        consentEmail: c.consentEmail,
        consentSms: c.consentSms,
      }),
    onSuccess: (_data, c) => {
      success('Customer updated', c.isVip ? `${c.fullName} is no longer VIP` : `${c.fullName} is now VIP`);
      queryClient.invalidateQueries({ queryKey: ['customers'] });
      queryClient.invalidateQueries({ queryKey: ['customer'] });
    },
    onError: (err) => toastError('Update failed', getErrorMessage(err)),
  });

  const updateConsent = useMutation({
    mutationFn: ({ id, body }: { id: number; body: Record<string, boolean> }) => apiPatch(`/customers/${id}/consent`, body),
    onSuccess: (_data, vars) => {
      success('Consent updated', Object.entries(vars.body).map(([k, v]) => `${smartLabel(k.replace('consent', ''))} ${v ? 'on' : 'off'}`).join(', '));
      queryClient.invalidateQueries({ queryKey: ['customers'] });
      queryClient.invalidateQueries({ queryKey: ['customer'] });
    },
    onError: (err) => {
      toastError('Update failed', getErrorMessage(err));
      // Roll back the optimistic flip on the modal + list.
      queryClient.invalidateQueries({ queryKey: ['customer'] });
      queryClient.invalidateQueries({ queryKey: ['customers'] });
    },
  });

  const redeem = useMutation({
    mutationFn: ({ customerId, points, reason }: { customerId: number; points: number; reason: string }) =>
      apiPost(`/loyalty/customers/${customerId}/redeem`, { points, reason }),
    onSuccess: () => {
      success('Points redeemed');
      queryClient.invalidateQueries({ queryKey: ['customer'] });
      queryClient.invalidateQueries({ queryKey: ['customers'] });
      queryClient.invalidateQueries({ queryKey: ['loyalty-accounts'] });
    },
    onError: (err) => toastError('Redeem failed', getErrorMessage(err)),
  });

  const addNote = useMutation({
    mutationFn: ({ customerId, noteType, content }: { customerId: number; noteType: string; content: string }) =>
      apiPost(`/crm/customers/${customerId}/notes`, { noteType, content }),
    onSuccess: () => {
      success('Note added');
      queryClient.invalidateQueries({ queryKey: ['customer'] });
    },
    onError: (err) => toastError('Could not add note', getErrorMessage(err)),
  });

  const deleteNote = useMutation({
    mutationFn: (noteId: number) => apiDelete(`/crm/notes/${noteId}`),
    onSuccess: () => {
      success('Note removed');
      queryClient.invalidateQueries({ queryKey: ['customer'] });
    },
    onError: (err) => toastError('Could not remove note', getErrorMessage(err)),
  });

  const recalcSegments = useMutation({
    mutationFn: () => apiPost<{ changed: number }>('/crm/recalculate-segments'),
    onSuccess: (res) => {
      success('Segments recalculated', `${res?.changed ?? 0} guest(s) updated`);
      queryClient.invalidateQueries({ queryKey: ['customers'] });
      queryClient.invalidateQueries({ queryKey: ['customer'] });
      queryClient.invalidateQueries({ queryKey: ['crm-analytics'] });
    },
    onError: (err) => toastError('Recalculation failed', getErrorMessage(err)),
  });

  const merge = useMutation({
    mutationFn: ({ primaryId, secondaryId }: { primaryId: number; secondaryId: number }) =>
      apiPost('/crm/merge', { primaryId, secondaryId }),
    onSuccess: () => {
      success('Guests merged');
      queryClient.invalidateQueries({ queryKey: ['customers'] });
      queryClient.invalidateQueries({ queryKey: ['customer'] });
      queryClient.invalidateQueries({ queryKey: ['crm-duplicates'] });
    },
    onError: (err) => toastError('Merge failed', getErrorMessage(err)),
  });

  const { data: duplicates = [], isLoading: loadingDuplicates, isError: duplicatesError, error: duplicatesErrorObj, refetch: refetchDuplicates, isFetching: fetchingDuplicates } = useQuery<DuplicatePair[]>({
    queryKey: ['crm-duplicates'],
    queryFn: () => apiGet<DuplicatePair[]>('/crm/duplicates'),
    enabled: canDataManage && showDuplicates,
    refetchInterval: (q) => (q.state.status === 'error' && (q.state.error as { status?: number } | null)?.status !== 403 ? 4000 : false),
  });

  return (
    <>
      <PageHeader
        eyebrow="Guests"
        title="Customers & CRM"
        subtitle="Guest profiles, loyalty tiers, visit history and marketing consent"
        actions={
          <>
            <Button variant="ghost" size="sm" icon={<RefreshCw className="h-4 w-4" />} onClick={() => queryClient.invalidateQueries({ queryKey: ['customers'] })}>
              Refresh
            </Button>
            {canDataManage && (
              <Button variant="secondary" size="sm" icon={<RefreshCw className="h-4 w-4" />} loading={recalcSegments.isPending} onClick={() => recalcSegments.mutate()}>
                Recalculate segments
              </Button>
            )}
            {canDataManage && (
              <Button variant="secondary" size="sm" icon={<GitMerge className="h-4 w-4" />} onClick={() => setShowDuplicates(true)}>
                Merge duplicates
              </Button>
            )}
            {canManage && (
              <Button size="sm" icon={<Plus className="h-4 w-4" />} onClick={() => setShowForm('new')}>
                Add customer
              </Button>
            )}
          </>
        }
      />

      <div className="mb-4 grid gap-3 sm:grid-cols-2 xl:grid-cols-4">
        <StatCard label="Total guests" value={num(stats.total)} icon={<Users className="h-5 w-5" />} />
        <StatCard label="VIP members" value={num(stats.vip)} sub={paged ? 'on this page' : undefined} icon={<Crown className="h-5 w-5" />} accent="gold" />
        <StatCard label="Repeat guests" value={num(stats.repeat)} sub={paged ? 'on this page · 2+ visits' : '2+ visits'} icon={<Star className="h-5 w-5" />} accent="green" />
        <StatCard label="Lifetime spend" value={money(stats.spend, { compact: true })} sub={paged ? 'on this page' : undefined} icon={<TrendingUp className="h-5 w-5" />} accent="blue" />
      </div>

      <div className="mb-4 flex flex-wrap gap-2">
        <div className="relative min-w-[220px] flex-1">
          <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-b9-muted" />
          <input className="b9-input pl-9" placeholder="Search name, mobile, email or code…" value={q} onChange={(e) => { setQ(e.target.value); setPageNo(0); }} />
        </div>
        <select className="b9-input w-auto" value={segment} onChange={(e) => { setSegment(e.target.value); setPageNo(0); }}>
          <option value="">All segments</option>
          {SEGMENTS.map((s) => (
            <option key={s} value={s}>{smartLabel(s)}</option>
          ))}
        </select>
      </div>

      {isLoading ? (
        <PageLoader />
      ) : !page && custError ? (
        <LoadErrorCard
          title="Customers are taking a moment to load"
          message={getErrorMessage(custError)}
          retrying={fetchingCustomers}
          onRetry={() => refetchCustomers()}
        />
      ) : (
        <Card>
          {customers.length === 0 ? (
            <EmptyState title="No guests found" hint="Add a customer or adjust your search." icon={<Users className="h-6 w-6" />} />
          ) : (
            <div className="overflow-x-auto">
              <table className="b9-table">
                <thead>
                  <tr>
                    <th>Guest</th>
                    <th>Contact</th>
                    <th>Segment</th>
                    <th>Visits</th>
                    <th>Total spend</th>
                    <th>Last visit</th>
                    <th />
                  </tr>
                </thead>
                <tbody>
                  {customers.map((c) => (
                    <tr key={c.id} className="cursor-pointer" onClick={() => setSelected(c)}>
                      <td>
                        <div className="flex items-center gap-2">
                          <div className="flex h-8 w-8 items-center justify-center rounded-full bg-b9-gold/15 text-xs font-semibold text-b9-gold">
                            {c.fullName.split(' ').map((p) => p[0]).slice(0, 2).join('').toUpperCase()}
                          </div>
                          <div>
                            <p className="font-medium text-b9-ivory">{c.fullName}</p>
                            <p className="text-[10px] text-b9-muted">{c.customerCode}</p>
                          </div>
                          {c.isVip && <Crown className="h-3.5 w-3.5 text-b9-gold" />}
                        </div>
                      </td>
                      <td className="text-xs text-b9-muted">{c.mobile}</td>
                      <td><Badge status={c.segment} /></td>
                      <td className="text-xs">{c.totalVisits}</td>
                      <td className="text-xs text-b9-gold">{money(c.totalSpend)}</td>
                      <td className="text-xs text-b9-muted">{c.lastVisitAt ? fmtDate(c.lastVisitAt, 'dd MMM') : '—'}</td>
                      <td />
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
          {page && page.totalPages > 1 && (
            <div className="flex items-center justify-between border-t border-b9-border/70 px-4 py-3 text-[11px] text-b9-muted">
              <span>
                Page {page.page + 1} of {page.totalPages} · {num(page.totalElements)} guest{page.totalElements === 1 ? '' : 's'}
              </span>
              <div className="flex gap-2">
                <Button size="sm" variant="ghost" disabled={page.first} onClick={() => setPageNo((p) => Math.max(0, p - 1))}>
                  Previous
                </Button>
                <Button size="sm" variant="ghost" disabled={page.last} onClick={() => setPageNo((p) => p + 1)}>
                  Next
                </Button>
              </div>
            </div>
          )}
        </Card>
      )}

      {/* Customer detail */}
      <Modal
        open={!!selected}
        onClose={() => setSelected(null)}
        title={selected ? selected.fullName : ''}
        size="xl"
        footer={
          selected && canManage && (
            <>
              <Button
                variant="secondary"
                size="sm"
                icon={<Crown className="h-3.5 w-3.5" />}
                loading={toggleVip.isPending}
                onClick={() => {
                  const next = { ...selected, isVip: !selected.isVip };
                  toggleVip.mutate(selected, {
                    onError: () => setSelected(selected),
                  });
                  setSelected(next);
                }}
              >
                {selected.isVip ? 'Remove VIP' : 'Mark VIP'}
              </Button>
              <Button size="sm" onClick={() => setShowForm(selected)}>Edit profile</Button>
            </>
          )
        }
      >
        {selected && !detail && fetchingDetail && (
          <div className="py-10"><PageLoader /></div>
        )}
        {selected && !detail && !fetchingDetail && detailError && (
          <LoadErrorCard
            title="This guest's profile is taking a moment to load"
            message={getErrorMessage(detailError)}
            retrying={fetchingDetail}
            onRetry={() => refetchDetail()}
          />
        )}
        {selected && detail && (
          <div className="space-y-4">
            <div className="flex flex-wrap items-center gap-2">
              <Badge status={selected.segment} />
              {selected.isVip && <Badge status="VIP" />}
              {detail?.loyalty && (
                <span className="flex items-center gap-1.5 rounded-full border border-b9-gold/40 bg-b9-gold/10 px-2.5 py-0.5 text-[10px] font-semibold uppercase text-b9-gold">
                  <Gift className="h-3 w-3" /> {detail.loyalty.tier} · {detail.loyalty.pointsBalance} pts
                </span>
              )}
            </div>

            <div className="flex gap-2 border-b border-b9-border">
              {(['overview', 'loyalty', 'visits', 'timeline', 'notes'] as const).map((t) => (
                <button
                  key={t}
                  onClick={() => setTab(t)}
                  className={clsx(
                    'border-b-2 px-3 pb-2 text-xs font-medium capitalize transition',
                    tab === t ? 'border-b9-gold text-b9-gold' : 'border-transparent text-b9-muted hover:text-b9-ivory',
                  )}
                >
                  {t}
                </button>
              ))}
            </div>

            {tab === 'overview' && (
              <div className="grid gap-3 sm:grid-cols-2">
                <InfoRow icon={<Phone className="h-3.5 w-3.5" />} label="Mobile" value={detail.customer.mobile} />
                <InfoRow icon={<Mail className="h-3.5 w-3.5" />} label="Email" value={detail.customer.email ?? '—'} />
                <InfoRow icon={<Calendar className="h-3.5 w-3.5" />} label="Birthday" value={detail.customer.dateOfBirth ? fmtDate(detail.customer.dateOfBirth) : '—'} />
                <InfoRow icon={<Calendar className="h-3.5 w-3.5" />} label="Anniversary" value={detail.customer.anniversaryDate ? fmtDate(detail.customer.anniversaryDate) : '—'} />
                <InfoRow icon={<Users className="h-3.5 w-3.5" />} label="Total visits" value={String(detail.customer.totalVisits ?? 0)} />
                <InfoRow icon={<TrendingUp className="h-3.5 w-3.5" />} label="Lifetime spend" value={money(detail.customer.totalSpend)} />
              </div>
            )}

            {tab === 'overview' && selected && (
              <div>
                <p className="b9-eyebrow mb-2">Marketing consent</p>
                <div className="flex flex-wrap gap-2">
                  {[
                    ['marketingConsent', 'Marketing'],
                    ['consentWhatsapp', 'WhatsApp'],
                    ['consentEmail', 'Email'],
                    ['consentSms', 'SMS'],
                  ].map(([key, label]) => {
                    const consentSource = (detail?.customer ?? selected) as unknown as Record<string, boolean>;
                    const active = Boolean(consentSource[key]);
                    return (
                      <button
                        key={key}
                        disabled={!canManage}
                        onClick={() => {
                          const next = !active;
                          const prev = selected;
                          updateConsent.mutate(
                            { id: selected.id, body: { [key]: next } },
                            { onError: () => setSelected(prev) },
                          );
                          setSelected({ ...selected, [key]: next });
                        }}
                        className={clsx(
                          'rounded-lg border px-3 py-1.5 text-[11px] font-medium transition disabled:opacity-60',
                          active ? 'border-b9-success/50 bg-b9-success/10 text-b9-success' : 'border-b9-border text-b9-muted',
                        )}
                      >
                        {label} · {active ? 'subscribed' : 'off'}
                      </button>
                    );
                  })}
                </div>
              </div>
            )}

            {tab === 'loyalty' && (
              <div className="space-y-4">
                {detail?.loyalty ? (
                  <>
                    <div className="grid gap-3 sm:grid-cols-3">
                      <StatCard label="Points balance" value={num(detail.loyalty.pointsBalance)} icon={<Gift className="h-5 w-5" />} accent="gold" />
                      <StatCard label="Lifetime points" value={num(detail.loyalty.lifetimePoints)} icon={<Star className="h-5 w-5" />} />
                      <StatCard label="Tier" value={smartLabel(detail.loyalty.tier)} sub={detail.loyalty.membershipPlan} icon={<Crown className="h-5 w-5" />} accent="blue" />
                    </div>
                    {canManage && (
                      <RedeemForm
                        maxPoints={detail.loyalty.pointsBalance}
                        busy={redeem.isPending}
                        onRedeem={(points, reason) => redeem.mutate({ customerId: selected.id, points, reason })}
                      />
                    )}
                    <div>
                      <p className="b9-eyebrow mb-2">Points ledger</p>
                      {(detail.loyaltyTransactions ?? []).length === 0 ? (
                        <p className="text-xs text-b9-muted">No loyalty transactions yet.</p>
                      ) : (
                        <div className="space-y-1.5">
                          {(detail.loyaltyTransactions ?? []).slice(0, 20).map((t) => (
                            <div key={t.id} className="flex flex-wrap items-center justify-between gap-2 rounded-lg border border-b9-border bg-b9-bg/50 px-3 py-2 text-xs">
                              <div className="flex items-center gap-2">
                                <Badge status={t.transactionType} />
                                <span className="text-b9-muted">{t.description ?? '—'}</span>
                              </div>
                              <div className="flex items-center gap-3">
                                <span className={clsx('font-semibold', t.transactionType === 'REDEEM' ? 'text-b9-rose' : 'text-b9-gold')}>
                                  {t.transactionType === 'REDEEM' ? '−' : '+'}{t.points}
                                </span>
                                <span className="text-b9-muted">bal {t.balanceAfter}</span>
                                <span className="text-[10px] text-b9-muted">{t.createdAt ? fmtDateTime(t.createdAt) : ''}</span>
                              </div>
                            </div>
                          ))}
                        </div>
                      )}
                    </div>
                  </>
                ) : (
                  <p className="text-sm text-b9-muted">No loyalty account linked.</p>
                )}
              </div>
            )}

            {tab === 'visits' && (
              <div className="space-y-3">
                <div>
                  <p className="b9-eyebrow mb-2">Recent orders</p>
                  {(detail?.recentOrders ?? []).length === 0 ? (
                    <p className="text-xs text-b9-muted">No orders linked to this guest yet.</p>
                  ) : (
                    <div className="space-y-1.5">
                      {detail!.recentOrders.map((o) => (
                        <div key={o.id} className="flex items-center justify-between rounded-lg border border-b9-border bg-b9-bg/50 px-3 py-2 text-xs">
                          <span className="text-b9-ivory">{o.orderNumber}</span>
                          <div className="flex items-center gap-2">
                            <Badge status={o.status} />
                            <span className="text-b9-gold">{money(o.totalAmount)}</span>
                            <span className="text-b9-muted">{fmtDateTime(o.placedAt)}</span>
                          </div>
                        </div>
                      ))}
                    </div>
                  )}
                </div>
                <div>
                  <p className="b9-eyebrow mb-2">Visit history</p>
                  {(detail?.visits ?? []).length === 0 ? (
                    <p className="text-xs text-b9-muted">No visit logs yet.</p>
                  ) : (
                    <div className="space-y-1.5">
                      {detail!.visits.map((v) => (
                        <div key={v.id} className="flex items-center justify-between rounded-lg border border-b9-border bg-b9-bg/50 px-3 py-2 text-xs">
                          <span className="text-b9-ivory">{fmtDate(v.visitDate)}</span>
                          <div className="flex items-center gap-3 text-b9-muted">
                            <span>{v.partySize} guests</span>
                            <span className="text-b9-gold">{money(v.spendAmount)}</span>
                          </div>
                        </div>
                      ))}
                    </div>
                  )}
                </div>
              </div>
            )}

            {tab === 'timeline' && (
              <TimelinePanel events={detail?.timeline ?? []} />
            )}

            {tab === 'notes' && (
              <NotesPanel
                notes={detail?.notes ?? []}
                canManage={canManage}
                busy={addNote.isPending}
                onAdd={(noteType, content) => selected && addNote.mutate({ customerId: selected.id, noteType, content })}
                onDelete={(noteId) => deleteNote.mutate(noteId)}
              />
            )}
          </div>
        )}
      </Modal>

      <Modal
        open={showDuplicates}
        onClose={() => setShowDuplicates(false)}
        title="Possible duplicate guests"
        size="xl"
        footer={<Button variant="ghost" size="sm" onClick={() => setShowDuplicates(false)}>Close</Button>}
      >
        {loadingDuplicates ? (
          <div className="py-10"><PageLoader /></div>
        ) : duplicatesError && duplicates.length === 0 ? (
          <LoadErrorCard
            title="Duplicate scan is taking a moment"
            message={getErrorMessage(duplicatesErrorObj)}
            retrying={fetchingDuplicates}
            onRetry={() => refetchDuplicates()}
          />
        ) : duplicates.length === 0 ? (
          <EmptyState title="No duplicates detected" hint="Guests are matched on shared mobile last-4 digits or identical names." icon={<GitMerge className="h-6 w-6" />} />
        ) : (
          <div className="space-y-3">
            {duplicates.map((d, idx) => (
              <div key={`${d.primary.id}-${d.secondary.id}-${idx}`} className="rounded-xl border border-b9-border bg-b9-bg/50 p-3">
                <div className="mb-2 flex items-center gap-2">
                  <AlertTriangle className="h-3.5 w-3.5 text-b9-warning" />
                  <span className="text-[11px] font-medium uppercase tracking-wider text-b9-warning">{smartLabel(d.reason ?? 'SIMILAR')}</span>
                </div>
                <div className="grid gap-2 sm:grid-cols-2">
                  {[d.primary, d.secondary].map((c, i) => (
                    <button
                      key={c.id}
                      type="button"
                      onClick={() => setKeepChoice((prev) => ({ ...prev, [pairKey(d, idx)]: i }))}
                      className={clsx(
                        'rounded-lg border px-3 py-2 text-left transition',
                        (keepChoice[pairKey(d, idx)] ?? 0) === i
                          ? 'border-b9-gold/50 bg-b9-gold/10'
                          : 'border-b9-border hover:border-b9-gold/30',
                      )}
                    >
                      <p className="text-xs font-semibold text-b9-ivory">
                        {(keepChoice[pairKey(d, idx)] ?? 0) === i ? 'Keep' : 'Merge away'} · {c.fullName}
                      </p>
                      <p className="text-[11px] text-b9-muted">{c.customerCode} · {c.mobile}</p>
                      <p className="text-[11px] text-b9-muted">{c.totalVisits ?? 0} visits · {money(c.totalSpend ?? 0)}</p>
                    </button>
                  ))}
                </div>
                <div className="mt-2 flex justify-end">
                  {(() => {
                    const keep = (keepChoice[pairKey(d, idx)] ?? 0) === 0 ? d.primary : d.secondary;
                    const drop = (keepChoice[pairKey(d, idx)] ?? 0) === 0 ? d.secondary : d.primary;
                    return (
                      <Button
                        size="sm"
                        loading={merge.isPending}
                        icon={<GitMerge className="h-3.5 w-3.5" />}
                        onClick={() => merge.mutate({ primaryId: keep.id, secondaryId: drop.id })}
                      >
                        Merge into {keep.fullName}
                      </Button>
                    );
                  })()}
                </div>
              </div>
            ))}
          </div>
        )}
      </Modal>

      {showForm && (
        <CustomerForm
          customer={showForm === 'new' ? null : showForm}
          onClose={() => setShowForm(null)}
          onSaved={(c) => {
            setShowForm(null);
            queryClient.invalidateQueries({ queryKey: ['customers'] });
            queryClient.invalidateQueries({ queryKey: ['customer'] });
            if (selected) setSelected(c);
          }}
        />
      )}
    </>
  );
}

const TIMELINE_ICON: Record<string, React.ReactNode> = {
  ORDER: <ShoppingBag className="h-3.5 w-3.5" />,
  RESERVATION: <Calendar className="h-3.5 w-3.5" />,
  FEEDBACK: <MessageSquareHeart className="h-3.5 w-3.5" />,
  NOTE: <StickyNote className="h-3.5 w-3.5" />,
  AUTOMATION: <Sparkles className="h-3.5 w-3.5" />,
  CAMPAIGN: <Send className="h-3.5 w-3.5" />,
  VISIT: <Users className="h-3.5 w-3.5" />,
};

function TimelinePanel({ events }: { events: TimelineEvent[] }) {
  if (events.length === 0) {
    return <EmptyState title="No activity yet" hint="Orders, reservations, feedback, notes and campaigns will appear here." icon={<History className="h-6 w-6" />} />;
  }
  return (
    <div className="space-y-2">
      {events.map((e, i) => (
        <div key={`${e.type}-${e.referenceId ?? i}-${e.at}`} className="flex gap-3 rounded-lg border border-b9-border bg-b9-bg/50 px-3 py-2.5">
          <div className="mt-0.5 flex h-7 w-7 shrink-0 items-center justify-center rounded-full bg-b9-gold/10 text-b9-gold">
            {TIMELINE_ICON[e.type] ?? <History className="h-3.5 w-3.5" />}
          </div>
          <div className="min-w-0 flex-1">
            <div className="flex flex-wrap items-center gap-2">
              <p className="text-xs font-medium text-b9-ivory">{e.title}</p>
              {e.status && <Badge status={e.status} />}
            </div>
            {e.detail && <p className="mt-0.5 break-words text-[11px] text-b9-muted">{e.detail}</p>}
            <p className="mt-0.5 text-[10px] text-b9-muted">
              {e.at ? fmtDateTime(e.at) : ''}
              {(e as unknown as { by?: string }).by ? ` · by ${(e as unknown as { by?: string }).by}` : ''}
            </p>
          </div>
        </div>
      ))}
    </div>
  );
}

function NotesPanel({
  notes,
  canManage,
  busy,
  onAdd,
  onDelete,
}: {
  notes: CustomerNote[];
  canManage: boolean;
  busy: boolean;
  onAdd: (noteType: string, content: string) => void;
  onDelete: (noteId: number) => void;
}) {
  const [noteType, setNoteType] = useState('GENERAL');
  const [content, setContent] = useState('');
  const submit = () => {
    if (!content.trim()) return;
    onAdd(noteType, content.trim());
    setContent('');
  };
  return (
    <div className="space-y-4">
      {canManage && (
        <div className="rounded-xl border border-b9-border bg-b9-bg/50 p-3">
          <p className="b9-eyebrow mb-2">Add a note</p>
          <div className="flex flex-wrap items-end gap-2">
            <Select label="Type" value={noteType} onChange={(e) => setNoteType(e.target.value)} className="w-40">
              {['GENERAL', 'PREFERENCE', 'OCCASION', 'FOLLOW_UP', 'COMPLAINT'].map((t) => (
                <option key={t} value={t}>{smartLabel(t)}</option>
              ))}
            </Select>
            <Input label="Note" placeholder="e.g. Prefers window seat, allergic to nuts" value={content} onChange={(e) => setContent(e.target.value)} className="min-w-[220px] flex-1" />
            <Button size="sm" loading={busy} disabled={!content.trim()} onClick={submit}>Add note</Button>
          </div>
        </div>
      )}
      {notes.length === 0 ? (
        <EmptyState title="No notes yet" hint="Capture guest preferences, occasions and follow-ups here." icon={<StickyNote className="h-6 w-6" />} />
      ) : (
        <div className="space-y-2">
          {notes.map((n) => (
            <div key={n.id} className="rounded-lg border border-b9-border bg-b9-bg/50 px-3 py-2.5">
              <div className="flex items-center justify-between gap-2">
                <div className="flex items-center gap-2">
                  <Badge status={n.noteType ?? 'GENERAL'} />
                  <span className="text-[10px] text-b9-muted">{n.createdAt ? fmtDateTime(n.createdAt) : ''}</span>
                </div>
                {canManage && (
                  <button
                    aria-label="Delete note"
                    className="rounded p-1 text-b9-muted transition hover:bg-b9-surface2 hover:text-b9-error"
                    onClick={() => onDelete(n.id)}
                  >
                    <Trash2 className="h-3.5 w-3.5" />
                  </button>
                )}
              </div>
              <p className="mt-1.5 text-xs text-b9-ivory">{n.content}</p>
              {n.createdByName && <p className="mt-1 text-[10px] text-b9-muted">by {n.createdByName}</p>}
            </div>
          ))}
        </div>
      )}
    </div>
  );
}

function InfoRow({ icon, label, value }: { icon: React.ReactNode; label: string; value: string }) {
  return (
    <div className="flex items-center gap-3 rounded-lg border border-b9-border bg-b9-bg/50 px-3 py-2.5">
      <span className="text-b9-gold">{icon}</span>
      <div>
        <p className="text-[10px] uppercase tracking-wider text-b9-muted">{label}</p>
        <p className="text-sm text-b9-ivory">{value}</p>
      </div>
    </div>
  );
}

function RedeemForm({ maxPoints, busy, onRedeem }: { maxPoints: number; busy: boolean; onRedeem: (points: number, reason: string) => void }) {
  const [points, setPoints] = useState(100);
  const [reason, setReason] = useState('');
  return (
    <div className="rounded-xl border border-b9-border bg-b9-bg/50 p-4">
      <p className="b9-eyebrow mb-2">Redeem points</p>
      <div className="flex flex-wrap items-end gap-2">
        <Input label="Points" type="number" min={1} max={maxPoints} value={points} onChange={(e) => setPoints(Number(e.target.value))} className="w-32" />
        <Input label="Reason" placeholder="e.g. Birthday reward" value={reason} onChange={(e) => setReason(e.target.value)} className="min-w-[200px] flex-1" />
        <Button size="sm" loading={busy} disabled={points <= 0 || !reason.trim()} onClick={() => onRedeem(points, reason.trim())}>
          Redeem
        </Button>
      </div>
      <p className="mt-2 text-[11px] text-b9-muted">Redeeming converts points into a discount on the guest's next bill.</p>
    </div>
  );
}

function CustomerForm({ customer, onClose, onSaved }: { customer: Customer | null; onClose: () => void; onSaved: (c: Customer) => void }) {
  const { success, error: toastError } = useUiStore();
  const [form, setForm] = useState({
    fullName: customer?.fullName ?? '',
    mobile: customer?.mobile ?? '',
    email: customer?.email ?? '',
    segment: customer?.segment ?? 'NEW',
    isVip: customer?.isVip ?? false,
    dateOfBirth: customer?.dateOfBirth ?? '',
    anniversaryDate: customer?.anniversaryDate ?? '',
    notes: customer?.notes ?? '',
    marketingConsent: customer?.marketingConsent ?? false,
    consentWhatsapp: customer?.consentWhatsapp ?? false,
    consentEmail: customer?.consentEmail ?? false,
    consentSms: customer?.consentSms ?? false,
  });

  const save = useMutation({
    mutationFn: () => {
      const body = {
        fullName: form.fullName.trim(),
        mobile: form.mobile.trim(),
        email: form.email.trim() || undefined,
        segment: form.segment,
        isVip: form.isVip,
        dateOfBirth: form.dateOfBirth || undefined,
        anniversaryDate: form.anniversaryDate || undefined,
        notes: form.notes.trim() || undefined,
        marketingConsent: form.marketingConsent,
        consentWhatsapp: form.consentWhatsapp,
        consentEmail: form.consentEmail,
        consentSms: form.consentSms,
      };
      return customer ? apiPut<Customer>(`/customers/${customer.id}`, body) : apiPost<Customer>('/customers', body);
    },
    onSuccess: (c) => {
      success(customer ? 'Customer updated' : 'Customer created', c.fullName);
      onSaved(c);
    },
    onError: (err) => toastError('Save failed', getErrorMessage(err)),
  });

  return (
    <Modal
      open
      onClose={onClose}
      title={customer ? 'Edit customer' : 'Add customer'}
      size="lg"
      footer={
        <>
          <Button variant="ghost" size="sm" onClick={onClose}>Cancel</Button>
          <Button size="sm" loading={save.isPending} disabled={!form.fullName.trim() || form.mobile.trim().length < 10} onClick={() => save.mutate()}>
            {customer ? 'Save changes' : 'Create customer'}
          </Button>
        </>
      }
    >
      <div className="grid gap-3 sm:grid-cols-2">
        <Input label="Full name" value={form.fullName} onChange={(e) => setForm({ ...form, fullName: e.target.value })} />
        <Input label="Mobile" value={form.mobile} onChange={(e) => setForm({ ...form, mobile: e.target.value.replace(/\D/g, '').slice(0, 15) })} />
        <Input label="Email (optional)" type="email" value={form.email} onChange={(e) => setForm({ ...form, email: e.target.value })} />
        <Select label="Segment" value={form.segment} onChange={(e) => setForm({ ...form, segment: e.target.value })}>
          {SEGMENTS.map((s) => (
            <option key={s} value={s}>{smartLabel(s)}</option>
          ))}
        </Select>
        <Input label="Date of birth" type="date" value={form.dateOfBirth} onChange={(e) => setForm({ ...form, dateOfBirth: e.target.value })} />
        <Input label="Anniversary" type="date" value={form.anniversaryDate} onChange={(e) => setForm({ ...form, anniversaryDate: e.target.value })} />
        <div className="sm:col-span-2 flex flex-wrap gap-3">
          {[
            ['isVip', 'VIP member'],
            ['marketingConsent', 'Marketing consent'],
            ['consentWhatsapp', 'WhatsApp'],
            ['consentEmail', 'Email'],
            ['consentSms', 'SMS'],
          ].map(([key, label]) => (
            <label key={key} className="flex cursor-pointer items-center gap-2 text-xs text-b9-ivory">
              <input
                type="checkbox"
                className="accent-b9-gold"
                checked={Boolean((form as unknown as Record<string, unknown>)[key])}
                onChange={(e) => setForm({ ...form, [key]: e.target.checked })}
              />
              {label}
            </label>
          ))}
        </div>
        <div className="sm:col-span-2">
          <Textarea label="Notes" value={form.notes} onChange={(e) => setForm({ ...form, notes: e.target.value })} />
        </div>
      </div>
    </Modal>
  );
}
