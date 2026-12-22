import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { clsx } from 'clsx';
import { MessageSquareHeart, Star, RefreshCw, AlertTriangle, CheckCircle2, MessageCircle } from 'lucide-react';
import { apiGet, apiPost, getErrorMessage } from '@/lib/api';
import { useAuthStore } from '@/stores/authStore';
import { useUiStore } from '@/stores/uiStore';
import type { CustomerFeedback, PageResponse } from '@/types';
import { PageHeader } from '@/components/AppLayout';
import { Badge, Button, Card, EmptyState, LoadErrorCard, Modal, PageLoader, Select, StatCard, Textarea } from '@/components/ui';
import { fmtDateTime } from '@/lib/format';

export function FeedbackPage() {
  const queryClient = useQueryClient();
  const { hasPermission } = useAuthStore();
  const { success, error: toastError } = useUiStore();
  const [status, setStatus] = useState('');
  const [complaintsOnly, setComplaintsOnly] = useState(false);
  const [respondTo, setRespondTo] = useState<CustomerFeedback | null>(null);

  const canManage = hasPermission('FEEDBACK_MANAGE');

  const { data: page, isLoading, isError, refetch, isFetching } = useQuery<PageResponse<CustomerFeedback>>({
    queryKey: ['feedback', status, complaintsOnly],
    queryFn: () =>
      apiGet('/feedback', {
        page: 0,
        size: 100,
        ...(status ? { status } : {}),
        ...(complaintsOnly ? { complaintsOnly: true } : {}),
      }),
    refetchInterval: (q) => (q.state.status === 'error' ? 4000 : false),
  });

  const feedback = page?.content ?? [];
  const avgRating = feedback.length > 0 ? feedback.reduce((s, f) => s + (f.overallRating ?? 0), 0) / feedback.length : 0;
  const complaints = feedback.filter((f) => f.isComplaint).length;

  const respond = useMutation({
    mutationFn: ({ id, newStatus, notes }: { id: number; newStatus: string; notes?: string }) =>
      apiPost(`/feedback/${id}/respond`, { status: newStatus, internalNotes: notes }),
    onSuccess: () => {
      success('Feedback updated');
      setRespondTo(null);
      queryClient.invalidateQueries({ queryKey: ['feedback'] });
    },
    onError: (err) => toastError('Update failed', getErrorMessage(err)),
  });

  return (
    <>
      <PageHeader
        eyebrow="Guests"
        title="Guest Feedback"
        subtitle="Ratings, complaints and service recovery notes"
        actions={
          <Button variant="ghost" size="sm" icon={<RefreshCw className="h-4 w-4" />} onClick={() => queryClient.invalidateQueries({ queryKey: ['feedback'] })}>
            Refresh
          </Button>
        }
      />

      <div className="mb-4 grid gap-3 sm:grid-cols-3">
        <StatCard label="Total responses" value={feedback.length} icon={<MessageSquareHeart className="h-5 w-5" />} accent="gold" />
        <StatCard
          label="Average rating"
          value={
            <span className="flex items-center gap-1.5">
              {avgRating.toFixed(1)}
              <Star className="h-4 w-4 fill-b9-gold text-b9-gold" />
            </span>
          }
          icon={<Star className="h-5 w-5" />}
          accent="green"
        />
        <StatCard label="Complaints" value={complaints} sub={`${feedback.filter((f) => f.status === 'OPEN').length} open`} icon={<AlertTriangle className="h-5 w-5" />} accent={complaints ? 'red' : 'blue'} />
      </div>

      <div className="mb-4 flex flex-wrap items-center gap-2">
        <Select value={status} onChange={(e) => setStatus(e.target.value)} className="w-44">
          <option value="">All statuses</option>
          {['OPEN', 'IN_REVIEW', 'RESOLVED', 'DISMISSED'].map((s) => (
            <option key={s} value={s}>{s.replace('_', ' ')}</option>
          ))}
        </Select>
        <Button variant={complaintsOnly ? 'primary' : 'secondary'} size="sm" onClick={() => setComplaintsOnly((v) => !v)}>
          {complaintsOnly ? 'Showing complaints' : 'Complaints only'}
        </Button>
      </div>

      {isLoading ? (
        <PageLoader />
      ) : !page && isError ? (
        <LoadErrorCard
          title="Feedback is taking a moment to load"
          message={getErrorMessage(isError)}
          retrying={isFetching}
          onRetry={() => refetch()}
        />
      ) : feedback.length === 0 ? (
        <Card>
          <EmptyState title="No feedback yet" hint="Guest feedback collected via QR or staff entry appears here." icon={<MessageSquareHeart className="h-6 w-6" />} />
        </Card>
      ) : (
        <div className="grid gap-3 md:grid-cols-2">
          {feedback.map((f) => (
            <Card key={f.id} className="p-4">
              <div className="flex items-start justify-between gap-3">
                <div>
                  <p className="text-sm font-semibold text-b9-ivory">{f.customerName || 'Anonymous guest'}</p>
                  <p className="text-[11px] text-b9-muted">
                    {f.tableNumber ? `Table ${f.tableNumber} · ` : ''}
                    {f.orderNumber ? `Order ${f.orderNumber} · ` : ''}
                    {fmtDateTime(f.createdAt)}
                  </p>
                </div>
                <div className="flex flex-col items-end gap-1">
                  <Badge status={f.status} />
                  {f.isComplaint && <Badge status="COMPLAINT" />}
                </div>
              </div>

              <div className="mt-3 flex items-center gap-1">
                {Array.from({ length: 5 }).map((_, i) => (
                  <Star
                    key={i}
                    className={clsx('h-4 w-4', i < (f.overallRating ?? 0) ? 'fill-b9-gold text-b9-gold' : 'text-b9-border')}
                  />
                ))}
                <span className="ml-1 text-xs text-b9-muted">{f.overallRating}/5</span>
              </div>

              <div className="mt-2 flex flex-wrap gap-3 text-[11px] text-b9-muted">
                {f.foodRating && <span>Food {f.foodRating}/5</span>}
                {f.serviceRating && <span>Service {f.serviceRating}/5</span>}
                {f.ambienceRating && <span>Ambience {f.ambienceRating}/5</span>}
              </div>

              {f.feedbackMessage && <p className="mt-2 text-xs leading-relaxed text-b9-ivory/80">“{f.feedbackMessage}”</p>}
              {f.internalNotes && (
                <p className="mt-2 rounded-lg border border-b9-border bg-b9-bg/50 px-3 py-2 text-[11px] text-b9-muted">
                  <span className="font-semibold text-b9-ivory">Internal:</span> {f.internalNotes}
                </p>
              )}

              {canManage && (
                <div className="mt-3 flex items-center justify-between border-t border-b9-border pt-3">
                  <span className="text-[11px] text-b9-muted">{f.isComplaint ? 'Service recovery' : 'Feedback'}</span>
                  <div className="flex gap-1.5">
                    {f.status !== 'RESOLVED' && (
                      <Button size="sm" variant="secondary" icon={<CheckCircle2 className="h-3 w-3" />} loading={respond.isPending} onClick={() => respond.mutate({ id: f.id, newStatus: 'RESOLVED' })}>
                        Resolve
                      </Button>
                    )}
                    <Button size="sm" variant="ghost" icon={<MessageCircle className="h-3 w-3" />} onClick={() => setRespondTo(f)}>
                      Respond
                    </Button>
                  </div>
                </div>
              )}
            </Card>
          ))}
        </div>
      )}

      {respondTo && (
        <RespondModal
          feedback={respondTo}
          busy={respond.isPending}
          onClose={() => setRespondTo(null)}
          onRespond={(newStatus, notes) => respond.mutate({ id: respondTo.id, newStatus, notes })}
        />
      )}
    </>
  );
}

function RespondModal({
  feedback,
  busy,
  onClose,
  onRespond,
}: {
  feedback: CustomerFeedback;
  busy: boolean;
  onClose: () => void;
  onRespond: (status: string, notes?: string) => void;
}) {
  const [newStatus, setNewStatus] = useState(
    ['OPEN', 'IN_REVIEW', 'RESOLVED', 'DISMISSED'].includes(feedback.status) ? feedback.status : 'OPEN',
  );
  const [notes, setNotes] = useState(feedback.internalNotes ?? '');
  return (
    <Modal
      open
      onClose={onClose}
      title="Respond to feedback"
      size="md"
      footer={
        <>
          <Button variant="ghost" size="sm" onClick={onClose}>Cancel</Button>
          <Button size="sm" loading={busy} onClick={() => onRespond(newStatus, notes.trim() || undefined)}>Save response</Button>
        </>
      }
    >
      <div className="space-y-3">
        <div className="rounded-xl border border-b9-border bg-b9-bg/50 p-3 text-xs text-b9-muted">
          <p className="font-semibold text-b9-ivory">{feedback.customerName || 'Anonymous guest'} · {feedback.overallRating}/5</p>
          {feedback.feedbackMessage && <p className="mt-1 italic">“{feedback.feedbackMessage}”</p>}
        </div>
        <Select label="Status" value={newStatus} onChange={(e) => setNewStatus(e.target.value)}>
          {['OPEN', 'IN_REVIEW', 'RESOLVED', 'DISMISSED'].map((s) => (
            <option key={s} value={s}>{s.replace('_', ' ')}</option>
          ))}
        </Select>
        <Textarea label="Internal notes" placeholder="Service recovery actions taken…" value={notes} onChange={(e) => setNotes(e.target.value)} />
      </div>
    </Modal>
  );
}
