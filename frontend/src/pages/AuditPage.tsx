import { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { clsx } from 'clsx';
import { ClipboardList, LogIn, RefreshCw, ShieldCheck, CheckCircle2, XCircle } from 'lucide-react';
import { apiGet } from '@/lib/api';
import type { PageResponse } from '@/types';
import { PageHeader } from '@/components/AppLayout';
import { Badge, Button, Card, EmptyState, PageLoader, Tabs } from '@/components/ui';
import { fmtDateTime, smartLabel } from '@/lib/format';

interface AuditLog {
  id: number;
  userId?: number;
  username?: string;
  action: string;
  entityType?: string;
  entityId?: string;
  description?: string;
  ipAddress?: string;
  createdAt: string;
}

interface LoginHistoryRow {
  id: number;
  username: string;
  success: boolean;
  ipAddress?: string;
  userAgent?: string;
  failureReason?: string;
  createdAt: string;
}

export function AuditPage() {
  const [tab, setTab] = useState<'audit' | 'logins'>('audit');

  const { data: auditPage, isLoading } = useQuery<PageResponse<AuditLog>>({
    queryKey: ['audit-logs'],
    queryFn: () => apiGet('/audit-logs', { page: 0, size: 100 }),
    enabled: tab === 'audit',
  });
  const { data: loginPage, isLoading: loginLoading } = useQuery<PageResponse<LoginHistoryRow>>({
    queryKey: ['login-history'],
    queryFn: () => apiGet('/login-history', { page: 0, size: 100 }),
    enabled: tab === 'logins',
  });

  return (
    <>
      <PageHeader
        eyebrow="Governance"
        title="Audit & Login History"
        subtitle="Immutable action trail and authentication attempts across the venue"
        actions={
          <Button variant="ghost" size="sm" icon={<RefreshCw className="h-4 w-4" />} onClick={() => (window.location.reload())}>
            Refresh
          </Button>
        }
      />

      <Tabs
        tabs={[
          { id: 'audit', label: 'Audit Trail', count: auditPage?.totalElements },
          { id: 'logins', label: 'Login History', count: loginPage?.totalElements },
        ]}
        value={tab}
        onChange={setTab}
      />

      <div className="mt-4">
        {tab === 'audit' ? (
          isLoading ? (
            <PageLoader />
          ) : (
            <Card>
              {(auditPage?.content ?? []).length === 0 ? (
                <EmptyState title="No audit entries yet" hint="Actions like billing, discounts, refunds and settings changes are logged here." icon={<ClipboardList className="h-6 w-6" />} />
              ) : (
                <div className="overflow-x-auto">
                  <table className="b9-table">
                    <thead>
                      <tr>
                        <th>Action</th>
                        <th>Entity</th>
                        <th>Description</th>
                        <th>User</th>
                        <th>IP</th>
                        <th>When</th>
                      </tr>
                    </thead>
                    <tbody>
                      {auditPage!.content.map((l) => (
                        <tr key={l.id}>
                          <td>
                            <span className="flex items-center gap-1.5 text-xs font-medium text-b9-ivory">
                              <ShieldCheck className="h-3.5 w-3.5 text-b9-gold" />
                              {smartLabel(l.action)}
                            </span>
                          </td>
                          <td className="text-xs text-b9-muted">
                            {l.entityType ? `${smartLabel(l.entityType)}${l.entityId ? ` #${l.entityId}` : ''}` : '—'}
                          </td>
                          <td className="max-w-[320px] truncate text-xs text-b9-muted">{l.description ?? '—'}</td>
                          <td className="text-xs text-b9-muted">{l.username ?? (l.userId ? `#${l.userId}` : 'system')}</td>
                          <td className="font-mono text-[11px] text-b9-muted">{l.ipAddress ?? '—'}</td>
                          <td className="text-xs text-b9-muted">{fmtDateTime(l.createdAt)}</td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </Card>
          )
        ) : loginLoading ? (
          <PageLoader />
        ) : (
          <Card>
            {(loginPage?.content ?? []).length === 0 ? (
              <EmptyState title="No login attempts recorded" icon={<LogIn className="h-6 w-6" />} />
            ) : (
              <div className="overflow-x-auto">
                <table className="b9-table">
                  <thead>
                    <tr>
                      <th>User</th>
                      <th>Result</th>
                      <th>Reason</th>
                      <th>IP</th>
                      <th>Device</th>
                      <th>When</th>
                    </tr>
                  </thead>
                  <tbody>
                    {loginPage!.content.map((l) => (
                      <tr key={l.id}>
                        <td className="text-xs font-medium text-b9-ivory">{l.username}</td>
                        <td>
                          <span
                            className={clsx(
                              'inline-flex items-center gap-1 rounded-full border px-2 py-0.5 text-[10px] font-semibold uppercase',
                              l.success
                                ? 'border-b9-success/40 bg-b9-success/10 text-b9-success'
                                : 'border-b9-error/40 bg-b9-error/10 text-b9-error',
                            )}
                          >
                            {l.success ? <CheckCircle2 className="h-3 w-3" /> : <XCircle className="h-3 w-3" />}
                            {l.success ? 'Success' : 'Failed'}
                          </span>
                        </td>
                        <td className="max-w-[200px] truncate text-xs text-b9-muted">{l.failureReason ?? '—'}</td>
                        <td className="font-mono text-[11px] text-b9-muted">{l.ipAddress ?? '—'}</td>
                        <td className="max-w-[240px] truncate text-[11px] text-b9-muted">{l.userAgent ?? '—'}</td>
                        <td className="text-xs text-b9-muted">{fmtDateTime(l.createdAt)}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </Card>
        )}
      </div>
    </>
  );
}
