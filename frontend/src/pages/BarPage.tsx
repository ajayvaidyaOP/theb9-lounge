import { useEffect, useMemo, useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { clsx } from 'clsx';
import { Wine, Clock, Play, CheckCircle2, RefreshCw, AlertTriangle, Check, ShieldCheck } from 'lucide-react';
import { apiGet, apiPost, getErrorMessage, stomp } from '@/lib/api';
import { useAuthStore } from '@/stores/authStore';
import { useUiStore } from '@/stores/uiStore';
import type { BarTicketView } from '@/types';
import { PageHeader } from '@/components/AppLayout';
import { Badge, Button, EmptyState, PageLoader } from '@/components/ui';
import { fmtTime } from '@/lib/format';

function elapsedLabel(iso: string): { text: string; tone: 'ok' | 'warn' | 'late' } {
  const mins = Math.floor((Date.now() - new Date(iso).getTime()) / 60000);
  if (mins < 0) return { text: 'just now', tone: 'ok' };
  if (mins < 6) return { text: `${mins} min`, tone: 'ok' };
  if (mins < 12) return { text: `${mins} min`, tone: 'warn' };
  return { text: `${mins} min`, tone: 'late' };
}

export function BarPage() {
  const queryClient = useQueryClient();
  const { hasPermission } = useAuthStore();
  const { error: toastError, success } = useUiStore();
  const canManage = hasPermission('BAR_MANAGE');
  const [showCompleted, setShowCompleted] = useState(false);
  const [, forceTick] = useState(0);

  const { data: tickets = [], isLoading, refetch, isFetching } = useQuery<BarTicketView[]>({
    queryKey: ['bar-tickets', showCompleted],
    queryFn: () => apiGet('/bar/tickets', { activeOnly: !showCompleted }),
    refetchInterval: 15000,
  });

  useEffect(() => {
    const off = stomp.subscribe('/topic/bar', () => queryClient.invalidateQueries({ queryKey: ['bar-tickets'] }));
    return off;
  }, [queryClient]);

  useEffect(() => {
    const id = window.setInterval(() => forceTick((n) => n + 1), 30000);
    return () => window.clearInterval(id);
  }, []);

  const ticketAction = useMutation({
    mutationFn: ({ id, action }: { id: number; action: 'start' | 'ready' | 'complete' }) =>
      apiPost<BarTicketView>(`/bar/tickets/${id}/${action}`),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['bar-tickets'] }),
    onError: (err) => toastError('Bar ticket action failed', getErrorMessage(err)),
  });

  const itemAction = useMutation({
    mutationFn: ({ ticketId, itemId, action }: { ticketId: number; itemId: number; action: 'start' | 'ready' }) =>
      apiPost<BarTicketView>(`/bar/tickets/${ticketId}/items/${itemId}/${action}`),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['bar-tickets'] }),
    onError: (err) => toastError('Item action failed', getErrorMessage(err)),
  });

  const ageVerify = useMutation({
    mutationFn: (id: number) => apiPost<BarTicketView>(`/bar/tickets/${id}/verify-age`),
    onSuccess: () => {
      success('Age verified', 'Alcohol service cleared for this ticket.');
      queryClient.invalidateQueries({ queryKey: ['bar-tickets'] });
    },
    onError: (err) => toastError('Age verification failed', getErrorMessage(err)),
  });

  const counts = useMemo(
    () => ({
      NEW: tickets.filter((t) => t.status === 'NEW').length,
      PREPARING: tickets.filter((t) => t.status === 'PREPARING').length,
      READY: tickets.filter((t) => t.status === 'READY').length,
    }),
    [tickets],
  );

  return (
    <>
      <PageHeader
        eyebrow="Bar display"
        title="Bar Tickets"
        subtitle="Cocktail and beverage tickets with legal-age verification"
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

      <div className="mb-4 flex items-center gap-4 text-[11px] text-b9-muted">
        <span className="flex items-center gap-1.5"><span className="h-2 w-2 rounded-full bg-blue-400" /> {counts.NEW} new</span>
        <span className="flex items-center gap-1.5"><span className="h-2 w-2 rounded-full bg-b9-warning" /> {counts.PREPARING} preparing</span>
        <span className="flex items-center gap-1.5"><span className="h-2 w-2 rounded-full bg-b9-success" /> {counts.READY} ready</span>
      </div>

      {isLoading ? (
        <PageLoader />
      ) : tickets.length === 0 ? (
        <div className="b9-card">
          <EmptyState title="No active bar tickets" hint="Alcoholic and beverage orders will appear here." icon={<Wine className="h-6 w-6" />} />
        </div>
      ) : (
        <div className="grid gap-4 lg:grid-cols-2 xl:grid-cols-3">
          {tickets.map((t) => {
            const elapsed = elapsedLabel(t.createdAt);
            const borderTone = { ok: 'border-b9-border', warn: 'border-b9-warning/50', late: 'border-b9-error/60' }[elapsed.tone];
            return (
              <div key={t.id} className={clsx('b9-card flex flex-col overflow-hidden border-2', borderTone)}>
                <div className="flex items-center justify-between border-b border-b9-border bg-b9-surface2/40 px-4 py-3">
                  <div>
                    <p className="text-sm font-semibold text-b9-ivory">{t.ticketNumber}</p>
                    <p className="text-[11px] text-b9-muted">
                      {t.tableNumber ? `Table ${t.tableNumber} · ` : ''}
                      {t.orderNumber}
                    </p>
                  </div>
                  <div className="flex flex-col items-end gap-1">
                    <Badge status={t.status} />
                    <span className={clsx('flex items-center gap-1 text-[11px] font-medium',
                      elapsed.tone === 'ok' && 'text-b9-muted',
                      elapsed.tone === 'warn' && 'text-b9-warning',
                      elapsed.tone === 'late' && 'text-b9-error')}>
                      {elapsed.tone === 'late' ? <AlertTriangle className="h-3 w-3" /> : <Clock className="h-3 w-3" />}
                      {elapsed.text}
                    </span>
                  </div>
                </div>

                {!t.ageVerifiedAt && (
                  <div className="flex items-center justify-between gap-2 border-b border-b9-warning/30 bg-b9-warning/10 px-4 py-2">
                    <span className="flex items-center gap-1.5 text-[11px] text-b9-warning">
                      <ShieldCheck className="h-3.5 w-3.5" /> Age verification pending (21+)
                    </span>
                    {canManage && (
                      <button
                        onClick={() => ageVerify.mutate(t.id)}
                        disabled={ageVerify.isPending}
                        className="rounded-md border border-b9-warning/60 px-2 py-1 text-[10px] font-semibold text-b9-warning hover:bg-b9-warning/15 disabled:opacity-50"
                      >
                        Verify
                      </button>
                    )}
                  </div>
                )}

                <div className="flex-1 divide-y divide-b9-border/60">
                  {t.items.map((it) => (
                    <div key={it.id} className="flex items-start justify-between gap-3 px-4 py-3">
                      <div className="min-w-0">
                        <p className="text-sm font-medium text-b9-ivory">
                          <span className="text-b9-gold">{it.quantity}×</span> {it.itemName}
                        </p>
                        {it.modifiers && <p className="mt-0.5 text-[11px] text-b9-muted">{it.modifiers}</p>}
                        {it.specialInstructions && (
                          <p className="mt-0.5 text-[11px] italic text-b9-warning">{it.specialInstructions}</p>
                        )}
                        <div className="mt-1.5"><Badge status={it.status} /></div>
                      </div>
                      {canManage && t.status !== 'COMPLETED' && (
                        <div className="flex shrink-0 flex-col gap-1">
                          {it.status === 'NEW' && (
                            <button
                              onClick={() => itemAction.mutate({ ticketId: t.id, itemId: it.id, action: 'start' })}
                              disabled={itemAction.isPending}
                              className="rounded-md border border-b9-warning/50 px-2 py-1 text-[10px] font-semibold text-b9-warning hover:bg-b9-warning/10 disabled:opacity-50"
                            >
                              Start
                            </button>
                          )}
                          {it.status !== 'READY' && it.status !== 'CANCELLED' && (
                            <button
                              onClick={() => itemAction.mutate({ ticketId: t.id, itemId: it.id, action: 'ready' })}
                              disabled={itemAction.isPending}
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
                    {t.status === 'NEW' && (
                      <Button className="w-full" size="sm" loading={ticketAction.isPending} icon={<Play className="h-3.5 w-3.5" />} onClick={() => ticketAction.mutate({ id: t.id, action: 'start' })}>
                        Start ticket
                      </Button>
                    )}
                    {t.status === 'PREPARING' && (
                      <Button variant="success" className="w-full" size="sm" loading={ticketAction.isPending} icon={<CheckCircle2 className="h-3.5 w-3.5" />} onClick={() => ticketAction.mutate({ id: t.id, action: 'ready' })}>
                        Mark all ready
                      </Button>
                    )}
                    {t.status === 'READY' && (
                      <Button variant="secondary" className="w-full" size="sm" loading={ticketAction.isPending} icon={<Check className="h-3.5 w-3.5" />} onClick={() => ticketAction.mutate({ id: t.id, action: 'complete' })}>
                        Bump / complete ticket
                      </Button>
                    )}
                    {t.status === 'COMPLETED' && (
                      <p className="text-center text-[11px] text-b9-muted">Completed at {fmtTime(t.completedAt)}</p>
                    )}
                  </div>
                )}
              </div>
            );
          })}
        </div>
      )}
    </>
  );
}
