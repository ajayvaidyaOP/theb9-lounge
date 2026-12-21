import { useEffect, useMemo, useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { clsx } from 'clsx';
import QRCodeLib from 'qrcode';
import {
  QrCode, Plus, RefreshCw, Copy, Check, Download, Printer, RotateCcw, Ban, Play, ShieldCheck,
  MapPin, Wifi, KeyRound, Clock, ScanLine, Activity,
} from 'lucide-react';
import { apiGet, apiPost, getErrorMessage } from '@/lib/api';
import { useAuthStore } from '@/stores/authStore';
import { useUiStore } from '@/stores/uiStore';
import type { FloorPlan } from '@/types';
import { PageHeader } from '@/components/AppLayout';
import { Badge, Button, Card, EmptyState, Modal, PageLoader, StatCard, Tabs } from '@/components/ui';
import { fmtDateTime, smartLabel } from '@/lib/format';

interface QrRecord {
  id: number;
  tableId: number;
  tableNumber?: string;
  sectionId?: number;
  tokenId: string;
  version: number;
  tokenGeneration: number;
  status: string;
  label?: string;
  expiresAt?: string;
  revokedAt?: string;
  qrOrderingEnabled?: boolean;
  createdAt?: string;
}

interface VerificationLog {
  id: number;
  qrCodeId?: number;
  tableId?: number;
  tokenId?: string;
  sessionId?: number;
  result: string;
  method?: string;
  reason?: string;
  distanceMeters?: number;
  ipAddress?: string;
  createdAt: string;
}

interface TableSession {
  id: number;
  sessionRef: string;
  tableId: number;
  status: string;
  verificationMethod?: string;
  guestCount?: number;
  expiresAt: string;
  createdAt?: string;
}

/** Builds the customer-facing URL that the printed QR points at. */
function orderUrl(tokenId: string): string {
  const base = `${window.location.origin}/order`;
  return `${base}?t=${encodeURIComponent(tokenId)}`;
}

export function QrCodesPage() {
  const queryClient = useQueryClient();
  const { hasPermission } = useAuthStore();
  const { success, error: toastError } = useUiStore();
  const [tab, setTab] = useState<'codes' | 'sessions' | 'logs'>('codes');
  const [preview, setPreview] = useState<QrRecord | null>(null);

  const canManage = hasPermission('QR_MANAGE');
  const canCloseSession = hasPermission('TABLE_SESSION_MANAGE');

  const { data: codes = [], isLoading } = useQuery<QrRecord[]>({
    queryKey: ['qr-codes'],
    queryFn: () => apiGet('/admin/qr-codes'),
  });
  const { data: sessions = [] } = useQuery<TableSession[]>({
    queryKey: ['table-sessions'],
    queryFn: () => apiGet('/admin/table-sessions'),
    refetchInterval: 30000,
  });
  const { data: logs = [] } = useQuery<VerificationLog[]>({
    queryKey: ['qr-logs'],
    queryFn: () => apiGet('/admin/qr-verification-logs', { page: 0, size: 60 }),
    enabled: tab === 'logs',
  });
  const { data: plan } = useQuery<FloorPlan>({
    queryKey: ['floor-plan'],
    queryFn: () => apiGet('/floor-plan'),
  });

  const generate = useMutation({
    mutationFn: (tableId: number) => apiPost<{ tokenId: string; id: number }>(`/admin/qr-codes/table/${tableId}/generate`),
    onSuccess: (res) => {
      success('QR code generated', 'A fresh secure token is now active.');
      queryClient.invalidateQueries({ queryKey: ['qr-codes'] });
      const found = { ...(codes.find((c) => c.id === res.id) ?? ({} as QrRecord)) };
      void found;
    },
    onError: (err) => toastError('Generation failed', getErrorMessage(err)),
  });

  const rotate = useMutation({
    mutationFn: (id: number) => apiPost(`/admin/qr-codes/${id}/rotate`),
    onSuccess: () => {
      success('Secret rotated', 'Existing scans are invalidated for the next window.');
      queryClient.invalidateQueries({ queryKey: ['qr-codes'] });
    },
    onError: (err) => toastError('Rotate failed', getErrorMessage(err)),
  });

  const setStatus = useMutation({
    mutationFn: ({ id, status }: { id: number; status: string }) => apiPost(`/admin/qr-codes/${id}/status?status=${status}`),
    onSuccess: () => {
      success('QR status updated');
      queryClient.invalidateQueries({ queryKey: ['qr-codes'] });
    },
    onError: (err) => toastError('Update failed', getErrorMessage(err)),
  });

  const revoke = useMutation({
    mutationFn: (id: number) => apiPost(`/admin/qr-codes/${id}/revoke`),
    onSuccess: () => {
      success('QR revoked');
      queryClient.invalidateQueries({ queryKey: ['qr-codes'] });
    },
    onError: (err) => toastError('Revoke failed', getErrorMessage(err)),
  });

  const closeSession = useMutation({
    mutationFn: (id: number) => apiPost(`/admin/table-sessions/${id}/close?reason=Closed%20by%20staff`),
    onSuccess: () => {
      success('Session closed');
      queryClient.invalidateQueries({ queryKey: ['table-sessions'] });
    },
    onError: (err) => toastError('Could not close session', getErrorMessage(err)),
  });

  const activeCount = codes.filter((c) => c.status === 'ACTIVE').length;
  const tablesWithQr = new Set(codes.filter((c) => c.status === 'ACTIVE').map((c) => c.tableId));
  const tablesMissing = (plan?.tables ?? []).filter((t) => !t.mergedIntoTableId && !tablesWithQr.has(t.id));

  return (
    <>
      <PageHeader
        eyebrow="QR security"
        title="QR Codes & Table Sessions"
        subtitle="Rotating HMAC proofs, geofence verification, device-bound sessions and audit logs"
        actions={
          <Button variant="ghost" size="sm" icon={<RefreshCw className="h-4 w-4" />} onClick={() => queryClient.invalidateQueries({ queryKey: ['qr-codes'] })}>
            Refresh
          </Button>
        }
      />

      <div className="mb-4 grid gap-3 sm:grid-cols-3">
        <StatCard label="Active QR codes" value={activeCount} sub={`${tablesMissing.length} tables without one`} icon={<QrCode className="h-5 w-5" />} accent="gold" />
        <StatCard label="Live table sessions" value={sessions.filter((s) => s.status === 'ACTIVE').length} sub="Verified devices currently ordering" icon={<Activity className="h-5 w-5" />} accent="green" />
        <StatCard label="Verification logs" value={logs.length > 0 ? logs.length : '—'} sub="Latest checks (GPS, Wi-Fi, PIN)" icon={<ShieldCheck className="h-5 w-5" />} accent="blue" />
      </div>

      <Tabs
        tabs={[
          { id: 'codes', label: 'QR Codes', count: codes.length },
          { id: 'sessions', label: 'Table Sessions', count: sessions.length },
          { id: 'logs', label: 'Verification Logs' },
        ]}
        value={tab}
        onChange={setTab}
      />

      <div className="mt-4">
        {tab === 'codes' && (
          <>
            {tablesMissing.length > 0 && canManage && (
              <Card className="mb-4" title="Tables without a QR code">
                <div className="flex flex-wrap gap-2 p-4">
                  {tablesMissing.map((t) => (
                    <Button key={t.id} size="sm" variant="secondary" loading={generate.isPending} onClick={() => generate.mutate(t.id)}>
                      + Generate for {t.tableNumber}
                    </Button>
                  ))}
                </div>
              </Card>
            )}

            {isLoading ? (
              <PageLoader />
            ) : codes.length === 0 ? (
              <Card>
                <EmptyState title="No QR codes yet" hint="Generate a secure QR code for each table to enable guest ordering." icon={<QrCode className="h-6 w-6" />} />
              </Card>
            ) : (
              <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-4">
                {codes.map((qr) => (
                  <div key={qr.id} className={clsx('b9-card p-4', qr.status !== 'ACTIVE' && 'opacity-70')}>
                    <div className="flex items-start justify-between">
                      <div>
                        <p className="text-base font-semibold text-b9-ivory">{qr.tableNumber ?? `Table #${qr.tableId}`}</p>
                        <p className="text-[11px] text-b9-muted">{qr.label ?? 'Table QR'} · v{qr.version}</p>
                      </div>
                      <Badge status={qr.status} />
                    </div>

                    <div className="mt-3 flex items-center justify-center rounded-xl border border-b9-border bg-white p-3">
                      <QrPreview tokenId={qr.tokenId} size={112} />
                    </div>

                    <div className="mt-3 space-y-1 text-[10px] text-b9-muted">
                      <p className="truncate">Token: <span className="font-mono text-b9-ivory/80">{qr.tokenId.slice(0, 18)}…</span></p>
                      <p>Generation {qr.tokenGeneration} · {qr.createdAt ? fmtDateTime(qr.createdAt) : '—'}</p>
                    </div>

                    <div className="mt-3 flex flex-wrap gap-1.5">
                      <Button size="sm" variant="secondary" onClick={() => setPreview(qr)}>View / print</Button>
                      {canManage && qr.status === 'ACTIVE' && (
                        <Button size="sm" variant="ghost" loading={rotate.isPending} onClick={() => rotate.mutate(qr.id)} title="Rotate secret">
                          <RotateCcw className="h-3.5 w-3.5" />
                        </Button>
                      )}
                      {canManage && qr.status === 'ACTIVE' && (
                        <Button size="sm" variant="ghost" onClick={() => setStatus.mutate({ id: qr.id, status: 'DISABLED' })} title="Disable">
                          <Ban className="h-3.5 w-3.5" />
                        </Button>
                      )}
                      {canManage && qr.status === 'DISABLED' && (
                        <Button size="sm" variant="ghost" onClick={() => setStatus.mutate({ id: qr.id, status: 'ACTIVE' })} title="Enable">
                          <Play className="h-3.5 w-3.5" />
                        </Button>
                      )}
                      {canManage && qr.status !== 'REVOKED' && (
                        <Button size="sm" variant="ghost" onClick={() => revoke.mutate(qr.id)} title="Revoke">
                          Revoke
                        </Button>
                      )}
                    </div>
                  </div>
                ))}
              </div>
            )}
          </>
        )}

        {tab === 'sessions' && (
          <Card>
            {sessions.length === 0 ? (
              <EmptyState title="No active table sessions" hint="Guest sessions appear here once they verify a QR code." icon={<Activity className="h-6 w-6" />} />
            ) : (
              <div className="overflow-x-auto">
                <table className="b9-table">
                  <thead>
                    <tr>
                      <th>Session</th>
                      <th>Table</th>
                      <th>Method</th>
                      <th>Guests</th>
                      <th>Expires</th>
                      <th>Status</th>
                      <th />
                    </tr>
                  </thead>
                  <tbody>
                    {sessions.map((s) => (
                      <tr key={s.id}>
                        <td className="font-mono text-xs text-b9-ivory">{s.sessionRef}</td>
                        <td className="text-xs">{plan?.tables.find((t) => t.id === s.tableId)?.tableNumber ?? `#${s.tableId}`}</td>
                        <td className="text-xs text-b9-muted">{smartLabel(s.verificationMethod ?? '—')}</td>
                        <td className="text-xs">{s.guestCount ?? 1}</td>
                        <td className="text-xs text-b9-muted">{fmtDateTime(s.expiresAt)}</td>
                        <td><Badge status={s.status} /></td>
                        <td>
                          {canCloseSession && s.status === 'ACTIVE' && (
                            <Button size="sm" variant="danger" loading={closeSession.isPending} onClick={() => closeSession.mutate(s.id)}>
                              Close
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
        )}

        {tab === 'logs' && (
          <Card>
            {logs.length === 0 ? (
              <EmptyState title="No verification logs" hint="Every QR scan attempt is recorded here with its outcome." icon={<ScanLine className="h-6 w-6" />} />
            ) : (
              <div className="overflow-x-auto">
                <table className="b9-table">
                  <thead>
                    <tr>
                      <th>Result</th>
                      <th>Method</th>
                      <th>Reason</th>
                      <th>Distance</th>
                      <th>IP</th>
                      <th>Time</th>
                    </tr>
                  </thead>
                  <tbody>
                    {logs.map((l) => (
                      <tr key={l.id}>
                        <td><Badge status={l.result === 'SUCCESS' ? 'SUCCESS' : l.result === 'DENIED' ? 'FAILED' : l.result} /></td>
                        <td className="text-xs text-b9-muted">{smartLabel(l.method ?? '—')}</td>
                        <td className="max-w-[260px] truncate text-xs text-b9-muted">{l.reason ?? '—'}</td>
                        <td className="text-xs text-b9-muted">{l.distanceMeters != null ? `${Number(l.distanceMeters).toFixed(0)} m` : '—'}</td>
                        <td className="font-mono text-[11px] text-b9-muted">{l.ipAddress ?? '—'}</td>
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

      {preview && <QrPoster qr={preview} onClose={() => setPreview(null)} />}
    </>
  );
}

/** Renders a QR code using the `qrcode` npm library (no external CDN or network calls). */
function QrPreview({ tokenId, size }: { tokenId: string; size: number }) {
  const [dataUrl, setDataUrl] = useState<string>('');
  useEffect(() => {
    let alive = true;
    QRCodeLib.toDataURL(orderUrl(tokenId), {
      errorCorrectionLevel: 'M',
      margin: 1,
      width: size * 2,
      color: { dark: '#17191D', light: '#FFFFFF' },
    })
      .then((url) => {
        if (alive) setDataUrl(url);
      })
      .catch(() => {
        /* ignore — falls back to empty */
      });
    return () => {
      alive = false;
    };
  }, [tokenId, size]);

  return dataUrl ? (
    <img src={dataUrl} alt="Table QR code" width={size} height={size} className="rounded" />
  ) : (
    <div className="skeleton" style={{ width: size, height: size }} />
  );
}

function QrPoster({ qr, onClose }: { qr: QrRecord; onClose: () => void }) {
  const url = orderUrl(qr.tokenId);
  const [copied, setCopied] = useState(false);
  const [dataUrl, setDataUrl] = useState('');

  useEffect(() => {
    QRCodeLib.toDataURL(url, { errorCorrectionLevel: 'H', margin: 2, width: 720, color: { dark: '#17191D', light: '#FFFFFF' } })
      .then(setDataUrl)
      .catch(() => {});
  }, [url]);

  async function copy() {
    try {
      await navigator.clipboard.writeText(url);
      setCopied(true);
      setTimeout(() => setCopied(false), 2000);
    } catch {
      /* clipboard blocked */
    }
  }

  function download() {
    if (!dataUrl) return;
    const link = document.createElement('a');
    link.href = dataUrl;
    link.download = `b9-qr-table-${qr.tableNumber ?? qr.tableId}-v${qr.version}.png`;
    link.click();
  }

  return (
    <Modal
      open
      onClose={onClose}
      title={`Table QR · ${qr.tableNumber ?? qr.tableId}`}
      size="lg"
      footer={
        <>
          <Button variant="ghost" size="sm" icon={<Printer className="h-3.5 w-3.5" />} onClick={() => window.print()}>
            Print poster
          </Button>
          <Button variant="secondary" size="sm" icon={copied ? <Check className="h-3.5 w-3.5" /> : <Copy className="h-3.5 w-3.5" />} onClick={copy}>
            {copied ? 'Copied link' : 'Copy order link'}
          </Button>
          <Button size="sm" icon={<Download className="h-3.5 w-3.5" />} onClick={download}>
            Download PNG
          </Button>
        </>
      }
    >
      <div className="b9-print-area mx-auto max-w-sm rounded-2xl border border-b9-border bg-white p-6 text-center text-b9-bg">
        <p className="font-display text-2xl font-bold tracking-wide text-[#17191D]">THE B9 LOUNGE</p>
        <p className="mt-0.5 text-[10px] uppercase tracking-[0.25em] text-[#8a7350]">Scan to order from your table</p>
        <div className="my-5 flex justify-center">
          {dataUrl ? <img src={dataUrl} alt="QR" className="h-60 w-60" /> : <div className="skeleton h-60 w-60" />}
        </div>
        <p className="text-lg font-semibold text-[#17191D]">Table {qr.tableNumber ?? qr.tableId}</p>
        <p className="mt-1 text-[11px] text-[#555]">1. Scan with your phone camera</p>
        <p className="text-[11px] text-[#555]">2. Verify you're at the venue</p>
        <p className="text-[11px] text-[#555]">3. Browse the menu &amp; order to your seat</p>
        <p className="mt-3 break-all font-mono text-[9px] text-[#888]">{url}</p>
      </div>

      <div className="mt-4 rounded-xl border border-b9-border bg-b9-bg/50 p-3 text-[11px] text-b9-muted">
        <p className="flex items-center gap-2"><MapPin className="h-3.5 w-3.5 text-b9-gold" /> Geofence enforced at the configured radius</p>
        <p className="mt-1 flex items-center gap-2"><Wifi className="h-3.5 w-3.5 text-b9-gold" /> Optional Wi-Fi SSID check</p>
        <p className="mt-1 flex items-center gap-2"><KeyRound className="h-3.5 w-3.5 text-b9-gold" /> Staff PIN fallback supported</p>
        <p className="mt-1 flex items-center gap-2"><Clock className="h-3.5 w-3.5 text-b9-gold" /> Rotating proof window every 30s prevents shared screenshots</p>
      </div>
    </Modal>
  );
}
