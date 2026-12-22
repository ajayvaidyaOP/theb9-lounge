import { useMemo, useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { clsx } from 'clsx';
import {
  Search, RefreshCw, ShoppingBag, Eye, Plus, X, ChefHat, Wine, CheckCircle2, Clock,
  Ban, ReceiptText, Trash2, ArrowRight, Users, IndianRupee,
} from 'lucide-react';
import { apiGet, apiPost, getErrorMessage, stomp } from '@/lib/api';
import { useAuthStore } from '@/stores/authStore';
import { useUiStore } from '@/stores/uiStore';
import type { OrderView, PageResponse } from '@/types';
import { PageHeader } from '@/components/AppLayout';
import { Badge, Button, Card, EmptyState, Input, Modal, PageLoader, Select, Textarea, LoadErrorCard } from '@/components/ui';
import { fmtDateTime, money, smartLabel, todayISO } from '@/lib/format';
import { useEffect } from 'react';
import { OrderBuilder } from '@/components/OrderBuilder';

const STATUS_TABS = [
  { id: '', label: 'All' },
  { id: 'NEW', label: 'New' },
  { id: 'ACCEPTED', label: 'Accepted' },
  { id: 'PREPARING', label: 'Preparing' },
  { id: 'READY', label: 'Ready' },
  { id: 'SERVED', label: 'Served' },
  { id: 'BILLING_REQUESTED', label: 'Billing' },
  { id: 'COMPLETED', label: 'Completed' },
  { id: 'CANCELLED', label: 'Cancelled' },
];

export function OrdersPage() {
  const queryClient = useQueryClient();
  const { hasPermission } = useAuthStore();
  const { success, error: toastError } = useUiStore();
  const [status, setStatus] = useState('');
  const [date, setDate] = useState(todayISO());
  const [q, setQ] = useState('');
  const [selected, setSelected] = useState<OrderView | null>(null);
  const [showNew, setShowNew] = useState(false);
  const [cancelTarget, setCancelTarget] = useState<{ orderId: number; itemId?: number } | null>(null);
  const [cancelReason, setCancelReason] = useState('');
  const [addItemsTo, setAddItemsTo] = useState<OrderView | null>(null);

  const canManage = hasPermission('ORDER_MANAGE');
  const canCancel = hasPermission('ORDER_CANCEL');
  const canCreate = hasPermission('ORDER_CREATE');
  const canBill = hasPermission('BILLING_MANAGE');

  const { data, isLoading, isFetching, refetch, isError: ordersError } = useQuery<PageResponse<OrderView>>({
    queryKey: ['orders', status, date, q],
    refetchInterval: (q) => (q.state.status === 'error' ? 4000 : false),
    queryFn: () =>
      apiGet('/orders', {
        page: 0,
        size: 100,
        ...(status ? { status } : {}),
        ...(date ? { date } : {}),
        ...(q.trim() ? { q: q.trim() } : {}),
      }),
  });

  useEffect(() => {
    const off1 = stomp.subscribe('/topic/tables', () => queryClient.invalidateQueries({ queryKey: ['orders'] }));
    const off2 = stomp.subscribe('/topic/kitchen', () => queryClient.invalidateQueries({ queryKey: ['orders'] }));
    const off3 = stomp.subscribe('/topic/bar', () => queryClient.invalidateQueries({ queryKey: ['orders'] }));
    return () => {
      off1();
      off2();
      off3();
    };
  }, [queryClient]);

  const orders = useMemo(() => data?.content ?? [], [data]);

  // Keep the open order in sync with refreshed list data.
  useEffect(() => {
    if (!selected) return;
    const fresh = orders.find((o) => o.id === selected.id);
    if (fresh && fresh !== selected) setSelected(fresh);
  }, [orders, selected]);

  const statusMutation = useMutation({
    mutationFn: ({ id, next, reason }: { id: number; next: string; reason?: string }) =>
      apiPost<OrderView>(`/orders/${id}/status`, { status: next, reason }),
    onSuccess: (updated) => {
      success('Order updated', `${smartLabel(updated.status)} · ${updated.orderNumber}`);
      queryClient.invalidateQueries({ queryKey: ['orders'] });
      setSelected(updated);
    },
    onError: (err) => toastError('Status update failed', getErrorMessage(err)),
  });

  const cancelMutation = useMutation({
    mutationFn: async ({ orderId, itemId, reason }: { orderId: number; itemId?: number; reason: string }) => {
      if (itemId) {
        return apiPost<OrderView>(`/orders/${orderId}/items/${itemId}/cancel`, { reason });
      }
      return apiPost<OrderView>(`/orders/${orderId}/cancel`, { reason });
    },
    onSuccess: () => {
      success('Cancelled', 'The order has been updated.');
      setCancelTarget(null);
      setCancelReason('');
      queryClient.invalidateQueries({ queryKey: ['orders'] });
    },
    onError: (err) => toastError('Cancellation failed', getErrorMessage(err)),
  });

  const requestBill = useMutation({
    mutationFn: (id: number) => apiPost<OrderView>(`/orders/${id}/request-bill`),
    onSuccess: (updated) => {
      success('Bill requested');
      queryClient.invalidateQueries({ queryKey: ['orders'] });
      setSelected(updated);
    },
    onError: (err) => toastError('Could not request bill', getErrorMessage(err)),
  });

  const accept = useMutation({
    mutationFn: (id: number) => apiPost<OrderView>(`/orders/${id}/accept`),
    onSuccess: (updated) => {
      success('Order accepted');
      queryClient.invalidateQueries({ queryKey: ['orders'] });
      setSelected(updated);
    },
    onError: (err) => toastError('Accept failed', getErrorMessage(err)),
  });

  const nextStatus = (o: OrderView): { next: string; label: string } | null => {
    switch (o.status) {
      case 'NEW':
        return { next: 'ACCEPTED', label: 'Accept order' };
      case 'ACCEPTED':
        return { next: 'PREPARING', label: 'Start preparing' };
      case 'READY':
        return { next: 'SERVED', label: 'Mark served' };
      case 'SERVED':
        return { next: 'BILLING_REQUESTED', label: 'Request bill' };
      case 'BILLING_REQUESTED':
        return { next: 'COMPLETED', label: 'Complete order' };
      default:
        return null;
    }
  };

  return (
    <>
      <PageHeader
        eyebrow="Service"
        title="Orders"
        subtitle="All ticket types — QR, waiter-assisted, walk-in and bar"
        actions={
          <>
            <Button variant="ghost" size="sm" icon={<RefreshCw className={clsx('h-4 w-4', isFetching && 'animate-spin')} />} onClick={() => refetch()}>
              Refresh
            </Button>
            {canCreate && (
              <Button size="sm" icon={<Plus className="h-4 w-4" />} onClick={() => setShowNew(true)}>
                New order
              </Button>
            )}
          </>
        }
      />

      <div className="mb-4 flex flex-wrap gap-2">
        <div className="relative min-w-[220px] flex-1">
          <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-b9-muted" />
          <input data-b9-orders-search className="b9-input pl-9" placeholder="Search order number…" value={q} onChange={(e) => setQ(e.target.value)} />
        </div>
        <select className="b9-input w-auto" value={status} onChange={(e) => setStatus(e.target.value)}>
          {STATUS_TABS.map((t) => (
            <option key={t.id} value={t.id}>{t.label}</option>
          ))}
        </select>
        <input className="b9-input w-auto" type="date" value={date} onChange={(e) => setDate(e.target.value)} />
        {date && (
          <Button variant="ghost" size="sm" onClick={() => setDate('')}>Clear date</Button>
        )}
      </div>

      {isLoading ? (
        <PageLoader />
      ) : !data && ordersError ? (
        <LoadErrorCard
          title="Orders are taking a moment to load"
          message={getErrorMessage(ordersError)}
          retrying={isFetching}
          onRetry={() => refetch()}
        />
      ) : (
        <Card>
          {orders.length === 0 ? (
            <EmptyState title="No orders found" hint="Adjust the filters or create a new order." icon={<ShoppingBag className="h-6 w-6" />} />
          ) : (
            <div className="overflow-x-auto">
              <table className="b9-table">
                <thead>
                  <tr>
                    <th>Order</th>
                    <th>Table</th>
                    <th>Type</th>
                    <th>Items</th>
                    <th>Total</th>
                    <th>Payment</th>
                    <th>Status</th>
                    <th>Placed</th>
                    <th />
                  </tr>
                </thead>
                <tbody>
                  {orders.map((o) => (
                    <tr key={o.id} className="cursor-pointer" onClick={() => setSelected(o)}>
                      <td className="font-medium text-b9-ivory">{o.orderNumber}</td>
                      <td>{o.tableNumber ? <span className="rounded-md bg-b9-surface2 px-2 py-0.5 text-xs">{o.tableNumber}</span> : '—'}</td>
                      <td className="text-xs text-b9-muted">{smartLabel(o.orderType)}</td>
                      <td className="text-xs text-b9-muted">{o.items.length}</td>
                      <td className="font-medium text-b9-gold">{money(o.totalAmount)}</td>
                      <td><Badge status={o.paymentStatus} /></td>
                      <td><Badge status={o.status} /></td>
                      <td className="text-xs text-b9-muted">{fmtDateTime(o.placedAt)}</td>
                      <td>
                        <Eye className="h-4 w-4 text-b9-muted" />
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </Card>
      )}

      {/* Order detail modal */}
      <Modal
        open={!!selected}
        onClose={() => setSelected(null)}
        title={selected ? `Order ${selected.orderNumber}` : ''}
        size="xl"
        footer={
          selected && (
            <>
              {canManage && selected.status === 'NEW' && (
                <Button size="sm" loading={accept.isPending} onClick={() => accept.mutate(selected.id)}>
                  Accept order
                </Button>
              )}
              {canManage && nextStatus(selected) && selected.status !== 'NEW' && (
                <Button
                  size="sm"
                  loading={statusMutation.isPending}
                  icon={<ArrowRight className="h-3.5 w-3.5" />}
                  onClick={() => statusMutation.mutate({ id: selected.id, next: nextStatus(selected)!.next })}
                >
                  {nextStatus(selected)!.label}
                </Button>
              )}
              {canManage && !['COMPLETED', 'CANCELLED'].includes(selected.status) && (
                <Button variant="secondary" size="sm" icon={<Plus className="h-3.5 w-3.5" />} onClick={() => { setAddItemsTo(selected); setSelected(null); }}>
                  Add items
                </Button>
              )}
              {canBill && selected.status === 'BILLING_REQUESTED' && (
                <Button variant="outline" size="sm" icon={<ReceiptText className="h-3.5 w-3.5" />} onClick={() => (window.location.href = '/billing')}>
                  Go to billing
                </Button>
              )}
              {canCancel && !['COMPLETED', 'CANCELLED'].includes(selected.status) && (
                <Button variant="danger" size="sm" icon={<Ban className="h-3.5 w-3.5" />} onClick={() => { setCancelTarget({ orderId: selected.id }); setCancelReason(''); }}>
                  Cancel order
                </Button>
              )}
            </>
          )
        }
      >
        {selected && (
          <div className="space-y-4">
            <div className="flex flex-wrap items-center gap-2">
              <Badge status={selected.status} />
              <Badge status={selected.paymentStatus} />
              <span className="text-xs text-b9-muted">
                {smartLabel(selected.orderType)} · {selected.guestCount} guests
                {selected.tableNumber ? ` · Table ${selected.tableNumber}` : ''}
                {selected.waiterName ? ` · ${selected.waiterName}` : ''}
              </span>
            </div>

            <div className="space-y-2">
              {selected.items.map((it) => (
                <div key={it.id} className="flex items-start justify-between gap-3 rounded-lg border border-b9-border bg-b9-bg/50 p-3">
                  <div className="min-w-0">
                    <div className="flex flex-wrap items-center gap-2">
                      <span
                        className={clsx(
                          'inline-block h-2.5 w-2.5 rounded-sm border',
                          it.isAlcoholic ? 'border-burgundy-400 bg-b9-burgundy' : 'border-b9-success bg-b9-success',
                        )}
                      />
                      <p className="text-sm font-medium text-b9-ivory">
                        {it.quantity}× {it.itemName}
                        {it.variantName && <span className="text-b9-muted"> · {it.variantName}</span>}
                      </p>
                      <Badge status={it.status} />
                      {it.isComplimentary && <Badge status="COMPLIMENTARY" />}
                    </div>
                    {it.modifiers.length > 0 && (
                      <p className="mt-0.5 text-[11px] text-b9-muted">+ {it.modifiers.map((m) => m.modifierName).join(', ')}</p>
                    )}
                    {it.specialInstructions && <p className="mt-0.5 text-[11px] italic text-b9-warning">“{it.specialInstructions}”</p>}
                    {it.cancelReason && <p className="mt-0.5 text-[11px] text-b9-error">Cancelled: {it.cancelReason}</p>}
                  </div>
                  <div className="text-right">
                    <p className="text-sm font-semibold text-b9-ivory">{money(it.lineTotal)}</p>
                    <p className="text-[10px] text-b9-muted">₹{Number(it.unitPrice).toFixed(2)} ea · GST {Number(it.taxRatePercent).toFixed(0)}%</p>
                    {canCancel && !['CANCELLED', 'READY', 'SERVED'].includes(it.status) && selected.status !== 'COMPLETED' && (
                      <button
                        onClick={() => { setCancelTarget({ orderId: selected.id, itemId: it.id }); setCancelReason(''); }}
                        className="mt-1 inline-flex items-center gap-1 text-[10px] text-b9-error hover:underline"
                      >
                        <Trash2 className="h-3 w-3" /> Cancel item
                      </button>
                    )}
                  </div>
                </div>
              ))}
            </div>

            <div className="grid gap-3 sm:grid-cols-2">
              <div className="rounded-xl border border-b9-border bg-b9-bg/50 p-4 text-sm">
                <p className="b9-eyebrow mb-2">Bill summary</p>
                <SummaryRow label="Subtotal" value={money(selected.subtotal)} />
                <SummaryRow label="Discount" value={`− ${money(selected.discountTotal)}`} />
                <SummaryRow label="Taxable" value={money(selected.taxableAmount)} />
                <SummaryRow label="CGST" value={money(selected.cgstTotal)} />
                <SummaryRow label="SGST" value={money(selected.sgstTotal)} />
                <SummaryRow label="Service charge" value={money(selected.serviceCharge)} />
                <SummaryRow label="Round off" value={money(selected.roundOff)} />
                <div className="mt-2 flex justify-between border-t border-b9-border pt-2 text-base font-semibold">
                  <span className="text-b9-ivory">Total</span>
                  <span className="text-b9-gold">{money(selected.totalAmount)}</span>
                </div>
                <SummaryRow label="Paid" value={money(selected.paidAmount)} />
                <SummaryRow label="Balance due" value={money(selected.balanceDue)} />
              </div>

              <div className="space-y-3">
                <div className="rounded-xl border border-b9-border bg-b9-bg/50 p-4 text-xs">
                  <p className="b9-eyebrow mb-2">Lifecycle</p>
                  <div className="space-y-2 text-b9-muted">
                    <div className="flex items-center justify-between">
                      <span className="flex items-center gap-2"><Clock className="h-3.5 w-3.5" /> Placed</span>
                      <span className="text-b9-ivory">{fmtDateTime(selected.placedAt)}</span>
                    </div>
                    <div className="flex items-center justify-between">
                      <span className="flex items-center gap-2"><ChefHat className="h-3.5 w-3.5" /> Kitchen</span>
                      <Badge status={selected.kitchenStatus} />
                    </div>
                    <div className="flex items-center justify-between">
                      <span className="flex items-center gap-2"><Wine className="h-3.5 w-3.5" /> Bar</span>
                      <Badge status={selected.barStatus} />
                    </div>
                    {selected.completedAt && (
                      <div className="flex items-center justify-between">
                        <span className="flex items-center gap-2"><CheckCircle2 className="h-3.5 w-3.5" /> Completed</span>
                        <span className="text-b9-ivory">{fmtDateTime(selected.completedAt)}</span>
                      </div>
                    )}
                  </div>
                </div>
                {selected.specialInstructions && (
                  <div className="rounded-xl border border-b9-warning/30 bg-b9-warning/10 p-3.5 text-xs text-b9-warning">
                    <p className="font-semibold">Special instructions</p>
                    <p className="mt-0.5 text-b9-ivory/80">{selected.specialInstructions}</p>
                  </div>
                )}
                {selected.status === 'READY' && (
                  <Button className="w-full" size="sm" loading={requestBill.isPending} onClick={() => requestBill.mutate(selected.id)}>
                    Request bill
                  </Button>
                )}
              </div>
            </div>
          </div>
        )}
      </Modal>

      {/* Cancel modal */}
      <Modal
        open={!!cancelTarget}
        onClose={() => setCancelTarget(null)}
        title={cancelTarget?.itemId ? 'Cancel item' : 'Cancel order'}
        size="sm"
        footer={
          <>
            <Button variant="ghost" size="sm" onClick={() => setCancelTarget(null)}>Keep it</Button>
            <Button variant="danger" size="sm" loading={cancelMutation.isPending} disabled={!cancelReason.trim()} onClick={() => cancelTarget && cancelMutation.mutate({ ...cancelTarget, reason: cancelReason.trim() })}>
              Confirm cancellation
            </Button>
          </>
        }
      >
        <p className="mb-3 text-xs text-b9-muted">
          {cancelTarget?.itemId
            ? 'The item will be removed from the ticket and the bill recalculated. A reason is required for audit.'
            : 'The entire order will be cancelled. A reason is required for the audit log.'}
        </p>
        <Textarea label="Reason" placeholder="e.g. Guest changed their mind" value={cancelReason} onChange={(e) => setCancelReason(e.target.value)} />
      </Modal>

      {/* New order */}
      {showNew && (
        <OrderBuilder
          onClose={() => setShowNew(false)}
          onCreated={(order) => {
            setShowNew(false);
            queryClient.invalidateQueries({ queryKey: ['orders'] });
            setSelected(order);
          }}
        />
      )}

      {/* Add items to existing order */}
      {addItemsTo && (
        <OrderBuilder
          existingOrder={addItemsTo}
          onClose={() => setAddItemsTo(null)}
          onCreated={(order) => {
            setAddItemsTo(null);
            queryClient.invalidateQueries({ queryKey: ['orders'] });
            setSelected(order);
          }}
        />
      )}
    </>
  );
}

function SummaryRow({ label, value }: { label: string; value: string }) {
  return (
    <div className="flex justify-between py-0.5 text-xs text-b9-muted">
      <span>{label}</span>
      <span className="text-b9-ivory">{value}</span>
    </div>
  );
}
