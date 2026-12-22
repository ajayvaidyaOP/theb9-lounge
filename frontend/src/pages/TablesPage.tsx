import { useMemo, useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { clsx } from 'clsx';
import {
  Users, Plus, RefreshCw, QrCode, KeyRound, Sofa, Armchair, DoorOpen, GitMerge, Settings2, Clock,
} from 'lucide-react';
import { apiGet, apiPatch, apiPost, apiPut, getErrorMessage, stomp } from '@/lib/api';
import { useAuthStore } from '@/stores/authStore';
import { useUiStore } from '@/stores/uiStore';
import type { FloorPlan, FloorTable } from '@/types';
import { PageHeader } from '@/components/AppLayout';
import { Badge, Button, Card, Modal, PageLoader, Select, StatCard, Input, LoadErrorCard } from '@/components/ui';
import { money, fmtDateTime } from '@/lib/format';
import { useEffect } from 'react';

const STATUS_DOT: Record<string, string> = {
  AVAILABLE: 'bg-b9-success',
  OCCUPIED: 'bg-b9-warning',
  BILLING: 'bg-b9-rose',
  RESERVED: 'bg-b9-info',
  MERGED: 'bg-b9-muted',
};

const TABLE_SHAPE: Record<string, string> = {
  square: 'rounded-xl',
  round: 'rounded-full',
  rectangle: 'rounded-xl',
  oval: 'rounded-full',
};

export function TablesPage() {
  const queryClient = useQueryClient();
  const { hasPermission } = useAuthStore();
  const { success, error: toastError } = useUiStore();
  const [floorFilter, setFloorFilter] = useState<number | 'all'>('all');
  const [selected, setSelected] = useState<FloorTable | null>(null);
  const [showAddTable, setShowAddTable] = useState(false);
  const [staffCode, setStaffCode] = useState<{ table: FloorTable; code: string } | null>(null);
  const [layoutEdit, setLayoutEdit] = useState(false);

  const canManageFloor = hasPermission('TABLE_MANAGE') || hasPermission('FLOOR_MANAGE');
  const canManageQr = hasPermission('QR_MANAGE');

  const { data: plan, isLoading, isError: planError, refetch: refetchPlan, isFetching: fetchingPlan } = useQuery<FloorPlan>({
    queryKey: ['floor-plan'],
    queryFn: () => apiGet('/floor-plan'),
    // Poll quickly while the load is failing so the floor heals on its own, then
    // fall back to the regular 20s live refresh once data is on screen.
    refetchInterval: (q) => (q.state.status === 'error' ? 4000 : 20000),
  });

  // Realtime table updates
  useEffect(() => {
    const off = stomp.subscribe('/topic/tables', () => {
      queryClient.invalidateQueries({ queryKey: ['floor-plan'] });
    });
    return off;
  }, [queryClient]);

  const tables = useMemo(() => {
    const list = plan?.tables ?? [];
    return floorFilter === 'all' ? list : list.filter((t) => t.floorId === floorFilter);
  }, [plan, floorFilter]);

  const sectionsById = useMemo(() => {
    const m = new Map<number, string>();
    for (const s of plan?.sections ?? []) m.set(s.id, s.name);
    return m;
  }, [plan]);

  const issueCode = useMutation({
    mutationFn: (tableId: number) => apiPost<{ code: string }>(`/admin/tables/${tableId}/staff-code`),
    onSuccess: (res, tableId) => {
      const table = plan?.tables.find((t) => t.id === tableId);
      if (table) setStaffCode({ table, code: res.code });
    },
    onError: (err) => toastError('Could not issue table code', getErrorMessage(err)),
  });

  const generateQr = useMutation({
    mutationFn: (tableId: number) => apiPost(`/admin/qr-codes/table/${tableId}/generate`),
    onSuccess: () => {
      success('QR code generated', 'A fresh secure token is now active for this table.');
      queryClient.invalidateQueries({ queryKey: ['floor-plan'] });
      setSelected(null);
    },
    onError: (err) => toastError('QR generation failed', getErrorMessage(err)),
  });

  const updateLayout = useMutation({
    mutationFn: (body: { tableId: number; posX: number; posY: number }[]) => apiPut('/floor-plan/layout', { tables: body }),
    onSuccess: () => {
      success('Layout saved');
      setLayoutEdit(false);
      queryClient.invalidateQueries({ queryKey: ['floor-plan'] });
    },
    onError: (err) => toastError('Layout save failed', getErrorMessage(err)),
  });

  const mergeTables = useMutation({
    mutationFn: ({ primaryTableId, secondaryTableIds }: { primaryTableId: number; secondaryTableIds: number[] }) =>
      apiPost('/tables/merge', { primaryTableId, secondaryTableIds }),
    onSuccess: () => {
      success('Tables merged');
      queryClient.invalidateQueries({ queryKey: ['floor-plan'] });
      setSelected(null);
    },
    onError: (err) => toastError('Could not merge tables', getErrorMessage(err)),
  });

  if (isLoading) return <PageLoader />;

  // Never show "0 tables" because a request failed — that reads as an empty floor.
  if (!plan && planError) {
    return (
      <>
        <PageHeader
          eyebrow="Service floor"
          title="Floor & Tables"
          subtitle="Live table status, reservations and QR ordering readiness across all floors"
        />
        <LoadErrorCard
          title="Floor plan is taking a moment to load"
          message={getErrorMessage(planError)}
          retrying={fetchingPlan}
          onRetry={() => refetchPlan()}
        />
      </>
    );
  }

  const stats = plan?.stats ?? { total: 0, occupied: 0, available: 0, capacity: 0 };
  const occupancy = stats.total > 0 ? Math.round((stats.occupied / stats.total) * 100) : 0;

  return (
    <>
      <PageHeader
        eyebrow="Service floor"
        title="Floor & Tables"
        subtitle="Live table status, reservations and QR ordering readiness across all floors"
        actions={
          <>
            <Button variant="ghost" size="sm" icon={<RefreshCw className="h-4 w-4" />} onClick={() => queryClient.invalidateQueries({ queryKey: ['floor-plan'] })}>
              Refresh
            </Button>
            {canManageFloor && (
              <Button size="sm" icon={<Plus className="h-4 w-4" />} onClick={() => setShowAddTable(true)}>
                Add table
              </Button>
            )}
          </>
        }
      />

      <div className="mb-5 grid gap-3 sm:grid-cols-2 xl:grid-cols-4">
        <StatCard label="Total tables" value={stats.total} sub={`${stats.capacity} covers`} icon={<Sofa className="h-5 w-5" />} />
        <StatCard label="Occupied" value={stats.occupied} sub={`${occupancy}% occupancy`} icon={<Users className="h-5 w-5" />} accent="amber" />
        <StatCard label="Available" value={stats.available} sub="Ready to seat guests" icon={<Armchair className="h-5 w-5" />} accent="green" />
        <StatCard label="Floors / Sections" value={`${plan?.floors.length ?? 0} / ${plan?.sections.length ?? 0}`} sub="Active zones" icon={<DoorOpen className="h-5 w-5" />} accent="blue" />
      </div>

      {/* Floor filter */}
      <div className="mb-4 flex flex-wrap items-center gap-2">
        <button
          onClick={() => setFloorFilter('all')}
          className={clsx(
            'rounded-lg border px-3 py-1.5 text-xs font-medium transition',
            floorFilter === 'all' ? 'border-b9-gold bg-b9-gold/10 text-b9-gold' : 'border-b9-border bg-b9-surface text-b9-muted hover:text-b9-ivory',
          )}
        >
          All floors
        </button>
        {plan?.floors.map((f) => (
          <button
            key={f.id}
            onClick={() => setFloorFilter(f.id)}
            className={clsx(
              'rounded-lg border px-3 py-1.5 text-xs font-medium transition',
              floorFilter === f.id ? 'border-b9-gold bg-b9-gold/10 text-b9-gold' : 'border-b9-border bg-b9-surface text-b9-muted hover:text-b9-ivory',
            )}
          >
            {f.name}
          </button>
        ))}
        <div className="ml-auto flex items-center gap-3 text-[11px] text-b9-muted">
          {[
            ['Available', 'bg-b9-success'],
            ['Occupied', 'bg-b9-warning'],
            ['Billing', 'bg-b9-rose'],
          ].map(([label, color]) => (
            <span key={label} className="flex items-center gap-1.5">
              <span className={clsx('h-2 w-2 rounded-full', color)} /> {label}
            </span>
          ))}
        </div>
      </div>

      {/* Floor grid */}
      <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-4">
        {tables.map((t) => (
          <button
            key={t.id}
            onClick={() => setSelected(t)}
            className={clsx(
              'b9-card group relative overflow-hidden p-4 text-left transition hover:border-b9-gold/50',
              t.status === 'AVAILABLE' && 'border-b9-success/25',
              t.status === 'OCCUPIED' && 'border-b9-warning/30',
              t.status === 'BILLING' && 'border-b9-rose/50',
            )}
          >
            <div className="flex items-start justify-between">
              <div>
                <p className="text-lg font-semibold text-b9-ivory">{t.tableNumber}</p>
                <p className="text-[11px] text-b9-muted">{t.name}</p>
              </div>
              <span className="flex items-center gap-1.5 rounded-full border border-b9-border bg-b9-surface2 px-2 py-0.5 text-[10px] font-semibold uppercase text-b9-muted">
                <span className={clsx('h-1.5 w-1.5 rounded-full', STATUS_DOT[t.status] ?? 'bg-b9-muted')} />
                {t.status}
              </span>
            </div>

            <div className="mt-3 flex items-center gap-3 text-[11px] text-b9-muted">
              <span className="flex items-center gap-1">
                <Users className="h-3.5 w-3.5" /> {t.capacity} seats
              </span>
              {t.sectionId && <span>{sectionsById.get(t.sectionId) ?? '—'}</span>}
              {t.qrOrderingEnabled && (
                <span className="flex items-center gap-1 text-b9-gold">
                  <QrCode className="h-3.5 w-3.5" /> QR
                </span>
              )}
            </div>

            {t.openOrders.length > 0 && (
              <div className="mt-3 space-y-1 border-t border-b9-border pt-2.5">
                {t.openOrders.slice(0, 2).map((o) => (
                  <div key={o.id} className="flex items-center justify-between text-[11px]">
                    <span className="text-b9-ivory">{o.orderNumber}</span>
                    <span className="text-b9-gold">{money(o.totalAmount)}</span>
                  </div>
                ))}
                {t.openOrders.length > 2 && <p className="text-[10px] text-b9-muted">+{t.openOrders.length - 2} more</p>}
              </div>
            )}

            {t.activeSession && (
              <div className="mt-2 flex items-center gap-1.5 text-[10px] text-b9-success">
                <span className="h-1.5 w-1.5 animate-pulse rounded-full bg-b9-success" />
                QR session active · {t.activeSession.verificationMethod}
              </div>
            )}
          </button>
        ))}
      </div>

      {tables.length === 0 && (
        <div className="b9-card px-6 py-16 text-center">
          <p className="text-sm text-b9-muted">No tables on this floor yet.</p>
        </div>
      )}

      {/* Table detail modal */}
      <Modal
        open={!!selected}
        onClose={() => setSelected(null)}
        title={selected ? `Table ${selected.tableNumber} · ${selected.name}` : ''}
        size="lg"
        footer={
          selected && (
            <>
              {canManageQr && (
                <Button variant="outline" size="sm" icon={<QrCode className="h-3.5 w-3.5" />} loading={generateQr.isPending} onClick={() => generateQr.mutate(selected.id)}>
                  Regenerate QR
                </Button>
              )}
              {canManageQr && (
                <Button variant="secondary" size="sm" icon={<KeyRound className="h-3.5 w-3.5" />} loading={issueCode.isPending} onClick={() => issueCode.mutate(selected.id)}>
                  Issue staff code
                </Button>
              )}
              <Button size="sm" onClick={() => setSelected(null)}>Close</Button>
            </>
          )
        }
      >
        {selected && (
          <div className="space-y-4">
            <div className="grid grid-cols-2 gap-3 sm:grid-cols-4">
              {[
                ['Capacity', `${selected.capacity} seats`],
                ['Type', selected.tableType],
                ['Shape', selected.shape],
                ['Status', selected.status],
              ].map(([k, v]) => (
                <div key={k} className="rounded-lg border border-b9-border bg-b9-bg/60 px-3 py-2">
                  <p className="text-[10px] uppercase tracking-wider text-b9-muted">{k}</p>
                  <p className="mt-0.5 text-sm font-medium text-b9-ivory">{v}</p>
                </div>
              ))}
            </div>

            {selected.assignedWaiterName && (
              <p className="text-xs text-b9-muted">
                Assigned waiter: <span className="text-b9-ivory">{selected.assignedWaiterName}</span>
              </p>
            )}

            <div>
              <p className="b9-eyebrow mb-2">Open orders</p>
              {selected.openOrders.length === 0 ? (
                <p className="rounded-lg border border-b9-border bg-b9-bg/60 px-3 py-3 text-xs text-b9-muted">No open orders on this table.</p>
              ) : (
                <div className="space-y-2">
                  {selected.openOrders.map((o) => (
                    <div key={o.id} className="flex items-center justify-between rounded-lg border border-b9-border bg-b9-bg/60 px-3 py-2">
                      <div>
                        <p className="text-sm font-medium text-b9-ivory">{o.orderNumber}</p>
                        <p className="text-[10px] text-b9-muted">{o.status.replace(/_/g, ' ')}</p>
                      </div>
                      <div className="flex items-center gap-2">
                        <span className="text-sm font-semibold text-b9-gold">{money(o.totalAmount)}</span>
                        <Badge status={o.paymentStatus} />
                      </div>
                    </div>
                  ))}
                </div>
              )}
            </div>

            {selected.todayReservations.length > 0 && (
              <div>
                <p className="b9-eyebrow mb-2">Today's reservations</p>
                <div className="space-y-2">
                  {selected.todayReservations.map((r) => (
                    <div key={r.id} className="flex items-center justify-between rounded-lg border border-b9-border bg-b9-bg/60 px-3 py-2 text-xs">
                      <div>
                        <p className="font-medium text-b9-ivory">{r.customerName}</p>
                        <p className="text-[10px] text-b9-muted">{r.guestCount} guests · {fmtDateTime(r.startTime)}</p>
                      </div>
                      <Badge status={r.status} />
                    </div>
                  ))}
                </div>
              </div>
            )}

            {selected.activeSession && (
              <div className="rounded-lg border border-b9-success/30 bg-b9-success/10 px-3 py-2.5 text-xs text-b9-success">
                <p className="font-medium">QR table session active</p>
                <p className="mt-0.5 text-[11px] text-b9-muted">
                  Verified via {selected.activeSession.verificationMethod} · expires {fmtDateTime(selected.activeSession.expiresAt)}
                </p>
              </div>
            )}
          </div>
        )}
      </Modal>

      {/* Staff code modal */}
      <Modal open={!!staffCode} onClose={() => setStaffCode(null)} title="Table verification code" size="sm">
        {staffCode && (
          <div className="text-center">
            <p className="text-xs text-b9-muted">Share this 4-digit code with the guest at table {staffCode.table.tableNumber}</p>
            <p className="my-5 font-display text-5xl font-bold tracking-[0.25em] text-b9-gold">{staffCode.code}</p>
            <p className="text-[11px] text-b9-muted">Valid only for this table's active session.</p>
            <Button className="mt-5 w-full" onClick={() => setStaffCode(null)}>Done</Button>
          </div>
        )}
      </Modal>

      {/* Add table modal */}
      {showAddTable && plan && (
        <AddTableModal
          floors={plan.floors}
          sections={plan.sections}
          onClose={() => setShowAddTable(false)}
          onCreated={() => {
            setShowAddTable(false);
            queryClient.invalidateQueries({ queryKey: ['floor-plan'] });
          }}
        />
      )}
    </>
  );
}

function AddTableModal({
  floors,
  sections,
  onClose,
  onCreated,
}: {
  floors: FloorPlan['floors'];
  sections: FloorPlan['sections'];
  onClose: () => void;
  onCreated: () => void;
}) {
  const { success, error: toastError } = useUiStore();
  const [form, setForm] = useState({
    tableNumber: '',
    name: '',
    capacity: 4,
    floorId: floors[0]?.id ?? 0,
    sectionId: '' as string | number,
    tableType: 'STANDARD',
    shape: 'square',
  });

  const create = useMutation({
    mutationFn: () =>
      apiPost('/tables', {
        tableNumber: form.tableNumber.trim(),
        name: form.name.trim() || undefined,
        capacity: Number(form.capacity),
        floorId: Number(form.floorId),
        sectionId: form.sectionId ? Number(form.sectionId) : undefined,
        tableType: form.tableType,
        shape: form.shape,
      }),
    onSuccess: () => {
      success('Table created');
      onCreated();
    },
    onError: (err) => toastError('Could not create table', getErrorMessage(err)),
  });

  return (
    <Modal
      open
      onClose={onClose}
      title="Add table"
      footer={
        <>
          <Button variant="ghost" size="sm" onClick={onClose}>Cancel</Button>
          <Button size="sm" loading={create.isPending} disabled={!form.tableNumber.trim() || !form.floorId} onClick={() => create.mutate()}>
            Create table
          </Button>
        </>
      }
    >
      <div className="grid gap-3 sm:grid-cols-2">
        <Input label="Table number" placeholder="e.g. T19" value={form.tableNumber} onChange={(e) => setForm({ ...form, tableNumber: e.target.value })} />
        <Input label="Display name" placeholder="Optional" value={form.name} onChange={(e) => setForm({ ...form, name: e.target.value })} />
        <Input label="Capacity" type="number" min={1} max={50} value={form.capacity} onChange={(e) => setForm({ ...form, capacity: Number(e.target.value) })} />
        <Select label="Floor" value={form.floorId} onChange={(e) => setForm({ ...form, floorId: Number(e.target.value), sectionId: '' })}>
          {floors.map((f) => (
            <option key={f.id} value={f.id}>{f.name}</option>
          ))}
        </Select>
        <Select label="Section" value={form.sectionId} onChange={(e) => setForm({ ...form, sectionId: e.target.value })}>
          <option value="">No section</option>
          {sections.filter((s) => s.floorId === Number(form.floorId)).map((s) => (
            <option key={s.id} value={s.id}>{s.name}</option>
          ))}
        </Select>
        <Select label="Table type" value={form.tableType} onChange={(e) => setForm({ ...form, tableType: e.target.value })}>
          {['STANDARD', 'BOOTH', 'HIGH_TOP', 'OUTDOOR', 'PRIVATE'].map((t) => (
            <option key={t} value={t}>{t.replace(/_/g, ' ')}</option>
          ))}
        </Select>
        <Select label="Shape" value={form.shape} onChange={(e) => setForm({ ...form, shape: e.target.value })}>
          {['square', 'round', 'rectangle', 'oval'].map((s) => (
            <option key={s} value={s}>{s}</option>
          ))}
        </Select>
      </div>
    </Modal>
  );
}
