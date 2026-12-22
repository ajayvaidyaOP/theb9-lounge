import { useMemo, useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  Megaphone, Plus, Send, Users, Sparkles, Pause, Play, Trash2, RefreshCw, Clock,
  MessageCircle, Pencil, XCircle, Gift, History as HistoryIcon,
} from 'lucide-react';
import { apiDelete, apiGet, apiPost, apiPut, getErrorMessage } from '@/lib/api';
import { useAuthStore } from '@/stores/authStore';
import { useUiStore } from '@/stores/uiStore';
import type { CampaignRecipient, CrmAutomation, CrmAutomationRun, CrmCampaign } from '@/types';
import { PageHeader } from '@/components/AppLayout';
import { Badge, Button, Card, EmptyState, Input, LoadErrorCard, Modal, PageLoader, Select, StatCard, Tabs, Textarea } from '@/components/ui';
import { fmtDateTime, money, num, smartLabel } from '@/lib/format';

const SEGMENTS = ['NEW', 'REGULAR', 'FREQUENT', 'VIP', 'DORMANT'];
const CHANNELS = ['WHATSAPP', 'EMAIL', 'SMS'];
const TRIGGERS = ['BIRTHDAY', 'ANNIVERSARY', 'WINBACK', 'CUSTOM'];

interface CampaignOverview {
  campaigns: CrmCampaign[];
  stats: { total: number; sent: number; draft: number; scheduled: number };
  deliveryModes?: { email?: string; sms?: string; whatsapp?: string };
}

interface CampaignDetail {
  campaign: CrmCampaign;
  recipients: CampaignRecipient[];
  audiencePreview: { id: number; fullName: string; mobile?: string; email?: string; segment?: string }[];
  stats: { total: number; sent: number; failed: number; queued: number };
}

interface AudiencePreview {
  count: number;
  sample: { id: number; fullName: string; mobile?: string; email?: string; segment?: string }[];
}

type CampaignTab = 'campaigns' | 'automations';

/**
 * CRM Campaigns & Automations workspace.
 *
 * The campaign builder is permission-gated: users without CRM_CAMPAIGN_MANAGE / CRM_AUTOMATION_MANAGE
 * can browse the lists but never see create/send controls (so no 403 round-trips).
 */
export function CampaignsPage() {
  const queryClient = useQueryClient();
  const { hasPermission } = useAuthStore();
  const { success, error: toastError } = useUiStore();
  const [tab, setTab] = useState<CampaignTab>(() => (hasPermission('CRM_CAMPAIGN_MANAGE') ? 'campaigns' : 'automations'));

  const canCampaign = hasPermission('CRM_CAMPAIGN_MANAGE');
  const canAutomate = hasPermission('CRM_AUTOMATION_MANAGE');

  const canView = hasPermission('CUSTOMER_VIEW');
  const { data: overview, isLoading, isError: overviewError, error: overviewErrorObj, refetch: refetchOverview, isFetching: fetchingOverview } = useQuery<CampaignOverview>({
    queryKey: ['crm-campaigns'],
    queryFn: () => apiGet<CampaignOverview>('/crm/campaigns'),
    // A role with campaign-manage but no customer-view would always get 403 here.
    enabled: canView,
    refetchInterval: (q) => (q.state.status === 'error' && (q.state.error as { status?: number } | null)?.status !== 403 ? 4000 : false),
  });
  const { data: automations = [], isLoading: loadingAutomations, isError: automationsError, refetch: refetchAutomations, isFetching: fetchingAutomations } = useQuery<CrmAutomation[]>({
    queryKey: ['crm-automations'],
    queryFn: () => apiGet<CrmAutomation[]>('/crm/automations'),
    enabled: canView,
    refetchInterval: (q) => (q.state.status === 'error' && (q.state.error as { status?: number } | null)?.status !== 403 ? 4000 : false),
  });
  const { data: allRuns = [] } = useQuery<CrmAutomationRun[]>({
    queryKey: ['crm-automation-runs'],
    queryFn: () => apiGet<CrmAutomationRun[]>('/crm/automation-runs').catch(() => [] as CrmAutomationRun[]),
  });

  const campaigns = overview?.campaigns ?? [];
  const stats = overview?.stats ?? { total: 0, sent: 0, draft: 0, scheduled: 0 };

  const [builder, setBuilder] = useState<CrmCampaign | 'new' | null>(null);
  const [detailId, setDetailId] = useState<number | null>(null);
  const [automationForm, setAutomationForm] = useState<CrmAutomation | 'new' | null>(null);
  const [runsFor, setRunsFor] = useState<CrmAutomation | null>(null);
  const [confirmDelete, setConfirmDelete] = useState<CrmCampaign | null>(null);
  const [confirmDeleteAutomation, setConfirmDeleteAutomation] = useState<CrmAutomation | null>(null);

  const sendCampaign = useMutation({
    mutationFn: (id: number) => apiPost<{ audience: number; sent: number; failed: number }>(`/crm/campaigns/${id}/send`),
    onSuccess: (res) => {
      success('Campaign sent', `${res?.sent ?? 0} sent · ${res?.failed ?? 0} failed`);
      queryClient.invalidateQueries({ queryKey: ['crm-campaigns'] });
      queryClient.invalidateQueries({ queryKey: ['crm-campaign-detail'] });
    },
    onError: (err) => toastError('Send failed', getErrorMessage(err)),
  });

  const cancelCampaign = useMutation({
    mutationFn: (id: number) => apiPost(`/crm/campaigns/${id}/cancel`),
    onSuccess: () => {
      success('Campaign cancelled');
      queryClient.invalidateQueries({ queryKey: ['crm-campaigns'] });
      queryClient.invalidateQueries({ queryKey: ['crm-campaign-detail'] });
    },
    onError: (err) => toastError('Cancel failed', getErrorMessage(err)),
  });

  const deleteCampaign = useMutation({
    mutationFn: (id: number) => apiDelete(`/crm/campaigns/${id}`),
    onSuccess: () => {
      success('Campaign deleted');
      setConfirmDelete(null);
      queryClient.invalidateQueries({ queryKey: ['crm-campaigns'] });
    },
    onError: (err) => toastError('Delete failed', getErrorMessage(err)),
  });

  const toggleAutomation = useMutation({
    mutationFn: (a: CrmAutomation) => apiPost(`/crm/automations/${a.id}/status`, undefined, { status: a.status === 'ACTIVE' ? 'PAUSED' : 'ACTIVE' }),
    onSuccess: () => {
      success('Automation updated');
      queryClient.invalidateQueries({ queryKey: ['crm-automations'] });
    },
    onError: (err) => toastError('Update failed', getErrorMessage(err)),
  });

  const runAutomation = useMutation({
    mutationFn: (id: number) => apiPost<{ sent: number; skipped: number; pointsAwarded?: number }>(`/crm/automations/${id}/run`),
    onSuccess: (res) => {
      success('Automation executed', `${res?.sent ?? 0} sent · ${res?.skipped ?? 0} skipped`);
      queryClient.invalidateQueries({ queryKey: ['crm-automations'] });
      queryClient.invalidateQueries({ queryKey: ['crm-automation-runs'] });
    },
    onError: (err) => toastError('Run failed', getErrorMessage(err)),
  });

  const runAllAutomations = useMutation({
    mutationFn: () => apiPost<{ ran: number; totalSent: number }>('/crm/automations/run-all'),
    onSuccess: (res) => {
      success('Automations executed', `${res?.totalSent ?? 0} guest(s) contacted`);
      queryClient.invalidateQueries({ queryKey: ['crm-automations'] });
      queryClient.invalidateQueries({ queryKey: ['crm-automation-runs'] });
    },
    onError: (err) => toastError('Run all failed', getErrorMessage(err)),
  });

  const deleteAutomation = useMutation({
    mutationFn: (id: number) => apiDelete(`/crm/automations/${id}`),
    onSuccess: () => {
      success('Automation deleted');
      setConfirmDeleteAutomation(null);
      queryClient.invalidateQueries({ queryKey: ['crm-automations'] });
    },
    onError: (err) => toastError('Delete failed', getErrorMessage(err)),
  });

  const tabList = useMemo(
    () => [
      { id: 'campaigns' as CampaignTab, label: 'Campaigns', count: stats.total },
      { id: 'automations' as CampaignTab, label: 'Automations', count: automations.length },
    ],
    [stats.total, automations.length],
  );

  return (
    <>
      <PageHeader
        eyebrow="Guests"
        title="Campaigns & Automations"
        subtitle="Consent-aware WhatsApp / Email / SMS campaigns and lifecycle journeys"
        actions={
          <>
            <Button
              variant="ghost"
              size="sm"
              icon={<RefreshCw className="h-4 w-4" />}
              onClick={() => {
                queryClient.invalidateQueries({ queryKey: ['crm-campaigns'] });
                queryClient.invalidateQueries({ queryKey: ['crm-automations'] });
                queryClient.invalidateQueries({ queryKey: ['crm-automation-runs'] });
              }}
            >
              Refresh
            </Button>
            {tab === 'campaigns' && canCampaign && (
              <Button size="sm" icon={<Plus className="h-4 w-4" />} onClick={() => setBuilder('new')}>
                New campaign
              </Button>
            )}
            {tab === 'automations' && canAutomate && (
              <>
                <Button variant="secondary" size="sm" icon={<Play className="h-4 w-4" />} loading={runAllAutomations.isPending} onClick={() => runAllAutomations.mutate()}>
                  Run all now
                </Button>
                <Button size="sm" icon={<Plus className="h-4 w-4" />} onClick={() => setAutomationForm('new')}>
                  New automation
                </Button>
              </>
            )}
          </>
        }
      />

      <div className="mb-4 grid gap-3 sm:grid-cols-2 xl:grid-cols-4">
        <StatCard label="Campaigns" value={num(stats.total)} icon={<Megaphone className="h-5 w-5" />} />
        <StatCard label="Sent" value={num(stats.sent)} sub="delivered campaigns" icon={<Send className="h-5 w-5" />} accent="green" />
        <StatCard label="Scheduled" value={num(stats.scheduled)} sub="pending dispatch" icon={<Clock className="h-5 w-5" />} accent="blue" />
        <StatCard
          label="Active automations"
          value={num(automations.filter((a) => a.status === 'ACTIVE').length)}
          sub={`${automations.length} total`}
          icon={<Sparkles className="h-5 w-5" />}
          accent="gold"
        />
      </div>

      {overview?.deliveryModes && (
        <div className={`mb-4 flex flex-wrap items-center gap-x-2 gap-y-1 rounded-lg border px-3 py-2 text-[11px] ${
          [overview.deliveryModes.email, overview.deliveryModes.sms, overview.deliveryModes.whatsapp].some((m) => m === 'LIVE')
            ? 'border-b9-success/30 bg-b9-success/10 text-b9-success'
            : 'border-b9-warning/30 bg-b9-warning/10 text-b9-warning'
        }`}>
          <span className="font-semibold">Delivery:</span>
          <span>Email · {overview.deliveryModes.email === 'LIVE' ? 'live (SMTP)' : 'simulated'}</span>
          <span>· SMS · {overview.deliveryModes.sms === 'LIVE' ? 'live gateway' : 'simulated'}</span>
          <span>· WhatsApp · {overview.deliveryModes.whatsapp === 'LIVE' ? 'live gateway' : 'simulated'}</span>
          {![overview.deliveryModes.email, overview.deliveryModes.sms, overview.deliveryModes.whatsapp].includes('LIVE') && (
            <span className="text-b9-warning/85">— configure a provider in Settings → CRM &amp; Messaging to actually send messages.</span>
          )}
        </div>
      )}

      <div className="mb-4">
        <Tabs<CampaignTab> tabs={tabList} value={tab} onChange={setTab} />
      </div>

      {tab === 'campaigns' &&
        (isLoading ? (
          <PageLoader />
        ) : !canView ? (
          <Card>
            <EmptyState
              title="Campaigns need customer-view access"
              hint="Your role can manage campaigns but cannot read the guest list. Ask an admin for the Customer View permission."
              icon={<Megaphone className="h-6 w-6" />}
            />
          </Card>
        ) : !overview && overviewError ? (
          <LoadErrorCard
            title="Campaigns are taking a moment to load"
            message={getErrorMessage(overviewErrorObj)}
            retrying={fetchingOverview}
            onRetry={() => refetchOverview()}
          />
        ) : campaigns.length === 0 ? (
          <Card>
            <EmptyState title="No campaigns yet" hint="Build a consent-aware WhatsApp, Email or SMS campaign and send it to a guest segment." icon={<Megaphone className="h-6 w-6" />} />
          </Card>
        ) : (
          <Card>
            <div className="overflow-x-auto">
              <table className="b9-table">
                <thead>
                  <tr>
                    <th>Campaign</th>
                    <th>Channel</th>
                    <th>Audience</th>
                    <th>Status</th>
                    <th>Sent</th>
                    <th>Created</th>
                    <th />
                  </tr>
                </thead>
                <tbody>
                  {campaigns.map((c) => (
                    <tr key={c.id} className="cursor-pointer" onClick={() => setDetailId(c.id)}>
                      <td>
                        <p className="font-medium text-b9-ivory">{c.name}</p>
                        <p className="text-[11px] text-b9-muted">
                          {c.segment ? `Segment: ${smartLabel(c.segment)}` : 'All guests'}
                          {c.vipOnly ? ' · VIP only' : ''}
                          {c.minSpend ? ` · ≥ ${money(c.minSpend)}` : ''}
                        </p>
                      </td>
                      <td><Badge status={c.channel} /></td>
                      <td className="text-xs text-b9-muted">{num(c.totalRecipients ?? 0)}</td>
                      <td><Badge status={c.status} /></td>
                      <td className="text-xs text-b9-muted">
                        {c.status === 'SENT' || c.status === 'FAILED' ? `${num(c.sentCount ?? 0)} sent${c.failedCount ? ` · ${c.failedCount} failed` : ''}` : '—'}
                      </td>
                      <td className="text-xs text-b9-muted">{c.createdAt ? fmtDateTime(c.createdAt) : '—'}</td>
                      <td onClick={(e) => e.stopPropagation()}>
                        <div className="flex justify-end gap-1">
                          {canCampaign && (c.status === 'DRAFT' || c.status === 'SCHEDULED' || c.status === 'FAILED') && (
                            <Button size="sm" variant="secondary" icon={<Pencil className="h-3.5 w-3.5" />} onClick={() => setBuilder(c)}>
                              Edit
                            </Button>
                          )}
                          {canCampaign && c.status !== 'SENT' && c.status !== 'CANCELLED' && (
                            <Button size="sm" loading={sendCampaign.isPending} icon={<Send className="h-3.5 w-3.5" />} onClick={() => sendCampaign.mutate(c.id)}>
                              Send
                            </Button>
                          )}
                          {canCampaign && (c.status === 'DRAFT' || c.status === 'SCHEDULED' || c.status === 'FAILED') && (
                            <Button size="sm" variant="ghost" icon={<XCircle className="h-3.5 w-3.5" />} onClick={() => cancelCampaign.mutate(c.id)}>
                              Cancel
                            </Button>
                          )}
                          {canCampaign && (c.status === 'DRAFT' || c.status === 'CANCELLED' || c.status === 'FAILED') && (
                            <Button size="sm" variant="ghost" icon={<Trash2 className="h-3.5 w-3.5" />} onClick={() => setConfirmDelete(c)}>
                              Delete
                            </Button>
                          )}
                        </div>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </Card>
        ))}

      {tab === 'automations' &&
        (loadingAutomations ? (
          <PageLoader />
        ) : automationsError && automations.length === 0 ? (
          <LoadErrorCard
            title="Automations are taking a moment to load"
            message={getErrorMessage(automationsError)}
            retrying={fetchingAutomations}
            onRetry={() => refetchAutomations()}
          />
        ) : automations.length === 0 ? (
          <Card>
            <EmptyState title="No automations yet" hint="Create birthday, anniversary or win-back journeys that run automatically each morning." icon={<Sparkles className="h-6 w-6" />} />
          </Card>
        ) : (
          <div className="space-y-3">
            {automations.map((a) => (
              <Card key={a.id} className="p-4">
                <div className="flex flex-wrap items-start justify-between gap-3">
                  <div className="min-w-0 flex-1">
                    <div className="flex flex-wrap items-center gap-2">
                      <p className="text-sm font-semibold text-b9-ivory">{a.name}</p>
                      <Badge status={a.triggerType} />
                      <Badge status={a.channel} />
                      <Badge status={a.status} />
                      {a.bonusPoints ? (
                        <span className="flex items-center gap-1 text-[11px] text-b9-gold">
                          <Gift className="h-3 w-3" /> {a.bonusPoints} pts bonus
                        </span>
                      ) : null}
                    </div>
                    <p className="mt-1.5 whitespace-pre-wrap text-xs text-b9-muted">{a.template}</p>
                    <p className="mt-1 text-[10px] text-b9-muted">
                      {a.triggerType === 'WINBACK' ? `Inactive for ${a.dormantDays ?? 60}+ days` : a.daysBefore ? `${a.daysBefore} day(s) before` : 'On the day'}
                      {a.lastRunAt ? ` · last run ${fmtDateTime(a.lastRunAt)}` : ' · never run'}
                    </p>
                  </div>
                  <div className="flex flex-wrap items-center gap-1.5">
                    <Button size="sm" variant="ghost" icon={<HistoryIcon className="h-3.5 w-3.5" />} onClick={() => setRunsFor(a)}>
                      Runs
                    </Button>
                    {canAutomate && (
                      <>
                        <Button size="sm" loading={runAutomation.isPending} icon={<Play className="h-3.5 w-3.5" />} onClick={() => runAutomation.mutate(a.id)}>
                          Run now
                        </Button>
                        <Button size="sm" variant="secondary" icon={a.status === 'ACTIVE' ? <Pause className="h-3.5 w-3.5" /> : <Play className="h-3.5 w-3.5" />} onClick={() => toggleAutomation.mutate(a)}>
                          {a.status === 'ACTIVE' ? 'Pause' : 'Activate'}
                        </Button>
                        <Button size="sm" variant="ghost" icon={<Pencil className="h-3.5 w-3.5" />} onClick={() => setAutomationForm(a)}>
                          Edit
                        </Button>
                        <Button size="sm" variant="ghost" icon={<Trash2 className="h-3.5 w-3.5" />} onClick={() => setConfirmDeleteAutomation(a)}>
                          Delete
                        </Button>
                      </>
                    )}
                  </div>
                </div>
              </Card>
            ))}
            <p className="text-[11px] text-b9-muted">
              Automations run automatically each morning at 09:00 ({allRuns.length} run record{allRuns.length === 1 ? '' : 's'} logged).
            </p>
          </div>
        ))}

      {builder && (
        <CampaignBuilder
          campaign={builder === 'new' ? null : builder}
          onClose={() => setBuilder(null)}
          onSaved={() => {
            setBuilder(null);
            queryClient.invalidateQueries({ queryKey: ['crm-campaigns'] });
          }}
        />
      )}

      {detailId !== null && <CampaignDetailModal id={detailId} onClose={() => setDetailId(null)} canSend={canCampaign} />}

      {automationForm && (
        <AutomationForm
          automation={automationForm === 'new' ? null : automationForm}
          onClose={() => setAutomationForm(null)}
          onSaved={() => {
            setAutomationForm(null);
            queryClient.invalidateQueries({ queryKey: ['crm-automations'] });
          }}
        />
      )}

      {runsFor && <AutomationRunsModal automation={runsFor} onClose={() => setRunsFor(null)} />}

      <Modal
        open={!!confirmDelete}
        onClose={() => setConfirmDelete(null)}
        title="Delete campaign?"
        size="md"
        footer={
          <>
            <Button variant="ghost" size="sm" onClick={() => setConfirmDelete(null)}>Cancel</Button>
            <Button variant="danger" size="sm" loading={deleteCampaign.isPending} onClick={() => confirmDelete && deleteCampaign.mutate(confirmDelete.id)}>
              Delete
            </Button>
          </>
        }
      >
        <p className="text-sm text-b9-ivory">
          "{confirmDelete?.name}" will be permanently removed. Only draft or cancelled campaigns can be deleted.
        </p>
      </Modal>

      <Modal
        open={!!confirmDeleteAutomation}
        onClose={() => setConfirmDeleteAutomation(null)}
        title="Delete automation?"
        size="md"
        footer={
          <>
            <Button variant="ghost" size="sm" onClick={() => setConfirmDeleteAutomation(null)}>Cancel</Button>
            <Button variant="danger" size="sm" loading={deleteAutomation.isPending} onClick={() => confirmDeleteAutomation && deleteAutomation.mutate(confirmDeleteAutomation.id)}>
              Delete
            </Button>
          </>
        }
      >
        <p className="text-sm text-b9-ivory">"{confirmDeleteAutomation?.name}" and its schedule will be removed.</p>
      </Modal>
    </>
  );
}

// ---------------------------------------------------------------------------
// Campaign builder (create / edit)
// ---------------------------------------------------------------------------
function CampaignBuilder({ campaign, onClose, onSaved }: { campaign: CrmCampaign | null; onClose: () => void; onSaved: () => void }) {
  const { success, error: toastError } = useUiStore();
  const [form, setForm] = useState({
    name: campaign?.name ?? '',
    channel: campaign?.channel ?? 'WHATSAPP',
    segment: campaign?.segment ?? '',
    minSpend: campaign?.minSpend ? String(campaign.minSpend) : '',
    minVisits: campaign?.minVisits ? String(campaign.minVisits) : '',
    dormantDays: campaign?.dormantDays ? String(campaign.dormantDays) : '',
    vipOnly: campaign?.vipOnly ?? false,
    subject: campaign?.subject ?? '',
    message: campaign?.message ?? '',
    scheduledAt: campaign?.scheduledAt ? campaign.scheduledAt.slice(0, 16) : '',
  });

  const audienceParams = useMemo(
    () => ({
      ...(form.segment ? { segment: form.segment } : {}),
      ...(form.minSpend ? { minSpend: Number(form.minSpend) } : {}),
      ...(form.minVisits ? { minVisits: Number(form.minVisits) } : {}),
      ...(form.dormantDays ? { dormantDays: Number(form.dormantDays) } : {}),
      ...(form.vipOnly ? { vipOnly: true } : {}),
      channel: form.channel,
    }),
    [form.segment, form.minSpend, form.minVisits, form.dormantDays, form.vipOnly, form.channel],
  );

  const { data: audience } = useQuery<AudiencePreview>({
    queryKey: ['crm-audience-preview', audienceParams],
    queryFn: () => apiGet<AudiencePreview>('/crm/campaigns/audience', audienceParams).catch(() => ({ count: 0, sample: [] })),
  });

  const save = useMutation({
    mutationFn: () => {
      const body = {
        name: form.name.trim(),
        channel: form.channel,
        segment: form.segment || undefined,
        minSpend: form.minSpend ? Number(form.minSpend) : undefined,
        minVisits: form.minVisits ? Number(form.minVisits) : undefined,
        dormantDays: form.dormantDays ? Number(form.dormantDays) : undefined,
        vipOnly: form.vipOnly,
        subject: form.subject.trim() || undefined,
        message: form.message.trim(),
        scheduledAt: form.scheduledAt ? form.scheduledAt : undefined,
      };
      return campaign ? apiPut<CrmCampaign>(`/crm/campaigns/${campaign.id}`, body) : apiPost<CrmCampaign>('/crm/campaigns', body);
    },
    onSuccess: (c) => {
      success(campaign ? 'Campaign updated' : 'Campaign created', c?.name);
      onSaved();
    },
    onError: (err) => toastError('Save failed', getErrorMessage(err)),
  });

  const valid = form.name.trim().length > 0 && form.message.trim().length > 0 && (form.channel !== 'EMAIL' || form.subject.trim().length > 0);

  return (
    <Modal
      open
      onClose={onClose}
      title={campaign ? 'Edit campaign' : 'New campaign'}
      size="lg"
      footer={
        <>
          <Button variant="ghost" size="sm" onClick={onClose}>Cancel</Button>
          <Button size="sm" loading={save.isPending} disabled={!valid} onClick={() => save.mutate()}>
            {campaign ? 'Save campaign' : 'Create campaign'}
          </Button>
        </>
      }
    >
      <div className="grid gap-3 sm:grid-cols-2">
        <Input label="Campaign name" value={form.name} onChange={(e) => setForm({ ...form, name: e.target.value })} className="sm:col-span-2" />
        <Select label="Channel" value={form.channel} onChange={(e) => setForm({ ...form, channel: e.target.value })}>
          {CHANNELS.map((ch) => (
            <option key={ch} value={ch}>{smartLabel(ch)}</option>
          ))}
        </Select>
        <Select label="Segment" value={form.segment} onChange={(e) => setForm({ ...form, segment: e.target.value })}>
          <option value="">All guests</option>
          {SEGMENTS.map((s) => (
            <option key={s} value={s}>{smartLabel(s)}</option>
          ))}
        </Select>
        <Input label="Minimum spend (₹)" type="number" value={form.minSpend} onChange={(e) => setForm({ ...form, minSpend: e.target.value })} />
        <Input label="Minimum visits" type="number" value={form.minVisits} onChange={(e) => setForm({ ...form, minVisits: e.target.value })} />
        <Input label="Inactive for (days)" type="number" value={form.dormantDays} onChange={(e) => setForm({ ...form, dormantDays: e.target.value })} />
        <label className="flex cursor-pointer items-center gap-2 self-end pb-2 text-xs text-b9-ivory">
          <input type="checkbox" className="accent-b9-gold" checked={form.vipOnly} onChange={(e) => setForm({ ...form, vipOnly: e.target.checked })} />
          VIP guests only
        </label>
        {form.channel === 'EMAIL' && (
          <Input label="Email subject" value={form.subject} onChange={(e) => setForm({ ...form, subject: e.target.value })} className="sm:col-span-2" />
        )}
        <Textarea
          label="Message (use {{name}}, {{first_name}}, {{spend}}, {{visits}})"
          value={form.message}
          onChange={(e) => setForm({ ...form, message: e.target.value })}
          className="sm:col-span-2"
        />
        <Input
          label="Schedule send for (optional)"
          type="datetime-local"
          value={form.scheduledAt}
          onChange={(e) => setForm({ ...form, scheduledAt: e.target.value })}
          className="sm:col-span-2"
        />
        <div className="sm:col-span-2 rounded-xl border border-b9-border bg-b9-bg/50 p-3">
          <div className="flex items-center justify-between">
            <p className="b9-eyebrow">Audience preview</p>
            <span className="flex items-center gap-1.5 text-xs font-semibold text-b9-gold">
              <Users className="h-3.5 w-3.5" /> {num(audience?.count ?? 0)} reachable
            </span>
          </div>
          <p className="mt-1 text-[11px] text-b9-muted">
            Only guests who consented to {' '}
            {form.channel === 'EMAIL' ? 'email' : form.channel === 'SMS' ? 'SMS' : 'WhatsApp'} and have a valid address are included.
          </p>
          {(audience?.sample?.length ?? 0) > 0 && (
            <div className="mt-2 flex flex-wrap gap-1.5">
              {audience!.sample.slice(0, 12).map((g) => (
                <span key={g.id} className="rounded-full border border-b9-border px-2 py-0.5 text-[10px] text-b9-muted">
                  {g.fullName}
                </span>
              ))}
            </div>
          )}
        </div>
      </div>
    </Modal>
  );
}

// ---------------------------------------------------------------------------
// Campaign detail (recipients / delivery log)
// ---------------------------------------------------------------------------
function CampaignDetailModal({ id, onClose, canSend }: { id: number; onClose: () => void; canSend: boolean }) {
  const { success, error: toastError } = useUiStore();
  const queryClient = useQueryClient();
  const { data, isLoading, error, refetch, isFetching } = useQuery<CampaignDetail>({
    queryKey: ['crm-campaign-detail', id],
    queryFn: () => apiGet<CampaignDetail>(`/crm/campaigns/${id}`),
    refetchInterval: (q) => (q.state.status === 'error' && (q.state.error as { status?: number } | null)?.status !== 403 ? 4000 : false),
  });
  const send = useMutation({
    mutationFn: () => apiPost(`/crm/campaigns/${id}/send`),
    onSuccess: () => {
      success('Campaign sent');
      queryClient.invalidateQueries({ queryKey: ['crm-campaign-detail', id] });
      queryClient.invalidateQueries({ queryKey: ['crm-campaigns'] });
    },
    onError: (err) => toastError('Send failed', getErrorMessage(err)),
  });

  const c = data?.campaign;
  return (
    <Modal
      open
      onClose={onClose}
      title={c?.name ?? 'Campaign'}
      size="xl"
      footer={
        <>
          <Button variant="ghost" size="sm" onClick={onClose}>Close</Button>
          {canSend && c && c.status !== 'SENT' && c.status !== 'CANCELLED' && (
            <Button size="sm" loading={send.isPending} icon={<Send className="h-3.5 w-3.5" />} onClick={() => send.mutate()}>
              Send now
            </Button>
          )}
        </>
      }
    >
      {isLoading ? (
        <PageLoader />
      ) : !data ? (
        <LoadErrorCard
          title="Campaign detail is taking a moment to load"
          message={getErrorMessage(error)}
          retrying={isFetching}
          onRetry={() => refetch()}
        />
      ) : (
        <div className="space-y-4">
          <div className="flex flex-wrap items-center gap-2">
            <Badge status={c!.status} />
            <Badge status={c!.channel} />
            {c!.segment && <Badge status={c!.segment} />}
            {c!.vipOnly && <Badge status="VIP" />}
          </div>
          <div className="grid gap-3 sm:grid-cols-4">
            <StatCard label="Recipients" value={num(data.stats.total)} sub={`${num(data.audiencePreview.length)} matching now`} icon={<Users className="h-5 w-5" />} />
            <StatCard label="Sent" value={num(data.stats.sent)} icon={<Send className="h-5 w-5" />} accent="green" />
            <StatCard label="Failed" value={num(data.stats.failed)} icon={<XCircle className="h-5 w-5" />} accent="red" />
            <StatCard label="Queued" value={num(data.stats.queued)} sub={`${(c!.message ?? '').length} char message`} icon={<MessageCircle className="h-5 w-5" />} accent="blue" />
          </div>
          <div>
            <p className="b9-eyebrow mb-2">Message</p>
            <p className="whitespace-pre-wrap rounded-lg border border-b9-border bg-b9-bg/50 p-3 text-xs text-b9-ivory">{c!.message}</p>
          </div>
          <div>
            <p className="b9-eyebrow mb-2">Delivery log</p>
            {data.recipients.length === 0 ? (
              <p className="text-xs text-b9-muted">No recipients yet. Send the campaign to populate the log.</p>
            ) : (
              <div className="space-y-1.5">
                {data.recipients.map((r) => (
                  <div key={r.id} className="flex flex-wrap items-center justify-between gap-2 rounded-lg border border-b9-border bg-b9-bg/50 px-3 py-2 text-xs">
                    <div>
                      <p className="text-b9-ivory">{r.customerName}</p>
                      <p className="text-[10px] text-b9-muted">{r.mobile ?? r.email ?? '—'}</p>
                    </div>
                    <div className="flex items-center gap-2">
                      {r.provider && (
                        <span className={`rounded border px-1.5 py-0.5 text-[10px] ${
                          r.provider === 'SIMULATED' ? 'border-b9-warning/30 text-b9-warning' : 'border-b9-success/30 text-b9-success'
                        }`}>{r.provider === 'SIMULATED' ? 'simulated' : r.provider}</span>
                      )}
                      {r.rendered && <span className="max-w-[260px] truncate text-b9-muted">{r.rendered}</span>}
                      <Badge status={r.status} />
                    </div>
                  </div>
                ))}
              </div>
            )}
          </div>
          <div>
            <p className="b9-eyebrow mb-2">Audience preview</p>
            {data.audiencePreview.length === 0 ? (
              <p className="text-xs text-b9-muted">No guests match the current filters and consent rules.</p>
            ) : (
              <div className="flex flex-wrap gap-1.5">
                {data.audiencePreview.map((g) => (
                  <span key={g.id} className="rounded-full border border-b9-border px-2 py-0.5 text-[10px] text-b9-muted">
                    {g.fullName} {g.segment ? `· ${smartLabel(g.segment)}` : ''}
                  </span>
                ))}
              </div>
            )}
          </div>
        </div>
      )}
    </Modal>
  );
}

// ---------------------------------------------------------------------------
// Automation create/edit
// ---------------------------------------------------------------------------
function AutomationForm({ automation, onClose, onSaved }: { automation: CrmAutomation | null; onClose: () => void; onSaved: () => void }) {
  const { success, error: toastError } = useUiStore();
  const [form, setForm] = useState({
    name: automation?.name ?? '',
    triggerType: automation?.triggerType ?? 'BIRTHDAY',
    channel: automation?.channel ?? 'WHATSAPP',
    template: automation?.template ?? '',
    bonusPoints: automation?.bonusPoints ? String(automation.bonusPoints) : '',
    daysBefore: automation?.daysBefore ? String(automation.daysBefore) : '0',
    dormantDays: automation?.dormantDays ? String(automation.dormantDays) : '60',
    status: automation?.status ?? 'ACTIVE',
  });

  const save = useMutation({
    mutationFn: () => {
      const body = {
        name: form.name.trim(),
        triggerType: form.triggerType,
        channel: form.channel,
        template: form.template.trim(),
        bonusPoints: form.bonusPoints ? Number(form.bonusPoints) : 0,
        daysBefore: form.daysBefore ? Number(form.daysBefore) : 0,
        dormantDays: form.triggerType === 'WINBACK' && form.dormantDays ? Number(form.dormantDays) : undefined,
        status: form.status,
      };
      return automation ? apiPut<CrmAutomation>(`/crm/automations/${automation.id}`, body) : apiPost<CrmAutomation>('/crm/automations', body);
    },
    onSuccess: (a) => {
      success(automation ? 'Automation updated' : 'Automation created', a?.name);
      onSaved();
    },
    onError: (err) => toastError('Save failed', getErrorMessage(err)),
  });

  const valid = form.name.trim().length > 0 && form.template.trim().length > 0;

  return (
    <Modal
      open
      onClose={onClose}
      title={automation ? 'Edit automation' : 'New automation'}
      size="lg"
      footer={
        <>
          <Button variant="ghost" size="sm" onClick={onClose}>Cancel</Button>
          <Button size="sm" loading={save.isPending} disabled={!valid} onClick={() => save.mutate()}>
            {automation ? 'Save automation' : 'Create automation'}
          </Button>
        </>
      }
    >
      <div className="grid gap-3 sm:grid-cols-2">
        <Input label="Automation name" value={form.name} onChange={(e) => setForm({ ...form, name: e.target.value })} className="sm:col-span-2" />
        <Select label="Trigger" value={form.triggerType} onChange={(e) => setForm({ ...form, triggerType: e.target.value })}>
          {TRIGGERS.map((t) => (
            <option key={t} value={t}>{smartLabel(t)}</option>
          ))}
        </Select>
        <Select label="Channel" value={form.channel} onChange={(e) => setForm({ ...form, channel: e.target.value })}>
          {CHANNELS.map((ch) => (
            <option key={ch} value={ch}>{smartLabel(ch)}</option>
          ))}
        </Select>
        {form.triggerType === 'WINBACK' ? (
          <Input label="Dormant for (days)" type="number" value={form.dormantDays} onChange={(e) => setForm({ ...form, dormantDays: e.target.value })} />
        ) : (
          <Input label="Days before event" type="number" value={form.daysBefore} onChange={(e) => setForm({ ...form, daysBefore: e.target.value })} />
        )}
        <Input label="Bonus loyalty points (optional)" type="number" value={form.bonusPoints} onChange={(e) => setForm({ ...form, bonusPoints: e.target.value })} />
        <Textarea
          label="Message template (use {{name}}, {{first_name}}, {{spend}}, {{visits}})"
          value={form.template}
          onChange={(e) => setForm({ ...form, template: e.target.value })}
          className="sm:col-span-2"
        />
        <Select label="Status" value={form.status} onChange={(e) => setForm({ ...form, status: e.target.value })}>
          <option value="ACTIVE">Active</option>
          <option value="PAUSED">Paused</option>
        </Select>
      </div>
    </Modal>
  );
}

// ---------------------------------------------------------------------------
// Automation run history
// ---------------------------------------------------------------------------
function AutomationRunsModal({ automation, onClose }: { automation: CrmAutomation; onClose: () => void }) {
  const { data: runs = [], isLoading } = useQuery<CrmAutomationRun[]>({
    queryKey: ['crm-automation-runs', automation.id],
    queryFn: () => apiGet<CrmAutomationRun[]>(`/crm/automations/${automation.id}/runs`).catch(() => [] as CrmAutomationRun[]),
  });
  return (
    <Modal
      open
      onClose={onClose}
      title={`Runs · ${automation.name}`}
      size="xl"
      footer={<Button variant="ghost" size="sm" onClick={onClose}>Close</Button>}
    >
      {isLoading ? (
        <PageLoader />
      ) : runs.length === 0 ? (
        <EmptyState title="No runs yet" hint="Run the automation or wait for the 09:00 scheduler to fire." icon={<HistoryIcon className="h-6 w-6" />} />
      ) : (
        <div className="space-y-1.5">
          {runs.map((r) => (
            <div key={r.id} className="flex flex-wrap items-center justify-between gap-2 rounded-lg border border-b9-border bg-b9-bg/50 px-3 py-2 text-xs">
              <div>
                <p className="text-b9-ivory">{r.customerName}</p>
                <p className="max-w-[400px] truncate text-[10px] text-b9-muted">{r.message}</p>
              </div>
              <div className="flex items-center gap-2">
                {r.pointsAwarded ? <span className="text-[10px] text-b9-gold">+{r.pointsAwarded} pts</span> : null}
                <Badge status={r.status} />
                <span className="text-[10px] text-b9-muted">{r.createdAt ? fmtDateTime(r.createdAt) : ''}</span>
              </div>
            </div>
          ))}
        </div>
      )}
    </Modal>
  );
}
