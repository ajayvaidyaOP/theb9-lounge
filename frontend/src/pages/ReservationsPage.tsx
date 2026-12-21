import { useMemo, useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { clsx } from 'clsx';
import {
  CalendarClock, Plus, Search, Users, CheckCircle2, XCircle, Clock, UserCheck, ListPlus, RefreshCw, Phone,
} from 'lucide-react';
import { apiGet, apiPost, apiPut, getErrorMessage } from '@/lib/api';
import { useAuthStore } from '@/stores/authStore';
import { useUiStore } from '@/stores/uiStore';
import type { FloorPlan, Reservation, WaitlistEntry } from '@/types';
import { PageHeader } from '@/components/AppLayout';
import { Badge, Button, Card, EmptyState, Input, Modal, PageLoader, Select, Textarea } from '@/components/ui';
import { fmtDate, fmtTime, todayISO, dateISO } from '@/lib/format';

type Tab = 'reservations' | 'waitlist';

const STATUSES = ['PENDING', 'CONFIRMED', 'SEATED', 'COMPLETED', 'CANCELLED', 'NO_SHOW'];

export function ReservationsPage() {
  const queryClient = useQueryClient();
  const { hasPermission } = useAuthStore();
  const { success, error: toastError } = useUiStore();
  const [tab, setTab] = useState<Tab>('reservations');
  const [date, setDate] = useState(todayISO());
  const [status, setStatus] = useState('');
  const [q, setQ] = useState('');
  const [showNew, setShowNew] = useState(false);
  const [showWaitlist, setShowWaitlist] = useState(false);
  const [selected, setSelected] = useState<Reservation | null>(null);
  const [assignTable, setAssignTable] = useState<Reservation | null>(null);

  const canCreate = hasPermission('RESERVATION_CREATE');
  const canManage = hasPermission('RESERVATION_MANAGE');

  const { data: resPage, isLoading } = useQuery<{ content: Reservation[]; totalElements: number }>({
    queryKey: ['reservations', date, status, q],
    queryFn: () =>
      apiGet('/reservations', {
        page: 0,
        size: 100,
        ...(date ? { date } : {}),
        ...(status ? { status } : {}),
        ...(q.trim() ? { q: q.trim() } : {}),
      }),
    enabled: tab === 'reservations',
  });

  const { data: waitlist = [] } = useQuery<WaitlistEntry[]>({
    queryKey: ['waitlist'],
    queryFn: () => apiGet('/waitlist', { status: 'WAITING' }),
    enabled: tab === 'waitlist',
  });

  const { data: plan } = useQuery<FloorPlan>({
    queryKey: ['floor-plan'],
    queryFn: () => apiGet('/floor-plan'),
  });

  const reservations = resPage?.content ?? [];

  const changeStatus = useMutation({
    mutationFn: ({ id, next, reason }: { id: number; next: string; reason?: string }) =>
      apiPost(`/reservations/${id}/status`, { status: next, reason }),
    onSuccess: () => {
      success('Reservation updated');
      queryClient.invalidateQueries({ queryKey: ['reservations'] });
      setSelected(null);
    },
    onError: (err) => toastError('Update failed', getErrorMessage(err)),
  });

  const assign = useMutation({
    mutationFn: ({ id, tableId }: { id: number; tableId: number }) =>
      apiPost(`/reservations/${id}/assign-table?tableId=${tableId}`),
    onSuccess: () => {
      success('Table assigned');
      queryClient.invalidateQueries({ queryKey: ['reservations'] });
      setAssignTable(null);
    },
    onError: (err) => toastError('Assign failed', getErrorMessage(err)),
  });

  const seatWaitlist = useMutation({
    mutationFn: (id: number) => apiPost(`/waitlist/${id}/seat`),
    onSuccess: () => {
      success('Guest seated');
      queryClient.invalidateQueries({ queryKey: ['waitlist'] });
      queryClient.invalidateQueries({ queryKey: ['floor-plan'] });
    },
    onError: (err) => toastError('Seat failed', getErrorMessage(err)),
  });

  const stats = useMemo(() => {
    return {
      total: reservations.length,
      confirmed: reservations.filter((r) => r.status === 'CONFIRMED').length,
      seated: reservations.filter((r) => r.status === 'SEATED').length,
      guests: reservations.filter((r) => r.status !== 'CANCELLED' && r.status !== 'NO_SHOW').reduce((s, r) => s + (r.guestCount ?? 0), 0),
    };
  }, [reservations]);

  return (
    <>
      <PageHeader
        eyebrow="Front of house"
        title="Reservations & Waitlist"
        subtitle="Manage table bookings, deposits and walk-in queue"
        actions={
          <>
            <Button variant="ghost" size="sm" icon={<RefreshCw className="h-4 w-4" />} onClick={() => queryClient.invalidateQueries({ queryKey: ['reservations'] })}>
              Refresh
            </Button>
            {canCreate && (
              <>
                <Button variant="secondary" size="sm" icon={<ListPlus className="h-4 w-4" />} onClick={() => setShowWaitlist(true)}>
                  Add to waitlist
                </Button>
                <Button size="sm" icon={<Plus className="h-4 w-4" />} onClick={() => setShowNew(true)}>
                  New reservation
                </Button>
              </>
            )}
          </>
        }
      />

      <div className="mb-4 flex flex-wrap items-center gap-2">
        {(['reservations', 'waitlist'] as Tab[]).map((t) => (
          <button
            key={t}
            onClick={() => setTab(t)}
            className={clsx(
              'rounded-lg border px-3.5 py-1.5 text-xs font-medium transition',
              tab === t ? 'border-b9-gold bg-b9-gold/10 text-b9-gold' : 'border-b9-border bg-b9-surface text-b9-muted hover:text-b9-ivory',
            )}
          >
            {t === 'reservations' ? `Reservations (${stats.total})` : `Waitlist (${waitlist.length})`}
          </button>
        ))}
        {tab === 'reservations' && (
          <>
            <input className="b9-input ml-auto w-auto" type="date" value={date} onChange={(e) => setDate(e.target.value)} />
            <select className="b9-input w-auto" value={status} onChange={(e) => setStatus(e.target.value)}>
              <option value="">All statuses</option>
              {STATUSES.map((s) => (
                <option key={s} value={s}>{s.replace(/_/g, ' ')}</option>
              ))}
            </select>
            <div className="relative min-w-[180px]">
              <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-b9-muted" />
              <input className="b9-input pl-9" placeholder="Name, mobile, ref…" value={q} onChange={(e) => setQ(e.target.value)} />
            </div>
          </>
        )}
      </div>

      {tab === 'reservations' ? (
        isLoading ? (
          <PageLoader />
        ) : (
          <Card>
            {reservations.length === 0 ? (
              <EmptyState title="No reservations for this view" hint="Create a new booking or pick another date." icon={<CalendarClock className="h-6 w-6" />} />
            ) : (
              <div className="overflow-x-auto">
                <table className="b9-table">
                  <thead>
                    <tr>
                      <th>Reference</th>
                      <th>Guest</th>
                      <th>Time</th>
                      <th>Party</th>
                      <th>Table</th>
                      <th>Status</th>
                      <th />
                    </tr>
                  </thead>
                  <tbody>
                    {reservations.map((r) => (
                      <tr key={r.id} className="cursor-pointer" onClick={() => setSelected(r)}>
                        <td className="font-medium text-b9-ivory">{r.referenceNumber}</td>
                        <td>
                          <p className="text-sm text-b9-ivory">{r.customerName}</p>
                          <p className="text-[11px] text-b9-muted">{r.mobile}</p>
                        </td>
                        <td className="text-xs text-b9-muted">
                          {fmtDate(r.reservationDate, 'dd MMM')} · {fmtTime(r.startTime)} – {fmtTime(r.endTime)}
                        </td>
                        <td className="text-xs text-b9-muted">{r.guestCount} guests</td>
                        <td className="text-xs">{r.tableNumber ? <span className="rounded-md bg-b9-surface2 px-2 py-0.5">{r.tableNumber}</span> : <span className="text-b9-muted">Unassigned</span>}</td>
                        <td><Badge status={r.status} /></td>
                        <td>
                          {canManage && r.status === 'CONFIRMED' && (
                            <Button size="sm" variant="secondary" onClick={(e) => { e.stopPropagation(); changeStatus.mutate({ id: r.id, next: 'SEATED' }); }}>
                              Seat
                            </Button>
                          )}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </Card>
        )
      ) : waitlist.length === 0 ? (
        <div className="b9-card">
          <EmptyState title="Waitlist is empty" hint="Walk-in guests waiting for a table appear here." icon={<Users className="h-6 w-6" />} />
        </div>
      ) : (
        <div className="grid gap-3 sm:grid-cols-2 xl:grid-cols-3">
          {waitlist.map((w) => (
            <div key={w.id} className="b9-card p-4">
              <div className="flex items-start justify-between">
                <div>
                  <p className="text-sm font-semibold text-b9-ivory">{w.customerName}</p>
                  <p className="flex items-center gap-1 text-[11px] text-b9-muted"><Phone className="h-3 w-3" /> {w.mobile}</p>
                </div>
                <Badge status={w.status} />
              </div>
              <div className="mt-3 flex items-center gap-4 text-xs text-b9-muted">
                <span className="flex items-center gap-1"><Users className="h-3.5 w-3.5" /> {w.partySize} guests</span>
                <span className="flex items-center gap-1"><Clock className="h-3.5 w-3.5" /> ~{w.estimatedWaitMinutes} min wait</span>
              </div>
              {w.notes && <p className="mt-2 text-[11px] italic text-b9-muted">“{w.notes}”</p>}
              {canManage && (
                <div className="mt-3 flex gap-2">
                  <Button size="sm" className="flex-1" loading={seatWaitlist.isPending} onClick={() => seatWaitlist.mutate(w.id)}>
                    Seat guest
                  </Button>
                  <Button size="sm" variant="ghost" onClick={() => apiPost(`/waitlist/${w.id}/status?status=CANCELLED`).then(() => queryClient.invalidateQueries({ queryKey: ['waitlist'] })).catch((e) => toastError('Failed', getErrorMessage(e)))}>
                    Cancel
                  </Button>
                </div>
              )}
            </div>
          ))}
        </div>
      )}

      {/* Reservation detail */}
      <Modal
        open={!!selected}
        onClose={() => setSelected(null)}
        title={selected ? `Reservation ${selected.referenceNumber}` : ''}
        size="md"
        footer={
          selected && canManage && (
            <>
              {selected.status === 'PENDING' && (
                <Button size="sm" variant="success" onClick={() => changeStatus.mutate({ id: selected.id, next: 'CONFIRMED' })}>Confirm</Button>
              )}
              {selected.status === 'CONFIRMED' && (
                <>
                  <Button size="sm" variant="secondary" onClick={() => { setAssignTable(selected); }}>Assign table</Button>
                  <Button size="sm" onClick={() => changeStatus.mutate({ id: selected.id, next: 'SEATED' })}>Seat guest</Button>
                </>
              )}
              {!['CANCELLED', 'COMPLETED', 'NO_SHOW'].includes(selected.status) && (
                <>
                  <Button size="sm" variant="ghost" onClick={() => changeStatus.mutate({ id: selected.id, next: 'NO_SHOW' })}>No-show</Button>
                  <Button size="sm" variant="danger" onClick={() => changeStatus.mutate({ id: selected.id, next: 'CANCELLED', reason: 'Cancelled by staff' })}>Cancel</Button>
                </>
              )}
            </>
          )
        }
      >
        {selected && (
          <div className="space-y-3 text-sm">
            <div className="flex flex-wrap gap-2">
              <Badge status={selected.status} />
              <Badge status={selected.source} />
              {selected.depositRequired && <Badge status={selected.depositStatus} />}
            </div>
            <div className="grid grid-cols-2 gap-3">
              <InfoItem label="Guest" value={selected.customerName} />
              <InfoItem label="Mobile" value={selected.mobile} />
              <InfoItem label="Date" value={fmtDate(selected.reservationDate, 'EEE, dd MMM yyyy')} />
              <InfoItem label="Time" value={`${fmtTime(selected.startTime)} – ${fmtTime(selected.endTime)}`} />
              <InfoItem label="Party size" value={`${selected.guestCount} guests`} />
              <InfoItem label="Table" value={selected.tableNumber ?? 'Not assigned'} />
            </div>
            {selected.occasion && <InfoItem label="Occasion" value={selected.occasion} />}
            {selected.specialRequests && (
              <div className="rounded-lg border border-b9-border bg-b9-bg/50 p-3 text-xs text-b9-muted">
                <p className="b9-eyebrow mb-1">Special requests</p>
                {selected.specialRequests}
              </div>
            )}
            {selected.depositRequired && (
              <div className="rounded-lg border border-b9-border bg-b9-bg/50 p-3 text-xs">
                <p className="b9-eyebrow mb-1">Deposit</p>
                <p className="text-b9-ivory">{selected.depositStatus === 'REFUNDED' ? 'Refunded' : 'Required'} · ₹{selected.depositAmount}</p>
              </div>
            )}
          </div>
        )}
      </Modal>

      {/* Assign table modal */}
      {assignTable && (
        <Modal open onClose={() => setAssignTable(null)} title="Assign table" size="md">
          <div className="grid gap-2 sm:grid-cols-2">
            {(plan?.tables ?? [])
              .filter((t) => !t.mergedIntoTableId && t.capacity >= assignTable.guestCount)
              .map((t) => (
                <button
                  key={t.id}
                  onClick={() => assign.mutate({ id: assignTable.id, tableId: t.id })}
                  className="flex items-center justify-between rounded-lg border border-b9-border bg-b9-bg/50 px-3 py-2.5 text-left transition hover:border-b9-gold/50"
                >
                  <div>
                    <p className="text-sm font-medium text-b9-ivory">{t.tableNumber}</p>
                    <p className="text-[11px] text-b9-muted">{t.capacity} seats · {t.status}</p>
                  </div>
                  <UserCheck className="h-4 w-4 text-b9-gold" />
                </button>
              ))}
          </div>
          {(plan?.tables ?? []).filter((t) => !t.mergedIntoTableId && t.capacity >= assignTable.guestCount).length === 0 && (
            <p className="py-6 text-center text-sm text-b9-muted">No table is large enough for {assignTable.guestCount} guests.</p>
          )}
        </Modal>
      )}

      {showNew && (
        <ReservationForm
          onClose={() => setShowNew(false)}
          tables={plan?.tables ?? []}
          sections={plan?.sections ?? []}
          onCreated={() => {
            setShowNew(false);
            queryClient.invalidateQueries({ queryKey: ['reservations'] });
            queryClient.invalidateQueries({ queryKey: ['floor-plan'] });
          }}
        />
      )}

      {showWaitlist && (
        <WaitlistForm
          sections={plan?.sections ?? []}
          onClose={() => setShowWaitlist(false)}
          onCreated={() => {
            setShowWaitlist(false);
            queryClient.invalidateQueries({ queryKey: ['waitlist'] });
          }}
        />
      )}
    </>
  );
}

function InfoItem({ label, value }: { label: string; value: string }) {
  return (
    <div className="rounded-lg border border-b9-border bg-b9-bg/50 px-3 py-2">
      <p className="text-[10px] uppercase tracking-wider text-b9-muted">{label}</p>
      <p className="mt-0.5 text-sm text-b9-ivory">{value}</p>
    </div>
  );
}

function ReservationForm({
  onClose,
  tables,
  sections,
  onCreated,
}: {
  onClose: () => void;
  tables: FloorPlan['tables'];
  sections: FloorPlan['sections'];
  onCreated: () => void;
}) {
  const { success, error: toastError } = useUiStore();
  const [form, setForm] = useState({
    customerName: '',
    mobile: '',
    email: '',
    reservationDate: todayISO(),
    startTime: '19:30',
    guestCount: 2,
    sectionId: '',
    tableId: '',
    occasion: '',
    specialRequests: '',
  });

  const create = useMutation({
    mutationFn: () =>
      apiPost('/reservations', {
        customerName: form.customerName.trim(),
        mobile: form.mobile.trim(),
        email: form.email.trim() || undefined,
        reservationDate: form.reservationDate,
        startTime: `${form.reservationDate}T${form.startTime}:00`,
        guestCount: Number(form.guestCount),
        sectionId: form.sectionId ? Number(form.sectionId) : undefined,
        tableId: form.tableId ? Number(form.tableId) : undefined,
        occasion: form.occasion.trim() || undefined,
        specialRequests: form.specialRequests.trim() || undefined,
        source: 'STAFF',
      }),
    onSuccess: () => {
      success('Reservation created');
      onCreated();
    },
    onError: (err) => toastError('Reservation failed', getErrorMessage(err)),
  });

  const eligibleTables = tables.filter((t) => !t.mergedIntoTableId && t.capacity >= form.guestCount);

  return (
    <Modal
      open
      onClose={onClose}
      title="New reservation"
      size="lg"
      footer={
        <>
          <Button variant="ghost" size="sm" onClick={onClose}>Cancel</Button>
          <Button size="sm" loading={create.isPending} disabled={!form.customerName.trim() || form.mobile.trim().length < 10} onClick={() => create.mutate()}>
            Create reservation
          </Button>
        </>
      }
    >
      <div className="grid gap-3 sm:grid-cols-2">
        <Input label="Guest name" value={form.customerName} onChange={(e) => setForm({ ...form, customerName: e.target.value })} />
        <Input label="Mobile" value={form.mobile} onChange={(e) => setForm({ ...form, mobile: e.target.value.replace(/\D/g, '').slice(0, 15) })} />
        <Input label="Email (optional)" type="email" value={form.email} onChange={(e) => setForm({ ...form, email: e.target.value })} />
        <Input label="Guests" type="number" min={1} max={100} value={form.guestCount} onChange={(e) => setForm({ ...form, guestCount: Math.max(1, Number(e.target.value)), tableId: '' })} />
        <Input label="Date" type="date" value={form.reservationDate} min={dateISO(new Date())} onChange={(e) => setForm({ ...form, reservationDate: e.target.value })} />
        <Input label="Start time" type="time" value={form.startTime} onChange={(e) => setForm({ ...form, startTime: e.target.value })} />
        <Select label="Section (optional)" value={form.sectionId} onChange={(e) => setForm({ ...form, sectionId: e.target.value, tableId: '' })}>
          <option value="">Any section</option>
          {sections.map((s) => (
            <option key={s.id} value={s.id}>{s.name}</option>
          ))}
        </Select>
        <Select label="Specific table (optional)" value={form.tableId} onChange={(e) => setForm({ ...form, tableId: e.target.value })}>
          <option value="">Auto-assign best available</option>
          {eligibleTables
            .filter((t) => !form.sectionId || String(t.sectionId) === form.sectionId)
            .map((t) => (
              <option key={t.id} value={t.id}>{t.tableNumber} · {t.capacity} seats</option>
            ))}
        </Select>
        <Input label="Occasion (optional)" placeholder="Birthday, Anniversary…" value={form.occasion} onChange={(e) => setForm({ ...form, occasion: e.target.value })} />
        <div className="sm:col-span-2">
          <Textarea label="Special requests" value={form.specialRequests} onChange={(e) => setForm({ ...form, specialRequests: e.target.value })} />
        </div>
      </div>
    </Modal>
  );
}

function WaitlistForm({
  sections,
  onClose,
  onCreated,
}: {
  sections: FloorPlan['sections'];
  onClose: () => void;
  onCreated: () => void;
}) {
  const { success, error: toastError } = useUiStore();
  const [form, setForm] = useState({ customerName: '', mobile: '', partySize: 2, preferredSectionId: '', notes: '' });
  const create = useMutation({
    mutationFn: () =>
      apiPost('/waitlist', {
        customerName: form.customerName.trim(),
        mobile: form.mobile.trim(),
        partySize: Number(form.partySize),
        preferredSectionId: form.preferredSectionId ? Number(form.preferredSectionId) : undefined,
        notes: form.notes.trim() || undefined,
      }),
    onSuccess: () => {
      success('Added to waitlist');
      onCreated();
    },
    onError: (err) => toastError('Could not add to waitlist', getErrorMessage(err)),
  });

  return (
    <Modal
      open
      onClose={onClose}
      title="Add to waitlist"
      size="md"
      footer={
        <>
          <Button variant="ghost" size="sm" onClick={onClose}>Cancel</Button>
          <Button size="sm" loading={create.isPending} disabled={!form.customerName.trim() || form.mobile.trim().length < 10} onClick={() => create.mutate()}>
            Add to waitlist
          </Button>
        </>
      }
    >
      <div className="grid gap-3 sm:grid-cols-2">
        <Input label="Guest name" value={form.customerName} onChange={(e) => setForm({ ...form, customerName: e.target.value })} />
        <Input label="Mobile" value={form.mobile} onChange={(e) => setForm({ ...form, mobile: e.target.value.replace(/\D/g, '').slice(0, 15) })} />
        <Input label="Party size" type="number" min={1} max={50} value={form.partySize} onChange={(e) => setForm({ ...form, partySize: Math.max(1, Number(e.target.value)) })} />
        <Select label="Preferred section" value={form.preferredSectionId} onChange={(e) => setForm({ ...form, preferredSectionId: e.target.value })}>
          <option value="">No preference</option>
          {sections.map((s) => (
            <option key={s.id} value={s.id}>{s.name}</option>
          ))}
        </Select>
        <div className="sm:col-span-2">
          <Textarea label="Notes" value={form.notes} onChange={(e) => setForm({ ...form, notes: e.target.value })} />
        </div>
      </div>
    </Modal>
  );
}
