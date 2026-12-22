import { useMemo, useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { clsx } from 'clsx';
import {
  Settings as SettingsIcon, RefreshCw, Save, Percent, Building2, ShieldCheck, Bell,
  CalendarRange, Printer, DatabaseBackup, Sparkles, Send,
} from 'lucide-react';
import { apiGet, apiPost, apiPut, getErrorMessage } from '@/lib/api';
import { useAuthStore } from '@/stores/authStore';
import { useUiStore } from '@/stores/uiStore';
import type { RestaurantSetting } from '@/types';
import { PageHeader } from '@/components/AppLayout';
import { Badge, Button, Card, Input, PageLoader, Select, Tabs, Toggle, Textarea } from '@/components/ui';
import { smartLabel } from '@/lib/format';

interface TaxCategory {
  id: number;
  code: string;
  name: string;
  ratePercent: number;
  appliesTo: string;
  isInclusive: boolean;
  isActive: boolean;
}

type Tab = 'general' | 'tax' | 'qr' | 'operations' | 'crm';

const CATEGORY_META: Record<string, { label: string; icon: React.ReactNode; hint: string }> = {
  GENERAL: { label: 'Restaurant profile', icon: <Building2 className="h-4 w-4" />, hint: 'Name, address and branding shown across the system and receipts.' },
  PROFILE: { label: 'Restaurant profile', icon: <Building2 className="h-4 w-4" />, hint: 'Name, address, contact and branding shown across the system and receipts.' },
  BUSINESS: { label: 'Billing rules', icon: <Percent className="h-4 w-4" />, hint: 'GST, service charge, rounding and invoice numbering.' },
  BILLING: { label: 'Billing rules', icon: <Percent className="h-4 w-4" />, hint: 'Invoice prefix, numbering, rounding and service charge.' },
  QR_SECURITY: { label: 'QR ordering & security', icon: <ShieldCheck className="h-4 w-4" />, hint: 'Geofence, Wi-Fi, session lifetime and anti-sharing controls.' },
  TAX: { label: 'Tax settings', icon: <Percent className="h-4 w-4" />, hint: 'Default tax behaviour.' },
  NOTIFICATION: { label: 'Notifications', icon: <Bell className="h-4 w-4" />, hint: 'Alert delays and escalation windows.' },
  LOYALTY: { label: 'Loyalty programme', icon: <SettingsIcon className="h-4 w-4" />, hint: 'Earn and redeem ratios.' },
  ALCOHOL: { label: 'Alcohol compliance', icon: <ShieldCheck className="h-4 w-4" />, hint: 'Legal drinking age and verification rules.' },
  COMPLIANCE: { label: 'Alcohol compliance', icon: <ShieldCheck className="h-4 w-4" />, hint: 'Legal drinking age and verification rules.' },
  RESERVATION: { label: 'Reservations', icon: <CalendarRange className="h-4 w-4" />, hint: 'Deposits, slot duration and booking windows.' },
  PRINTER: { label: 'Printers & KOT', icon: <Printer className="h-4 w-4" />, hint: 'Station names printed on kitchen, bar and billing tickets.' },
  BACKUP: { label: 'Backup & retention', icon: <DatabaseBackup className="h-4 w-4" />, hint: 'How long operational snapshots are kept.' },
  CRM: { label: 'CRM & loyalty automation', icon: <Sparkles className="h-4 w-4" />, hint: 'Birthday, anniversary and win-back automation controls.' },
  MESSAGING: { label: 'Messaging providers', icon: <Send className="h-4 w-4" />, hint: 'Email, SMS and WhatsApp delivery gateway configuration.' },
  FEEDBACK: { label: 'Feedback', icon: <Bell className="h-4 w-4" />, hint: 'Guest feedback collection controls.' },
};

export function SettingsPage() {
  const queryClient = useQueryClient();
  const { hasPermission } = useAuthStore();
  const { success, error: toastError } = useUiStore();
  const [tab, setTab] = useState<Tab>('general');
  const canManage = hasPermission('SETTINGS_MANAGE');

  const { data: settings = [], isLoading, isError, error, refetch, isFetching } = useQuery<RestaurantSetting[]>({
    queryKey: ['settings'],
    queryFn: () => apiGet('/settings'),
    // Keep polling while the screen is in its error state so a transient failure
    // (e.g. API still booting) heals itself without a manual refresh.
    refetchInterval: (q) => (q.state.status === 'error' ? 4000 : false),
  });
  const { data: taxes = [] } = useQuery<TaxCategory[]>({
    queryKey: ['tax-categories'],
    queryFn: () => apiGet<TaxCategory[]>('/tax-categories').catch(() => [] as TaxCategory[]),
  });

  const [draft, setDraft] = useState<Record<string, string>>({});
  const dirtyCount = Object.keys(draft).length;

  const save = useMutation({
    mutationFn: () =>
      apiPut('/settings', Object.entries(draft).map(([settingKey, settingValue]) => ({ settingKey, settingValue }))),
    onSuccess: () => {
      success('Settings saved');
      setDraft({});
      queryClient.invalidateQueries({ queryKey: ['settings'] });
      queryClient.invalidateQueries({ queryKey: ['public-config'] });
    },
    onError: (err) => toastError('Save failed', getErrorMessage(err)),
  });

  const grouped = useMemo(() => {
    const m = new Map<string, RestaurantSetting[]>();
    for (const s of settings) {
      const cat = s.category ?? 'GENERAL';
      if (!m.has(cat)) m.set(cat, []);
      m.get(cat)!.push(s);
    }
    return Array.from(m.entries());
  }, [settings]);

  // Category codes come from the backend seed data (PROFILE, BILLING, QR_SECURITY,
  // COMPLIANCE, RESERVATION, NOTIFICATION, LOYALTY, FEEDBACK, PRINTER, BACKUP,
  // CRM, MESSAGING). Legacy aliases are kept so older installs still render.
  const activeCategories: string[] =
    tab === 'general' ? ['PROFILE', 'GENERAL', 'BILLING', 'BUSINESS']
      : tab === 'qr' ? ['QR_SECURITY', 'COMPLIANCE', 'ALCOHOL']
        : tab === 'operations' ? ['RESERVATION', 'NOTIFICATION', 'LOYALTY', 'FEEDBACK', 'PRINTER', 'BACKUP', 'OPERATIONS']
          : tab === 'crm' ? ['CRM', 'MESSAGING'] : [];

  function valueOf(s: RestaurantSetting): string {
    return draft[s.settingKey] ?? s.settingValue ?? '';
  }

  function setValue(key: string, value: string) {
    setDraft((prev) => ({ ...prev, [key]: value }));
  }

  if (isLoading) return <PageLoader />;

  // If settings exist, render them even when a background revalidation fails.
  // Only show the full error card when we have nothing to display at all.
  if (isError && settings.length === 0) {
    return (
      <>
        <PageHeader eyebrow="Configuration" title="Settings" subtitle="Restaurant profile, billing rules, QR security and operational policy" />
        <Card>
          <div className="mx-auto max-w-md p-8 text-center">
            <p className="text-sm font-semibold text-b9-ivory">Settings could not be loaded</p>
            <p className="mt-1 text-xs leading-relaxed text-b9-muted">
              {getErrorMessage(error) || 'The server may still be starting up. Retrying automatically.'}
            </p>
            <div className="mt-4 flex justify-center">
              <Button size="sm" icon={<RefreshCw className="h-4 w-4" />} loading={isFetching} onClick={() => refetch()}>
                Try again
              </Button>
            </div>
          </div>
        </Card>
      </>
    );
  }

  return (
    <>
      <PageHeader
        eyebrow="Configuration"
        title="Settings"
        subtitle="Restaurant profile, billing rules, QR security and operational policy"
        actions={
          <>
            <Button variant="ghost" size="sm" icon={<RefreshCw className="h-4 w-4" />} onClick={() => queryClient.invalidateQueries({ queryKey: ['settings'] })}>
              Refresh
            </Button>
            {canManage && dirtyCount > 0 && (
              <Button size="sm" icon={<Save className="h-4 w-4" />} loading={save.isPending} onClick={() => save.mutate()}>
                Save {dirtyCount} change{dirtyCount > 1 ? 's' : ''}
              </Button>
            )}
          </>
        }
      />

      <Tabs
        tabs={[
          { id: 'general', label: 'General & Billing' },
          { id: 'qr', label: 'QR Security' },
          { id: 'tax', label: 'Tax Categories', count: taxes.length },
          { id: 'operations', label: 'Operations' },
          { id: 'crm', label: 'CRM & Messaging' },
        ]}
        value={tab}
        onChange={setTab}
      />

      <div className="mt-5 space-y-5">
        {tab === 'tax' ? (
          <TaxPanel taxes={taxes} canManage={canManage} />
        ) : (
          grouped
            .filter(([cat]) => activeCategories.includes(cat))
            .map(([cat, list]) => {
              const meta = CATEGORY_META[cat] ?? { label: smartLabel(cat), icon: <SettingsIcon className="h-4 w-4" />, hint: '' };
              return (
                <Card key={cat}>
                  <div className="flex items-center gap-2.5 border-b border-b9-border px-4 py-3">
                    <span className="rounded-lg bg-b9-gold/10 p-1.5 text-b9-gold">{meta.icon}</span>
                    <div>
                      <h3 className="text-sm font-semibold text-b9-ivory">{meta.label}</h3>
                      {meta.hint && <p className="text-[11px] text-b9-muted">{meta.hint}</p>}
                    </div>
                  </div>
                  <div className="grid gap-4 p-4 sm:grid-cols-2">
                    {list.map((s) => (
                      <SettingField key={s.settingKey} setting={s} value={valueOf(s)} disabled={!canManage} onChange={(v) => setValue(s.settingKey, v)} />
                    ))}
                  </div>
                </Card>
              );
            })
        )}
      </div>
    </>
  );
}

function SettingField({ setting, value, disabled, onChange }: { setting: RestaurantSetting; value: string; disabled: boolean; onChange: (v: string) => void }) {
  const label = setting.settingKey.split('.').slice(-1)[0].replace(/_/g, ' ');
  const type = setting.valueType;
  const isBool = type === 'BOOLEAN';
  const boolVal = value === 'true' || value === '1';

  if (isBool) {
    return (
      <div className="flex items-center justify-between rounded-xl border border-b9-border bg-b9-bg/50 px-3.5 py-3">
        <div>
          <p className="text-xs font-medium capitalize text-b9-ivory">{smartLabel(label)}</p>
          {setting.description && <p className="mt-0.5 text-[11px] text-b9-muted">{setting.description}</p>}
        </div>
        <Toggle checked={boolVal} disabled={disabled} onChange={() => onChange(boolVal ? 'false' : 'true')} />
      </div>
    );
  }

  return (
    <div>
      <label className="b9-label capitalize flex items-center justify-between">
        <span>{smartLabel(label)}</span>
        <span className="text-[9px] normal-case text-b9-muted/60">{type}</span>
      </label>
      <Input
        type={type === 'INTEGER' || type === 'DECIMAL' ? 'number' : 'text'}
        value={value}
        disabled={disabled}
        onChange={(e) => onChange(e.target.value)}
      />
      {setting.description && <p className="mt-1 text-[11px] text-b9-muted">{setting.description}</p>}
    </div>
  );
}

function TaxPanel({ taxes, canManage }: { taxes: TaxCategory[]; canManage: boolean }) {
  const queryClient = useQueryClient();
  const { success, error: toastError } = useUiStore();
  const [form, setForm] = useState({ code: '', name: '', ratePercent: 5, appliesTo: 'FOOD', isInclusive: false });

  const create = useMutation({
    mutationFn: () => apiPost('/tax-categories', form),
    onSuccess: () => {
      success('Tax category created');
      setForm({ code: '', name: '', ratePercent: 5, appliesTo: 'FOOD', isInclusive: false });
      queryClient.invalidateQueries({ queryKey: ['tax-categories'] });
    },
    onError: (err) => toastError('Creation failed', getErrorMessage(err)),
  });

  return (
    <div className="space-y-4">
      <Card>
        <div className="overflow-x-auto">
          <table className="b9-table">
            <thead>
              <tr>
                <th>Code</th>
                <th>Name</th>
                <th>Rate</th>
                <th>Applies to</th>
                <th>Inclusive</th>
                <th>Status</th>
              </tr>
            </thead>
            <tbody>
              {taxes.map((t) => (
                <tr key={t.id}>
                  <td className="font-mono text-xs text-b9-ivory">{t.code}</td>
                  <td className="text-xs">{t.name}</td>
                  <td className="text-xs text-b9-gold">{Number(t.ratePercent).toFixed(2)}%</td>
                  <td className="text-xs text-b9-muted">{smartLabel(t.appliesTo)}</td>
                  <td className="text-xs text-b9-muted">{t.isInclusive ? 'Yes' : 'No'}</td>
                  <td><Badge status={t.isActive ? 'ACTIVE' : 'DISABLED'} /></td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </Card>

      {canManage && (
        <Card title="Add tax category">
          <div className="grid gap-3 p-4 sm:grid-cols-5">
            <Input label="Code" placeholder="GST_FOOD_5" value={form.code} onChange={(e) => setForm({ ...form, code: e.target.value.toUpperCase() })} />
            <Input label="Name" placeholder="GST Food 5%" value={form.name} onChange={(e) => setForm({ ...form, name: e.target.value })} />
            <Input label="Rate %" type="number" min={0} max={100} step="0.01" value={form.ratePercent} onChange={(e) => setForm({ ...form, ratePercent: Number(e.target.value) })} />
            <Select label="Applies to" value={form.appliesTo} onChange={(e) => setForm({ ...form, appliesTo: e.target.value })}>
              {['FOOD', 'ALCOHOL', 'SERVICE', 'LUXURY', 'ALL'].map((a) => <option key={a} value={a}>{a}</option>)}
            </Select>
            <div className="flex items-end">
              <Button className="w-full" loading={create.isPending} disabled={!form.code.trim() || !form.name.trim()} onClick={() => create.mutate()}>
                Add
              </Button>
            </div>
          </div>
        </Card>
      )}
    </div>
  );
}
