import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { clsx } from 'clsx';
import {
  Users, Plus, Search, RefreshCw, Crown, Star, Phone, Mail, MessageCircle, Gift, Calendar, TrendingUp,
} from 'lucide-react';
import { apiGet, apiPatch, apiPost, apiPut, getErrorMessage } from '@/lib/api';
import { useAuthStore } from '@/stores/authStore';
import { useUiStore } from '@/stores/uiStore';
import type { Customer, PageResponse } from '@/types';
import { PageHeader } from '@/components/AppLayout';
import { Badge, Button, Card, EmptyState, Input, Modal, PageLoader, Select, StatCard, Textarea } from '@/components/ui';
import { fmtDate, fmtDateTime, money, num, smartLabel } from '@/lib/format';

const SEGMENTS = ['NEW', 'REGULAR', 'FREQUENT', 'VIP', 'DORMANT'];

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
  const [tab, setTab] = useState<'overview' | 'loyalty' | 'visits'>('overview');

  const canManage = hasPermission('CUSTOMER_MANAGE');

  const { data: page, isLoading } = useQuery<PageResponse<Customer>>({
    queryKey: ['customers', q, segment],
    queryFn: () =>
      apiGet('/customers', {
        page: 0,
        size: 100,
        ...(q.trim() ? { q: q.trim() } : {}),
        ...(segment ? { segment } : {}),
      }),
  });

  const { data: detail } = useQuery<{
    customer: Customer;
    loyalty: LoyaltyAccount | null;
    visits: { id: number; visitDate: string; partySize: number; spendAmount: number; notes?: string }[];
    recentOrders: { id: number; orderNumber: string; status: string; totalAmount: number; placedAt: string }[];
  }>({
    queryKey: ['customer', selected?.id],
    queryFn: () => apiGet(`/customers/${selected!.id}`),
    enabled: !!selected,
  });

  const { data: accounts = [] } = useQuery<LoyaltyAccount[]>({
    queryKey: ['loyalty-accounts'],
    queryFn: () => apiGet<LoyaltyAccount[]>('/loyalty/accounts').catch(() => [] as LoyaltyAccount[]),
  });

  const customers = page?.content ?? [];

  const stats = {
    total: page?.totalElements ?? customers.length,
    vip: customers.filter((c) => c.isVip).length,
    repeat: customers.filter((c) => (c.totalVisits ?? 0) > 1).length,
    spend: customers.reduce((s, c) => s + Number(c.totalSpend ?? 0), 0),
  };

  const toggleVip = useMutation({
    mutationFn: (c: Customer) => apiPut(`/customers/${c.id}`, { isVip: !c.isVip }),
    onSuccess: () => {
      success('Customer updated');
      queryClient.invalidateQueries({ queryKey: ['customers'] });
      queryClient.invalidateQueries({ queryKey: ['customer'] });
    },
    onError: (err) => toastError('Update failed', getErrorMessage(err)),
  });

  const updateConsent = useMutation({
    mutationFn: ({ id, body }: { id: number; body: Record<string, boolean> }) => apiPatch(`/customers/${id}/consent`, body),
    onSuccess: () => {
      success('Consent updated');
      queryClient.invalidateQueries({ queryKey: ['customers'] });
    },
    onError: (err) => toastError('Update failed', getErrorMessage(err)),
  });

  const redeem = useMutation({
    mutationFn: ({ customerId, points, reason }: { customerId: number; points: number; reason: string }) =>
      apiPost(`/loyalty/customers/${customerId}/redeem`, { points, reason }),
    onSuccess: () => {
      success('Points redeemed');
      queryClient.invalidateQueries({ queryKey: ['customer'] });
      queryClient.invalidateQueries({ queryKey: ['loyalty-accounts'] });
    },
    onError: (err) => toastError('Redeem failed', getErrorMessage(err)),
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
        <StatCard label="VIP members" value={num(stats.vip)} icon={<Crown className="h-5 w-5" />} accent="gold" />
        <StatCard label="Repeat guests" value={num(stats.repeat)} sub="2+ visits" icon={<Star className="h-5 w-5" />} accent="green" />
        <StatCard label="Lifetime spend" value={money(stats.spend, { compact: true })} icon={<TrendingUp className="h-5 w-5" />} accent="blue" />
      </div>

      <div className="mb-4 flex flex-wrap gap-2">
        <div className="relative min-w-[220px] flex-1">
          <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-b9-muted" />
          <input className="b9-input pl-9" placeholder="Search name, mobile, email or code…" value={q} onChange={(e) => setQ(e.target.value)} />
        </div>
        <select className="b9-input w-auto" value={segment} onChange={(e) => setSegment(e.target.value)}>
          <option value="">All segments</option>
          {SEGMENTS.map((s) => (
            <option key={s} value={s}>{smartLabel(s)}</option>
          ))}
        </select>
      </div>

      {isLoading ? (
        <PageLoader />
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
              <Button variant="secondary" size="sm" icon={<Crown className="h-3.5 w-3.5" />} loading={toggleVip.isPending} onClick={() => { toggleVip.mutate(selected); setSelected({ ...selected, isVip: !selected.isVip }); }}>
                {selected.isVip ? 'Remove VIP' : 'Mark VIP'}
              </Button>
              <Button size="sm" onClick={() => setShowForm(selected)}>Edit profile</Button>
            </>
          )
        }
      >
        {selected && (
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
              {(['overview', 'loyalty', 'visits'] as const).map((t) => (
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
                <InfoRow icon={<Phone className="h-3.5 w-3.5" />} label="Mobile" value={selected.mobile} />
                <InfoRow icon={<Mail className="h-3.5 w-3.5" />} label="Email" value={selected.email ?? '—'} />
                <InfoRow icon={<Calendar className="h-3.5 w-3.5" />} label="Birthday" value={selected.dateOfBirth ? fmtDate(selected.dateOfBirth) : '—'} />
                <InfoRow icon={<Calendar className="h-3.5 w-3.5" />} label="Anniversary" value={selected.anniversaryDate ? fmtDate(selected.anniversaryDate) : '—'} />
                <InfoRow icon={<Users className="h-3.5 w-3.5" />} label="Total visits" value={String(selected.totalVisits)} />
                <InfoRow icon={<TrendingUp className="h-3.5 w-3.5" />} label="Lifetime spend" value={money(selected.totalSpend)} />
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
                    const active = Boolean((selected as unknown as Record<string, boolean>)[key]);
                    return (
                      <button
                        key={key}
                        disabled={!canManage}
                        onClick={() => {
                          const next = !active;
                          updateConsent.mutate({ id: selected.id, body: { [key]: next } });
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
