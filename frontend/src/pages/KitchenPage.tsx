import { useEffect, useMemo, useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { clsx } from 'clsx';
import { ChefHat, Clock, Flame, CheckCircle2, Play, RefreshCw, AlertTriangle, Check } from 'lucide-react';
import { apiGet, apiPost, getErrorMessage, stomp } from '@/lib/api';
import { useAuthStore } from '@/stores/authStore';
import { useUiStore } from '@/stores/uiStore';
import type { KitchenTicketView } from '@/types';
import { PageHeader } from '@/components/AppLayout';
import { Badge, Button, EmptyState, PageLoader } from '@/components/ui';
import { fmtTime, smartLabel } from '@/lib/format';

const STATIONS = ['ALL', 'MAIN_KITCHEN', 'TANDOOR', 'CHINESE', 'CONTINENTAL', 'DESSERT', 'SALAD'];

function elapsedLabel(iso: string): { text: string; tone: 'ok' | 'warn' | 'late' } {
  const mins = Math.floor((Date.now() - new Date(iso).getTime()) / 60000);
  if (mins < 0) return { text: 'just now', tone: 'ok' };
  if (mins < 10) return { text: `${mins} min`, tone: 'ok' };
  if (mins < 20) return { text: `${mins} min`, tone: 'warn' };
  return { text: `${mins} min`, tone: 'late' };
}

export function KitchenPage() {
  const queryClient = useQueryClient();
  const { hasPermission } = useAuthStore();
  const { success, error: toastError } = useUiStore();
  const canManage = hasPermission('KITCHEN_MANAGE');
  const [station, setStation] = useState('ALL');
  const [showCompleted, setShowCompleted] = useState(false);
  const [, forceTick] = useState(0);

  const { data: tickets = [], isLoading, refetch, isFetching } = useQuery<KitchenTicketView[]>({
    queryKey: ['kitchen-tickets', showCompleted],
    queryFn: () => apiGet('/kitchen/tickets', { activeOnly: !showCompleted, ...(station !== 'ALL' ? { station } : {}) }),
    refetchInterval: 15000,
  });

  useEffect(() => {
    const off = stomp.subscribe('/topic/kitchen', () => queryClient.invalidateQueries({ queryKey: ['kitchen-tickets'] }));
    return off;
  }, [queryClient]);

  useEffect(() => {
    const id = window.setInterval(() => forceTick((n) => n + 1), 30000);
    return () => window.clearInterval(id);
  }, []);

  const ticketAction = useMutation({
    mutationFn: ({ id, action }: { id: number; action: 'start' | 'ready' | 'complete' }) =>
      apiPost<KitchenTicketView>(`/kitchen/tickets/${id}/${action}`),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['kitchen-tickets'] }),
    onError: (err) => toastError('Ticket action failed', getErrorMessage(err)),
  });

  const itemAction = useMutation({
    mutationFn: ({ ticketId, itemId, action }: { ticketId: number; itemId: number; action: 'start' | 'ready' }) =>
      apiPost<KitchenTicketView>(`/kitchen/tickets/${ticketId}/items/${itemId}/${action}`),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['kitchen-tickets'] }),
    onError: (err) => toastError('Item action failed', getErrorMessage(err)),
  });

  const grouped = useMemo(() => {
    const order = ['NEW', 'PREPARING', 'READY', 'COMPLETED'];
    return {
      NEW: tickets.filter((t) => t.status === 'NEW'),
      PREPARING: tickets.filter((t) => t.status === 'PREPARING'),
      READY: tickets.filter((t) => t.status === 'READY'),
      COMPLETED: tickets.filter((t) => t.status === 'COMPLETED'),
    };
  }, [tickets]);

  const visibleStations = STATIONS.filter((s) => s === 'ALL' || tickets.some((t) => t.station === s));

  return (
    <>
      <PageHeader
        eyebrow="Kitchen display"
        title="Kitchen Tickets"
        subtitle="Live order stream — start, track and bump tickets as they're cooked"
        actions={
          <>
            <Button variant="ghost" size="sm" icon={<RefreshCw className={clsx('h-4 w-4', isFetching && 'animate-spin')} />} onClick={() => refetch()}>
              Refresh
            </Button>
            <Button variant={showCompleted ? 'primary' : 'secondary'} size="sm" onClick={() => setShowCompleted((s) => !s)}>
              {showCompleted ? 'Showing all' : 'Active only'}
            </Button>
          </>
        }
      />

      <div className="mb-4 flex flex-wrap items-center gap-2">
        {visibleStations.map((s) => (
          <button
            key={s}
            onClick={() => setStation(s)}
            className={clsx(
              'rounded-lg border px-3 py-1.5 text-xs font-medium transition',
              station === s ? 'border-b9-gold bg-b9-gold/10 text-b9-gold' : 'border-b9-border bg-b9-surface text-b9-muted hover:text-b9-ivory',
            )}
          >
            {s === 'ALL' ? 'All stations' : smartLabel(s)}
          </button>
        ))}
        <div className="ml-auto flex items-center gap-3 text-[11px] text-b9-muted">
          <span className="flex items-center gap-1.5">
            <span className="h-2 w-2 rounded-full bg-blue-400" /> {grouped.NEW.length} new
          </span>
          <span className="flex items-center gap-1.5">
            <span className="h-2 w-2 rounded-full bg-b9-warning" /> {grouped.PREPARING.length} preparing
          </span>
          <span className="flex items-center gap-1.5">
            <span className="h-2 w-2 rounded-full bg-b9-success" /> {grouped.READY.length} ready
          </span>
        </div>
      </div>

      {isLoading ? (
        <PageLoader />
      ) : tickets.length === 0 ? (
        <div className="b9-card">
          <EmptyState title="No active kitchen tickets" hint="New orders will appear here in real time." icon={<ChefHat className="h-6 w-6" />} />
        </div>
      ) : (
        <div className="grid gap-4 lg:grid-cols-2 xl:grid-cols-3">
          {tickets.map((t) => (
            <TicketCard
              key={t.id}
              ticket={t}
              canManage={canManage}
              busyItem={itemAction.isPending}
              busyTicket={ticketAction.isPending}
              onStart={() => ticketAction.mutate({ id: t.id, action: 'start' })}
              onReady={() => ticketAction.mutate({ id: t.id, action: 'ready' })}
              onComplete={() => ticketAction.mutate({ id: t.id, action: 'complete' })}
              onItemAction={(itemId, action) => itemAction.mutate({ ticketId: t.id, itemId, action })}
            />
          ))}
        </div>
      )}
    </>
  );
}

function TicketCard({
  ticket,
  canManage,
  busyItem,
  busyTicket,
  onStart,
  onReady,
  onComplete,
  onItemAction,
}: {
  ticket: KitchenTicketView;
  canManage: boolean;
  busyItem: boolean;
  busyTicket: boolean;
  onStart: () => void;
  onReady: () => void;
  onComplete: () => void;
  onItemAction: (itemId: number, action: 'start' | 'ready') => void;
}) {
  const elapsed = elapsedLabel(ticket.createdAt);
  const borderTone = {
    ok: 'border-b9-border',
    warn: 'border-b9-warning/50',
    late: 'border-b9-error/60',
  }[elapsed.tone];

  return (
    <div className={clsx('b9-card flex flex-col overflow-hidden border-2', borderTone)}>
      <div className="flex items-center justify-between border-b border-b9-border bg-b9-surface2/40 px-4 py-3">
        <div>
          <p className="text-sm font-semibold text-b9-ivory">{ticket.ticketNumber}</p>
          <p className="text-[11px] text-b9-muted">
            {ticket.tableNumber ? `Table ${ticket.tableNumber} · ` : ''}
            {ticket.orderNumber}
          </p>
        </div>
        <div className="flex flex-col items-end gap-1">
          <Badge status={ticket.status} />
          <span
            className={clsx(
              'flex items-center gap-1 text-[11px] font-medium',
              elapsed.tone === 'ok' && 'text-b9-muted',
              elapsed.tone === 'warn' && 'text-b9-warning',
              elapsed.tone === 'late' && 'text-b9-error',
            )}
          >
            {elapsed.tone === 'late' ? <AlertTriangle className="h-3 w-3" /> : <Clock className="h-3 w-3" />}
            {elapsed.text}
          </span>
        </div>
      </div>

      <div className="flex-1 divide-y divide-b9-border/60">
        {ticket.items.map((it) => (
          <div key={it.id} className="flex items-start justify-between gap-3 px-4 py-3">
            <div className="min-w-0">
              <p className="text-sm font-medium text-b9-ivory">
                <span className="text-b9-gold">{it.quantity}×</span> {it.itemName}
              </p>
              {it.modifiers && <p className="mt-0.5 text-[11px] text-b9-muted">{it.modifiers}</p>}
              {it.specialInstructions && (
                <p className="mt-0.5 flex items-center gap-1 text-[11px] font-medium italic text-b9-warning">
                  <Flame className="h-3 w-3" /> {it.specialInstructions}
                </p>
              )}
              <div className="mt-1.5">
                <Badge status={it.status} />
              </div>
            </div>
            {canManage && ticket.status !== 'COMPLETED' && (
              <div className="flex shrink-0 flex-col gap-1">
                {it.status === 'NEW' && (
                  <button
                    onClick={() => onItemAction(it.id, 'start')}
                    disabled={busyItem}
                    className="rounded-md border border-b9-warning/50 px-2 py-1 text-[10px] font-semibold text-b9-warning hover:bg-b9-warning/10 disabled:opacity-50"
                  >
                    Start
                  </button>
                )}
                {it.status !== 'READY' && it.status !== 'CANCELLED' && (
                  <button
                    onClick={() => onItemAction(it.id, 'ready')}
                    disabled={busyItem}
                    className="rounded-md border border-b9-success/50 px-2 py-1 text-[10px] font-semibold text-b9-success hover:bg-b9-success/10 disabled:opacity-50"
                  >
                    Ready
                  </button>
                )}
              </div>
            )}
          </div>
        ))}
      </div>

      {canManage && (
        <div className="border-t border-b9-border p-3">
          {ticket.status === 'NEW' && (
            <Button className="w-full" size="sm" loading={busyTicket} icon={<Play className="h-3.5 w-3.5" />} onClick={onStart}>
              Start ticket
            </Button>
          )}
          {ticket.status === 'PREPARING' && (
            <Button variant="success" className="w-full" size="sm" loading={busyTicket} icon={<CheckCircle2 className="h-3.5 w-3.5" />} onClick={onReady}>
              Mark all ready
            </Button>
          )}
          {ticket.status === 'READY' && (
            <Button variant="secondary" className="w-full" size="sm" loading={busyTicket} icon={<Check className="h-3.5 w-3.5" />} onClick={onComplete}>
              Bump / complete ticket
            </Button>
          )}
          {ticket.status === 'COMPLETED' && (
            <p className="text-center text-[11px] text-b9-muted">Completed at {fmtTime(ticket.completedAt)}</p>
          )}
        </div>
      )}
    </div>
  );
}
