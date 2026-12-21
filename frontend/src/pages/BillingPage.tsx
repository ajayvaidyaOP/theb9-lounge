import { useMemo, useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { clsx } from 'clsx';
import {
  ReceiptText, RefreshCw, Search, IndianRupee, Printer, Split, Percent, Undo2, CreditCard, Banknote,
  Smartphone, Wallet, Plus, Eye,
} from 'lucide-react';
import { apiGet, apiPost, getErrorMessage } from '@/lib/api';
import { useAuthStore } from '@/stores/authStore';
import { useUiStore } from '@/stores/uiStore';
import type { Invoice, OrderView, PageResponse, PaymentRecord, RefundRecord } from '@/types';
import { PageHeader } from '@/components/AppLayout';
import { Badge, Button, Card, EmptyState, Input, Modal, PageLoader, Select, StatCard, Textarea } from '@/components/ui';
import { fmtDateTime, money, smartLabel } from '@/lib/format';

const PAYMENT_MODES = [
  { id: 'CASH', label: 'Cash', icon: <Banknote className="h-4 w-4" /> },
  { id: 'UPI', label: 'UPI', icon: <Smartphone className="h-4 w-4" /> },
  { id: 'CARD', label: 'Card', icon: <CreditCard className="h-4 w-4" /> },
  { id: 'WALLET', label: 'Wallet', icon: <Wallet className="h-4 w-4" /> },
  { id: 'NET_BANKING', label: 'Net banking', icon: <IndianRupee className="h-4 w-4" /> },
];

type Tab = 'invoices' | 'payments' | 'refunds';

export function BillingPage() {
  const queryClient = useQueryClient();
  const { hasPermission } = useAuthStore();
  const { success, error: toastError } = useUiStore();
  const [tab, setTab] = useState<Tab>('invoices');
  const [q, setQ] = useState('');
  const [statusFilter, setStatusFilter] = useState('');
  const [invoice, setInvoice] = useState<Invoice | null>(null);
  const [payFor, setPayFor] = useState<Invoice | null>(null);
  const [splitFor, setSplitFor] = useState<Invoice | null>(null);
  const [refundFor, setRefundFor] = useState<PaymentRecord | null>(null);
  const [pendingBill, setPendingBill] = useState<OrderView[] | null>(null);

  const canBill = hasPermission('BILLING_MANAGE');
  const canPay = hasPermission('PAYMENT_MANAGE');
  const canDiscount = hasPermission('DISCOUNT_APPLY');
  const canRefund = hasPermission('REFUND_MANAGE');

  const { data: invoicesPage, isLoading } = useQuery<{ content: Invoice[]; totalElements: number }>({
    queryKey: ['invoices', statusFilter, q],
    queryFn: () =>
      apiGet('/invoices', {
        page: 0,
        size: 100,
        ...(statusFilter ? { status: statusFilter } : {}),
        ...(q.trim() ? { q: q.trim() } : {}),
      }),
  });
  const { data: invoiceDetail } = useQuery<Invoice>({
    queryKey: ['invoice', invoice?.id],
    queryFn: () => apiGet(`/invoices/${invoice!.id}`),
    enabled: !!invoice,
  });
  const { data: payments = [] } = useQuery<PaymentRecord[]>({
    queryKey: ['payments'],
    queryFn: () => apiGet('/payments', {}),
    enabled: tab === 'payments',
  });
  const { data: pendingPayments = [] } = useQuery<PaymentRecord[]>({
    queryKey: ['payments-pending'],
    queryFn: () => apiGet<PaymentRecord[]>('/payments/pending-verification').catch(() => [] as PaymentRecord[]),
    enabled: canPay,
  });
  const { data: refunds = [] } = useQuery<RefundRecord[]>({
    queryKey: ['refunds'],
    queryFn: () => apiGet('/refunds'),
    enabled: tab === 'refunds' && canRefund,
  });
  const { data: discounts = [] } = useQuery<{ id: number; code: string; name: string; discountType: string; value: number; isActive: boolean }[]>({
    queryKey: ['discounts'],
    queryFn: () => apiGet<{ id: number; code: string; name: string; discountType: string; value: number; isActive: boolean }[]>('/discounts').catch(() => [] as { id: number; code: string; name: string; discountType: string; value: number; isActive: boolean }[]),
  });

  const { data: billableOrders } = useQuery<PageResponse<OrderView>>({
    queryKey: ['orders-billable'],
    queryFn: () => apiGet('/orders', { status: 'BILLING_REQUESTED,SERVED,READY', page: 0, size: 50 }),
    enabled: canBill,
  });

  const invoices = invoicesPage?.content ?? [];

  const totals = useMemo(() => {
    const paid = invoices.filter((i) => i.status === 'PAID').reduce((s, i) => s + Number(i.totalAmount), 0);
    const due = invoices.filter((i) => i.status !== 'PAID' && i.status !== 'CANCELLED').reduce((s, i) => s + Number(i.balanceDue), 0);
    return { paid, due, count: invoices.length };
  }, [invoices]);

  const generateBill = useMutation({
    mutationFn: (orderId: number) =>
      apiPost<Invoice>('/invoices/generate', {
        orderId,
        customerName: undefined,
      }),
    onSuccess: (inv) => {
      success('Invoice generated', inv.invoiceNumber);
      setPendingBill(null);
      queryClient.invalidateQueries({ queryKey: ['invoices'] });
      setInvoice(inv);
    },
    onError: (err) => toastError('Invoice generation failed', getErrorMessage(err)),
  });

  const settle = useMutation({
    mutationFn: ({ invoiceId, amount, mode, notes }: { invoiceId: number; amount: number; mode: string; notes?: string }) =>
      apiPost('/payments', { invoiceId, amount, paymentMode: mode, referenceNotes: notes }),
    onSuccess: () => {
      success('Payment recorded');
      setPayFor(null);
      queryClient.invalidateQueries({ queryKey: ['invoices'] });
      queryClient.invalidateQueries({ queryKey: ['invoice'] });
      queryClient.invalidateQueries({ queryKey: ['payments'] });
    },
    onError: (err) => toastError('Payment failed', getErrorMessage(err)),
  });

  const applyCode = useMutation({
    mutationFn: ({ orderId, code }: { orderId: number; code: string }) =>
      apiPost(`/orders/${orderId}/discount/code`, { code }),
    onSuccess: () => {
      success('Discount applied');
      queryClient.invalidateQueries({ queryKey: ['invoice'] });
      queryClient.invalidateQueries({ queryKey: ['invoices'] });
    },
    onError: (err) => toastError('Discount failed', getErrorMessage(err)),
  });

  return (
    <>
      <PageHeader
        eyebrow="Commerce"
        title="Billing & Payments"
        subtitle="Generate GST invoices, settle payments, split bills and manage refunds"
        actions={
          <>
            <Button variant="ghost" size="sm" icon={<RefreshCw className="h-4 w-4" />} onClick={() => queryClient.invalidateQueries({ queryKey: ['invoices'] })}>
              Refresh
            </Button>
            {canBill && (
              <Button size="sm" icon={<Plus className="h-4 w-4" />} onClick={() => setPendingBill(billableOrders?.content ?? [])}>
                New invoice
              </Button>
            )}
          </>
        }
      />

      <div className="mb-4 grid gap-3 sm:grid-cols-3">
        <StatCard label="Invoices (current view)" value={totals.count} icon={<ReceiptText className="h-5 w-5" />} />
        <StatCard label="Collected" value={money(totals.paid)} icon={<IndianRupee className="h-5 w-5" />} accent="green" />
        <StatCard label="Outstanding balance" value={money(totals.due)} icon={<IndianRupee className="h-5 w-5" />} accent="amber" />
      </div>

      <div className="mb-4 flex flex-wrap items-center gap-2">
        {(['invoices', 'payments', 'refunds'] as Tab[]).map((t) => (
          <button
            key={t}
            onClick={() => setTab(t)}
            className={clsx(
              'rounded-lg border px-3.5 py-1.5 text-xs font-medium transition',
              tab === t ? 'border-b9-gold bg-b9-gold/10 text-b9-gold' : 'border-b9-border bg-b9-surface text-b9-muted hover:text-b9-ivory',
            )}
          >
            {t === 'invoices' ? 'Invoices' : t === 'payments' ? "Today's payments" : 'Refunds'}
          </button>
        ))}
        {pendingPayments.length > 0 && (
          <span className="rounded-full border border-b9-warning/40 bg-b9-warning/10 px-2.5 py-1 text-[11px] text-b9-warning">
            {pendingPayments.length} payment{pendingPayments.length > 1 ? 's' : ''} pending verification
          </span>
        )}
      </div>

      {tab === 'invoices' && (
        <>
          <div className="mb-4 flex flex-wrap gap-2">
            <div className="relative min-w-[220px] flex-1">
              <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-b9-muted" />
              <input className="b9-input pl-9" placeholder="Search invoice number or guest…" value={q} onChange={(e) => setQ(e.target.value)} />
            </div>
            <select className="b9-input w-auto" value={statusFilter} onChange={(e) => setStatusFilter(e.target.value)}>
              <option value="">All statuses</option>
              {['DRAFT', 'FINALIZED', 'PARTIAL', 'PAID', 'CANCELLED'].map((s) => (
                <option key={s} value={s}>{smartLabel(s)}</option>
              ))}
            </select>
          </div>

          {isLoading ? (
            <PageLoader />
          ) : (
            <Card>
              {invoices.length === 0 ? (
                <EmptyState title="No invoices yet" hint="Generate an invoice from a ready or billing-requested order." icon={<ReceiptText className="h-6 w-6" />} />
              ) : (
                <div className="overflow-x-auto">
                  <table className="b9-table">
                    <thead>
                      <tr>
                        <th>Invoice</th>
                        <th>Guest</th>
                        <th>Date</th>
                        <th>Total</th>
                        <th>Balance</th>
                        <th>Status</th>
                        <th />
                      </tr>
                    </thead>
                    <tbody>
                      {invoices.map((inv) => (
                        <tr key={inv.id} className="cursor-pointer" onClick={() => setInvoice(inv)}>
                          <td className="font-medium text-b9-ivory">{inv.invoiceNumber}</td>
                          <td className="text-xs text-b9-muted">{inv.customerName ?? 'Walk-in'}</td>
                          <td className="text-xs text-b9-muted">{fmtDateTime(inv.createdAt)}</td>
                          <td className="font-medium text-b9-gold">{money(inv.totalAmount)}</td>
                          <td className="text-xs">{Number(inv.balanceDue) > 0 ? <span className="text-b9-error">{money(inv.balanceDue)}</span> : '—'}</td>
                          <td><Badge status={inv.status} /></td>
                          <td><Eye className="h-4 w-4 text-b9-muted" /></td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </Card>
          )}
        </>
      )}

      {tab === 'payments' && (
        <Card>
          {payments.length === 0 ? (
            <EmptyState title="No payments recorded today" />
          ) : (
            <div className="overflow-x-auto">
              <table className="b9-table">
                <thead>
                  <tr>
                    <th>Reference</th>
                    <th>Mode</th>
                    <th>Amount</th>
                    <th>Status</th>
                    <th>Paid at</th>
                    <th />
                  </tr>
                </thead>
                <tbody>
                  {payments.map((p) => (
                    <tr key={p.id}>
                      <td className="font-medium text-b9-ivory">{p.paymentReference}</td>
                      <td className="text-xs text-b9-muted">{smartLabel(p.paymentMode)}</td>
                      <td className="font-medium text-b9-gold">{money(p.amount)}</td>
                      <td><Badge status={p.status} /></td>
                      <td className="text-xs text-b9-muted">{fmtDateTime(p.paidAt)}</td>
                      <td>
                        {canRefund && p.status === 'SUCCESS' && (
                          <Button variant="ghost" size="sm" onClick={() => setRefundFor(p)}>Refund</Button>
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

      {tab === 'refunds' && (
        <Card>
          {refunds.length === 0 ? (
            <EmptyState title="No refunds" />
          ) : (
            <div className="overflow-x-auto">
              <table className="b9-table">
                <thead>
                  <tr>
                    <th>Reference</th>
                    <th>Amount</th>
                    <th>Reason</th>
                    <th>Status</th>
                    <th>Created</th>
                    <th />
                  </tr>
                </thead>
                <tbody>
                  {refunds.map((r) => (
                    <tr key={r.id}>
                      <td className="font-medium text-b9-ivory">{r.refundReference}</td>
                      <td className="text-b9-gold">{money(r.amount)}</td>
                      <td className="max-w-[200px] truncate text-xs text-b9-muted">{r.reason}</td>
                      <td><Badge status={r.status} /></td>
                      <td className="text-xs text-b9-muted">{fmtDateTime(r.createdAt)}</td>
                      <td>
                        {canRefund && r.status === 'PENDING' && (
                          <div className="flex gap-1">
                            <Button size="sm" variant="success" onClick={() => apiPost(`/refunds/${r.id}/process?decision=approved`).then(() => queryClient.invalidateQueries({ queryKey: ['refunds'] })).catch((e) => toastError('Failed', getErrorMessage(e)))}>
                              Approve
                            </Button>
                            <Button size="sm" variant="danger" onClick={() => apiPost(`/refunds/${r.id}/process?decision=rejected`).then(() => queryClient.invalidateQueries({ queryKey: ['refunds'] })).catch((e) => toastError('Failed', getErrorMessage(e)))}>
                              Reject
                            </Button>
                          </div>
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

      {/* Invoice detail modal */}
      <Modal
        open={!!invoice}
        onClose={() => setInvoice(null)}
        title={invoice ? `Invoice ${invoice.invoiceNumber}` : ''}
        size="xl"
        footer={
          invoice && (
            <>
              {canBill && <Button variant="ghost" size="sm" icon={<Printer className="h-3.5 w-3.5" />} onClick={() => window.print()}>Print</Button>}
              {canBill && invoiceDetail?.items && invoiceDetail.items.length > 1 && (
                <Button variant="secondary" size="sm" icon={<Split className="h-3.5 w-3.5" />} onClick={() => setSplitFor(invoice)}>
                  Split bill
                </Button>
              )}
              {canPay && Number(invoice.balanceDue) > 0 && (
                <Button size="sm" icon={<CreditCard className="h-3.5 w-3.5" />} onClick={() => setPayFor(invoice)}>
                  Collect payment
                </Button>
              )}
            </>
          )
        }
      >
        {invoice && (
          <div className="b9-print-area space-y-4">
            <div className="flex flex-wrap items-start justify-between gap-3 border-b border-b9-border pb-3">
              <div>
                <p className="font-display text-xl font-semibold text-b9-ivory">THE B9 LOUNGE</p>
                <p className="text-[11px] text-b9-muted">Koregaon Park, Pune · GSTIN 27ABCDE1234F1Z5</p>
              </div>
              <div className="text-right text-xs">
                <p className="font-semibold text-b9-ivory">{invoice.invoiceNumber}</p>
                <p className="text-b9-muted">{fmtDateTime(invoice.createdAt)}</p>
                <Badge status={invoice.status} className="mt-1" />
              </div>
            </div>

            <div className="space-y-1.5">
              {(invoiceDetail?.items ?? []).length === 0 && <p className="text-xs text-b9-muted">Item detail not available.</p>}
              {(invoiceDetail?.items ?? []).map((it) => (
                <div key={it.id} className="flex items-center justify-between text-xs">
                  <span className="text-b9-ivory">
                    {it.quantity}× {it.itemName}
                    {it.variantName && <span className="text-b9-muted"> ({it.variantName})</span>}
                  </span>
                  <span className="text-b9-muted">{money(it.lineTotal)}</span>
                </div>
              ))}
            </div>

            <div className="space-y-1 rounded-xl border border-b9-border bg-b9-bg/50 p-3 text-xs">
              <Row label="Subtotal" value={money(invoice.subtotal)} />
              {Number(invoice.discountTotal) > 0 && <Row label="Discount" value={`− ${money(invoice.discountTotal)}`} />}
              <Row label="Taxable amount" value={money(invoice.taxableAmount)} />
              <Row label="CGST" value={money(invoice.cgstTotal)} />
              <Row label="SGST" value={money(invoice.sgstTotal)} />
              {Number(invoice.serviceCharge) > 0 && <Row label="Service charge" value={money(invoice.serviceCharge)} />}
              <Row label="Round off" value={money(invoice.roundOff)} />
              <div className="flex justify-between border-t border-b9-border pt-1.5 text-base font-semibold">
                <span className="text-b9-ivory">Total</span>
                <span className="text-b9-gold">{money(invoice.totalAmount)}</span>
              </div>
              <Row label="Paid" value={money(invoice.paidAmount)} />
              <Row label="Balance due" value={money(invoice.balanceDue)} />
            </div>

            {(invoiceDetail?.payments ?? []).length > 0 && (
              <div>
                <p className="b9-eyebrow mb-2">Payment history</p>
                <div className="space-y-1.5">
                  {invoiceDetail!.payments!.map((p) => (
                    <div key={p.id} className="flex items-center justify-between rounded-lg border border-b9-border bg-b9-bg/40 px-3 py-2 text-xs">
                      <span className="text-b9-muted">{smartLabel(p.paymentMode)} · {fmtDateTime(p.paidAt)}</span>
                      <span className="font-medium text-b9-gold">{money(p.amount)}</span>
                    </div>
                  ))}
                </div>
              </div>
            )}

            {canDiscount && invoiceDetail && (
              <div>
                <p className="b9-eyebrow mb-2">Apply discount</p>
                <div className="flex flex-wrap gap-2">
                  {discounts.filter((d) => d.isActive).map((d) => (
                    <button
                      key={d.id}
                      onClick={() => applyCode.mutate({ orderId: invoice.orderId, code: d.code })}
                      className="rounded-lg border border-b9-border px-2.5 py-1 text-[11px] text-b9-muted hover:border-b9-gold/50 hover:text-b9-gold"
                    >
                      {d.code} · {d.discountType === 'PERCENTAGE' ? `${d.value}%` : money(d.value)}
                    </button>
                  ))}
                </div>
              </div>
            )}
          </div>
        )}
      </Modal>

      {/* Payment modal */}
      {payFor && (
        <PaymentModal
          invoice={payFor}
          modes={PAYMENT_MODES}
          busy={settle.isPending}
          onClose={() => setPayFor(null)}
          onPay={(amount, mode, notes) => settle.mutate({ invoiceId: payFor.id, amount, mode, notes })}
        />
      )}

      {/* Split modal */}
      {splitFor && invoiceDetail?.items && (
        <SplitModal
          invoice={splitFor}
          items={invoiceDetail.items}
          onClose={() => setSplitFor(null)}
          onSplit={(type, guestCount, itemIds) =>
            apiPost(`/invoices/${splitFor.id}/split`, {
              splitType: type,
              guestCount: type === 'GUEST' ? guestCount : undefined,
              invoiceItemIds: type === 'ITEM' ? itemIds : undefined,
            })
              .then(() => {
                success('Invoice split');
                setSplitFor(null);
                setInvoice(null);
                queryClient.invalidateQueries({ queryKey: ['invoices'] });
              })
              .catch((e) => toastError('Split failed', getErrorMessage(e)))
          }
        />
      )}

      {/* Refund modal */}
      {refundFor && (
        <RefundModal
          payment={refundFor}
          busy={false}
          onClose={() => setRefundFor(null)}
          onSubmit={(amount, reason) => {
            apiPost('/refunds', { paymentId: refundFor.id, amount, reason })
              .then(() => {
                success('Refund requested');
                setRefundFor(null);
                queryClient.invalidateQueries({ queryKey: ['refunds'] });
                setTab('refunds');
              })
              .catch((e) => toastError('Refund failed', getErrorMessage(e)));
          }}
        />
      )}

      {/* Pending billing orders */}
      <Modal open={!!pendingBill} onClose={() => setPendingBill(null)} title="Generate invoice" size="lg">
        {(pendingBill ?? []).length === 0 ? (
          <p className="py-8 text-center text-sm text-b9-muted">No orders are ready for billing right now.</p>
        ) : (
          <div className="space-y-2">
            {(pendingBill ?? []).map((o) => (
              <div key={o.id} className="flex items-center justify-between rounded-lg border border-b9-border bg-b9-bg/50 px-3 py-2.5">
                <div>
                  <p className="text-sm font-medium text-b9-ivory">{o.orderNumber}</p>
                  <p className="text-[11px] text-b9-muted">
                    {o.tableNumber ? `Table ${o.tableNumber} · ` : ''}
                    {o.items.length} items · <Badge status={o.status} />
                  </p>
                </div>
                <div className="flex items-center gap-3">
                  <span className="font-semibold text-b9-gold">{money(o.totalAmount)}</span>
                  <Button size="sm" loading={generateBill.isPending} onClick={() => generateBill.mutate(o.id)}>
                    Generate
                  </Button>
                </div>
              </div>
            ))}
          </div>
        )}
      </Modal>
    </>
  );
}

function Row({ label, value }: { label: string; value: string }) {
  return (
    <div className="flex justify-between text-b9-muted">
      <span>{label}</span>
      <span className="text-b9-ivory">{value}</span>
    </div>
  );
}

function PaymentModal({
  invoice,
  modes,
  busy,
  onClose,
  onPay,
}: {
  invoice: Invoice;
  modes: { id: string; label: string; icon: JSX.Element }[];
  busy: boolean;
  onClose: () => void;
  onPay: (amount: number, mode: string, notes?: string) => void;
}) {
  const [amount, setAmount] = useState<number>(Number(invoice.balanceDue));
  const [mode, setMode] = useState('CASH');
  const [notes, setNotes] = useState('');
  return (
    <Modal
      open
      onClose={onClose}
      title={`Collect payment · ${invoice.invoiceNumber}`}
      size="sm"
      footer={
        <>
          <Button variant="ghost" size="sm" onClick={onClose}>Cancel</Button>
          <Button size="sm" loading={busy} disabled={amount <= 0} onClick={() => onPay(amount, mode, notes.trim() || undefined)}>
            Record {money(amount)}
          </Button>
        </>
      }
    >
      <div className="space-y-4">
        <div className="flex items-center justify-between rounded-xl border border-b9-border bg-b9-bg/50 px-4 py-3">
          <span className="text-xs text-b9-muted">Balance due</span>
          <span className="text-lg font-semibold text-b9-gold">{money(invoice.balanceDue)}</span>
        </div>
        <Input label="Amount" type="number" min={1} max={Number(invoice.balanceDue)} value={amount} onChange={(e) => setAmount(Number(e.target.value))} />
        <div>
          <label className="b9-label">Payment mode</label>
          <div className="grid grid-cols-2 gap-2">
            {modes.map((m) => (
              <button
                key={m.id}
                onClick={() => setMode(m.id)}
                className={clsx(
                  'flex items-center gap-2 rounded-lg border px-3 py-2.5 text-xs font-medium transition',
                  mode === m.id ? 'border-b9-gold bg-b9-gold/10 text-b9-gold' : 'border-b9-border text-b9-muted hover:text-b9-ivory',
                )}
              >
                {m.icon} {m.label}
              </button>
            ))}
          </div>
        </div>
        <Textarea label="Reference notes" placeholder="Txn ID, last 4 digits…" value={notes} onChange={(e) => setNotes(e.target.value)} />
      </div>
    </Modal>
  );
}

function SplitModal({
  invoice,
  items,
  onClose,
  onSplit,
}: {
  invoice: Invoice;
  items: NonNullable<Invoice['items']>;
  onClose: () => void;
  onSplit: (type: string, guestCount: number, itemIds: number[]) => void;
}) {
  const [type, setType] = useState<'GUEST' | 'ITEM'>('GUEST');
  const [guests, setGuests] = useState(2);
  const [itemIds, setItemIds] = useState<number[]>([]);
  const canSplit = type === 'GUEST' ? guests >= 2 : itemIds.length > 0 && itemIds.length < items.length;
  return (
    <Modal
      open
      onClose={onClose}
      title={`Split bill · ${invoice.invoiceNumber}`}
      size="md"
      footer={
        <>
          <Button variant="ghost" size="sm" onClick={onClose}>Cancel</Button>
          <Button size="sm" disabled={!canSplit} onClick={() => onSplit(type, guests, itemIds)}>Split into bills</Button>
        </>
      }
    >
      <p className="mb-3 text-xs text-b9-muted">Split {invoice.invoiceNumber} ({items.length} items, {money(invoice.totalAmount)}) equally between guests or move selected items onto a new bill.</p>
      <div className="mb-3 grid grid-cols-2 gap-2">
        {[
          { id: 'GUEST' as const, label: 'Split between guests' },
          { id: 'ITEM' as const, label: 'Split by item' },
        ].map((opt) => (
          <button
            key={opt.id}
            onClick={() => setType(opt.id)}
            className={clsx(
              'rounded-lg border px-3 py-2.5 text-left text-sm transition',
              type === opt.id ? 'border-b9-gold bg-b9-gold/10 text-b9-ivory' : 'border-b9-border text-b9-muted hover:border-b9-gold/40',
            )}
          >
            {opt.label}
          </button>
        ))}
      </div>
      {type === 'GUEST' ? (
        <Input label="Number of guests" type="number" min={2} max={20} value={guests} onChange={(e) => setGuests(Math.max(2, Math.min(20, Number(e.target.value))))} />
      ) : (
        <div className="space-y-1.5">
          <label className="b9-label">Move these items to the second bill</label>
          {items.map((it) => (
            <label key={it.id} className="flex cursor-pointer items-center justify-between rounded-lg border border-b9-border px-3 py-2 text-xs">
              <span className="flex items-center gap-2 text-b9-ivory">
                <input
                  type="checkbox"
                  className="accent-b9-gold"
                  checked={itemIds.includes(it.id)}
                  onChange={(e) => setItemIds((prev) => (e.target.checked ? [...prev, it.id] : prev.filter((x) => x !== it.id)))}
                />
                {it.quantity}× {it.itemName}
              </span>
              <span className="text-b9-muted">{money(it.lineTotal)}</span>
            </label>
          ))}
          <p className="text-[11px] text-b9-muted">At least one item must stay on the original bill.</p>
        </div>
      )}
    </Modal>
  );
}

function RefundModal({
  payment,
  busy,
  onClose,
  onSubmit,
}: {
  payment: PaymentRecord;
  busy: boolean;
  onClose: () => void;
  onSubmit: (amount: number, reason: string) => void;
}) {
  const [amount, setAmount] = useState(Number(payment.amount));
  const [reason, setReason] = useState('');
  return (
    <Modal
      open
      onClose={onClose}
      title={`Refund · ${payment.paymentReference}`}
      size="sm"
      footer={
        <>
          <Button variant="ghost" size="sm" onClick={onClose}>Cancel</Button>
          <Button variant="danger" size="sm" loading={busy} disabled={!reason.trim() || amount <= 0} onClick={() => onSubmit(amount, reason.trim())}>
            Request refund
          </Button>
        </>
      }
    >
      <div className="space-y-3">
        <Input label="Refund amount" type="number" min={1} max={Number(payment.amount)} value={amount} onChange={(e) => setAmount(Number(e.target.value))} />
        <Textarea label="Reason" placeholder="Why is a refund being issued?" value={reason} onChange={(e) => setReason(e.target.value)} />
        <p className="text-[11px] text-b9-muted">Refunds are approved by a manager before processing.</p>
      </div>
    </Modal>
  );
}
