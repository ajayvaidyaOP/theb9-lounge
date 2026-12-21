import { useMemo, useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { clsx } from 'clsx';
import {
  Wallet, Plus, RefreshCw, ArrowDownCircle, ArrowUpCircle, Lock, Unlock, CheckCircle2, ReceiptText, X,
} from 'lucide-react';
import { apiGet, apiPost, getErrorMessage } from '@/lib/api';
import { useAuthStore } from '@/stores/authStore';
import { useUiStore } from '@/stores/uiStore';
import { PageHeader } from '@/components/AppLayout';
import { Badge, Button, Card, EmptyState, Input, Modal, PageLoader, Select, StatCard, Textarea } from '@/components/ui';
import { fmtDate, fmtDateTime, money, smartLabel, todayISO } from '@/lib/format';

interface CashRegister {
  id: number;
  registerCode: string;
  registerDate: string;
  openingBalance: number;
  cashSales: number;
  cashRefunds: number;
  cashAdditions: number;
  cashWithdrawals: number;
  cashExpenses: number;
  expectedClosing: number;
  actualClosing?: number;
  difference?: number;
  status: string;
  approvalStatus: string;
  notes?: string;
  openedAt?: string;
  closedAt?: string;
}

interface CashTransaction {
  id: number;
  cashRegisterId: number;
  transactionType: string;
  amount: number;
  reason?: string;
  createdAt: string;
}

interface Expense {
  id: number;
  expenseNumber: string;
  category: string;
  description: string;
  amount: number;
  paymentMode: string;
  expenseDate: string;
  status?: string;
}

export function CashRegisterPage() {
  const queryClient = useQueryClient();
  const { hasPermission } = useAuthStore();
  const { success, error: toastError } = useUiStore();
  const [showOpen, setShowOpen] = useState(false);
  const [showMove, setShowMove] = useState(false);
  const [showClose, setShowClose] = useState(false);
  const [showExpense, setShowExpense] = useState(false);

  const canRegister = hasPermission('CASH_REGISTER_MANAGE');
  const canExpense = hasPermission('EXPENSE_MANAGE');
  const canApprove = hasPermission('SETTINGS_MANAGE') || hasPermission('REPORT_VIEW');

  const { data: current, isLoading } = useQuery<{
    open: boolean;
    register?: CashRegister;
    transactions?: CashTransaction[];
    expenses?: Expense[];
  }>({
    queryKey: ['cash-register-current'],
    queryFn: () => apiGet('/cash-register/current'),
  });

  const { data: history = [] } = useQuery<CashRegister[]>({
    queryKey: ['cash-register-history'],
    queryFn: () => apiGet<CashRegister[]>('/cash-register/history').catch(() => [] as CashRegister[]),
  });

  const { data: expenses = [] } = useQuery<Expense[]>({
    queryKey: ['expenses'],
    queryFn: () => apiGet<Expense[]>('/expenses').catch(() => [] as Expense[]),
  });

  const openRegister = useMutation({
    mutationFn: (body: { openingBalance: number; notes?: string }) => apiPost('/cash-register/open', body),
    onSuccess: () => {
      success('Cash register opened');
      setShowOpen(false);
      queryClient.invalidateQueries({ queryKey: ['cash-register-current'] });
      queryClient.invalidateQueries({ queryKey: ['cash-register-history'] });
    },
    onError: (err) => toastError('Open failed', getErrorMessage(err)),
  });

  const move = useMutation({
    mutationFn: ({ id, type, amount, reason }: { id: number; type: string; amount: number; reason: string }) =>
      apiPost(`/cash-register/${id}/cash-movement`, { type, amount, reason }),
    onSuccess: () => {
      success('Cash movement recorded');
      setShowMove(false);
      queryClient.invalidateQueries({ queryKey: ['cash-register-current'] });
    },
    onError: (err) => toastError('Movement failed', getErrorMessage(err)),
  });

  const close = useMutation({
    mutationFn: ({ id, actualClosing, notes }: { id: number; actualClosing: number; notes?: string }) =>
      apiPost(`/cash-register/${id}/close`, { actualClosing, notes }),
    onSuccess: () => {
      success('Register closed');
      setShowClose(false);
      queryClient.invalidateQueries({ queryKey: ['cash-register-current'] });
      queryClient.invalidateQueries({ queryKey: ['cash-register-history'] });
    },
    onError: (err) => toastError('Close failed', getErrorMessage(err)),
  });

  const approve = useMutation({
    mutationFn: (id: number) => apiPost(`/cash-register/${id}/approve`),
    onSuccess: () => {
      success('Register approved');
      queryClient.invalidateQueries({ queryKey: ['cash-register-current'] });
      queryClient.invalidateQueries({ queryKey: ['cash-register-history'] });
    },
    onError: (err) => toastError('Approve failed', getErrorMessage(err)),
  });

  const addExpense = useMutation({
    mutationFn: (body: Record<string, unknown>) => apiPost('/expenses', body),
    onSuccess: () => {
      success('Expense recorded');
      setShowExpense(false);
      queryClient.invalidateQueries({ queryKey: ['expenses'] });
      queryClient.invalidateQueries({ queryKey: ['cash-register-current'] });
    },
    onError: (err) => toastError('Expense failed', getErrorMessage(err)),
  });

  const reg = current?.register;
  const totalExpenses = useMemo(() => expenses.reduce((s, e) => s + Number(e.amount), 0), [expenses]);

  if (isLoading) return <PageLoader />;

  return (
    <>
      <PageHeader
        eyebrow="Finance"
        title="Cash Register & Expenses"
        subtitle="Open/close the till, record cash movements and track daily expenses"
        actions={
          <>
            <Button variant="ghost" size="sm" icon={<RefreshCw className="h-4 w-4" />} onClick={() => queryClient.invalidateQueries({ queryKey: ['cash-register-current'] })}>
              Refresh
            </Button>
            {canExpense && (
              <Button variant="secondary" size="sm" icon={<Plus className="h-4 w-4" />} onClick={() => setShowExpense(true)}>
                Record expense
              </Button>
            )}
            {canRegister && current?.open && (
              <>
                <Button variant="secondary" size="sm" onClick={() => setShowMove(true)}>Cash movement</Button>
                <Button size="sm" icon={<Lock className="h-4 w-4" />} onClick={() => setShowClose(true)}>Close register</Button>
              </>
            )}
            {canRegister && !current?.open && (
              <Button size="sm" icon={<Unlock className="h-4 w-4" />} onClick={() => setShowOpen(true)}>
                Open register
              </Button>
            )}
          </>
        }
      />

      {current?.open && reg ? (
        <>
          <div className="mb-4 grid gap-3 sm:grid-cols-2 xl:grid-cols-4">
            <StatCard label="Expected in till" value={money(reg.expectedClosing)} sub={reg.registerCode} icon={<Wallet className="h-5 w-5" />} accent="gold" />
            <StatCard label="Cash sales" value={money(reg.cashSales)} sub={`Refunds ${money(reg.cashRefunds)}`} icon={<ArrowDownCircle className="h-5 w-5" />} accent="green" />
            <StatCard label="Cash in / out" value={money(Number(reg.cashAdditions) - Number(reg.cashWithdrawals))} sub={`+${money(reg.cashAdditions)} / −${money(reg.cashWithdrawals)}`} icon={<ArrowUpCircle className="h-5 w-5" />} accent="blue" />
            <StatCard label="Cash expenses" value={money(reg.cashExpenses)} sub={`Opening ${money(reg.openingBalance)}`} icon={<ReceiptText className="h-5 w-5" />} accent="amber" />
          </div>

          <div className="grid gap-4 lg:grid-cols-2">
            <Card title={`Cash movements · ${reg.registerCode}`}>
              {(current.transactions ?? []).length === 0 ? (
                <EmptyState title="No cash movements yet" />
              ) : (
                <div className="max-h-72 overflow-y-auto">
                  <table className="b9-table">
                    <thead>
                      <tr>
                        <th>Type</th>
                        <th>Amount</th>
                        <th>Reason</th>
                        <th>Time</th>
                      </tr>
                    </thead>
                    <tbody>
                      {(current.transactions ?? []).map((t) => (
                        <tr key={t.id}>
                          <td><Badge status={t.transactionType} /></td>
                          <td className="text-sm text-b9-gold">{money(t.amount)}</td>
                          <td className="max-w-[180px] truncate text-xs text-b9-muted">{t.reason ?? '—'}</td>
                          <td className="text-xs text-b9-muted">{fmtDateTime(t.createdAt)}</td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </Card>

            <Card title="Expenses logged today">
              {(current.expenses ?? []).length === 0 ? (
                <EmptyState title="No expenses against this register" />
              ) : (
                <div className="max-h-72 overflow-y-auto">
                  <table className="b9-table">
                    <thead>
                      <tr>
                        <th>Category</th>
                        <th>Description</th>
                        <th>Amount</th>
                      </tr>
                    </thead>
                    <tbody>
                      {(current.expenses ?? []).map((e) => (
                        <tr key={e.id}>
                          <td className="text-xs text-b9-ivory">{smartLabel(e.category)}</td>
                          <td className="max-w-[200px] truncate text-xs text-b9-muted">{e.description}</td>
                          <td className="text-sm text-b9-gold">{money(e.amount)}</td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </Card>
          </div>
        </>
      ) : (
        <Card className="mb-4">
          <EmptyState
            title="No cash register is open"
            hint="Open a register with the starting float to begin recording cash sales for today."
          />
        </Card>
      )}

      <div className="mt-4 grid gap-4 lg:grid-cols-2">
        <Card title="Register history">
          {history.length === 0 ? (
            <EmptyState title="No past registers" />
          ) : (
            <div className="max-h-96 overflow-y-auto">
              <table className="b9-table">
                <thead>
                  <tr>
                    <th>Date</th>
                    <th>Expected</th>
                    <th>Actual</th>
                    <th>Diff</th>
                    <th>Status</th>
                    <th />
                  </tr>
                </thead>
                <tbody>
                  {history.map((h) => {
                    const diff = Number(h.difference ?? 0);
                    return (
                      <tr key={h.id}>
                        <td className="text-xs text-b9-ivory">
                          {fmtDate(h.registerDate)}
                          <span className="ml-1 text-[10px] text-b9-muted">{h.registerCode}</span>
                        </td>
                        <td className="text-xs">{money(h.expectedClosing)}</td>
                        <td className="text-xs">{h.actualClosing != null ? money(h.actualClosing) : '—'}</td>
                        <td className={clsx('text-xs font-medium', diff === 0 ? 'text-b9-muted' : diff > 0 ? 'text-b9-success' : 'text-b9-error')}>
                          {h.actualClosing != null ? money(diff) : '—'}
                        </td>
                        <td>
                          <div className="flex gap-1">
                            <Badge status={h.status} />
                            {h.approvalStatus && <Badge status={h.approvalStatus} />}
                          </div>
                        </td>
                        <td>
                          {canApprove && h.status === 'CLOSED' && h.approvalStatus !== 'APPROVED' && (
                            <Button size="sm" variant="secondary" icon={<CheckCircle2 className="h-3 w-3" />} loading={approve.isPending} onClick={() => approve.mutate(h.id)}>
                              Approve
                            </Button>
                          )}
                        </td>
                      </tr>
                    );
                  })}
                </tbody>
              </table>
            </div>
          )}
        </Card>

        <Card title={`Expenses · ${money(totalExpenses)} this month`}>
          {expenses.length === 0 ? (
            <EmptyState title="No expenses recorded this month" />
          ) : (
            <div className="max-h-96 overflow-y-auto">
              <table className="b9-table">
                <thead>
                  <tr>
                    <th>Date</th>
                    <th>Category</th>
                    <th>Description</th>
                    <th>Mode</th>
                    <th>Amount</th>
                  </tr>
                </thead>
                <tbody>
                  {expenses.map((e) => (
                    <tr key={e.id}>
                      <td className="text-xs text-b9-muted">{fmtDate(e.expenseDate)}</td>
                      <td className="text-xs text-b9-ivory">{smartLabel(e.category)}</td>
                      <td className="max-w-[160px] truncate text-xs text-b9-muted">{e.description}</td>
                      <td className="text-xs text-b9-muted">{smartLabel(e.paymentMode)}</td>
                      <td className="text-sm text-b9-gold">{money(e.amount)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </Card>
      </div>

      {/* Open register */}
      {showOpen && (
        <OpenRegisterModal
          busy={openRegister.isPending}
          onClose={() => setShowOpen(false)}
          onOpen={(openingBalance, notes) => openRegister.mutate({ openingBalance, notes })}
        />
      )}

      {/* Cash movement */}
      {showMove && reg && (
        <CashMovementModal
          busy={move.isPending}
          onClose={() => setShowMove(false)}
          onSave={(type, amount, reason) => move.mutate({ id: reg.id, type, amount, reason })}
        />
      )}

      {/* Close register */}
      {showClose && reg && (
        <CloseRegisterModal
          expected={Number(reg.expectedClosing)}
          busy={close.isPending}
          onClose={() => setShowClose(false)}
          onCloseRegister={(actualClosing, notes) => close.mutate({ id: reg.id, actualClosing, notes })}
        />
      )}

      {/* Expense */}
      {showExpense && (
        <ExpenseModal
          busy={addExpense.isPending}
          registerId={reg?.id}
          onClose={() => setShowExpense(false)}
          onSave={(body) => addExpense.mutate(body)}
        />
      )}
    </>
  );
}

function OpenRegisterModal({ busy, onClose, onOpen }: { busy: boolean; onClose: () => void; onOpen: (openingBalance: number, notes?: string) => void }) {
  const [opening, setOpening] = useState(5000);
  const [notes, setNotes] = useState('');
  return (
    <Modal
      open
      onClose={onClose}
      title="Open cash register"
      size="sm"
      footer={
        <>
          <Button variant="ghost" size="sm" onClick={onClose}>Cancel</Button>
          <Button size="sm" loading={busy} onClick={() => onOpen(opening, notes.trim() || undefined)}>Open register</Button>
        </>
      }
    >
      <div className="space-y-3">
        <Input label="Opening float (₹)" type="number" min={0} step="0.01" value={opening} onChange={(e) => setOpening(Number(e.target.value))} />
        <Textarea label="Notes (optional)" value={notes} onChange={(e) => setNotes(e.target.value)} />
      </div>
    </Modal>
  );
}

function CashMovementModal({ busy, onClose, onSave }: { busy: boolean; onClose: () => void; onSave: (type: string, amount: number, reason: string) => void }) {
  const [type, setType] = useState('CASH_IN');
  const [amount, setAmount] = useState(500);
  const [reason, setReason] = useState('');
  return (
    <Modal
      open
      onClose={onClose}
      title="Cash movement"
      size="sm"
      footer={
        <>
          <Button variant="ghost" size="sm" onClick={onClose}>Cancel</Button>
          <Button size="sm" loading={busy} disabled={amount <= 0 || !reason.trim()} onClick={() => onSave(type, amount, reason.trim())}>Record movement</Button>
        </>
      }
    >
      <div className="space-y-3">
        <div className="grid grid-cols-2 gap-2">
          {[
            { id: 'IN', label: 'Cash in (+)' },
            { id: 'OUT', label: 'Cash out (−)' },
          ].map((t) => (
            <button
              key={t.id}
              onClick={() => setType(t.id)}
              className={clsx(
                'rounded-lg border px-3 py-2 text-xs font-medium transition',
                type === t.id ? 'border-b9-gold bg-b9-gold/10 text-b9-gold' : 'border-b9-border text-b9-muted',
              )}
            >
              {t.label}
            </button>
          ))}
        </div>
        <Input label="Amount (₹)" type="number" min={1} step="0.01" value={amount} onChange={(e) => setAmount(Number(e.target.value))} />
        <Textarea label="Reason" placeholder="e.g. Change float top-up" value={reason} onChange={(e) => setReason(e.target.value)} />
      </div>
    </Modal>
  );
}

function CloseRegisterModal({ expected, busy, onClose, onCloseRegister }: { expected: number; busy: boolean; onClose: () => void; onCloseRegister: (actual: number, notes?: string) => void }) {
  const [actual, setActual] = useState(expected);
  const [notes, setNotes] = useState('');
  const diff = Math.round((actual - expected) * 100) / 100;
  return (
    <Modal
      open
      onClose={onClose}
      title="Close cash register"
      size="sm"
      footer={
        <>
          <Button variant="ghost" size="sm" onClick={onClose}>Cancel</Button>
          <Button size="sm" loading={busy} onClick={() => onCloseRegister(actual, notes.trim() || undefined)}>Close register</Button>
        </>
      }
    >
      <div className="space-y-3">
        <div className="flex justify-between rounded-lg border border-b9-border bg-b9-bg/50 px-3 py-2.5 text-sm">
          <span className="text-b9-muted">Expected closing</span>
          <span className="font-semibold text-b9-ivory">{money(expected)}</span>
        </div>
        <Input label="Actual cash counted (₹)" type="number" min={0} step="0.01" value={actual} onChange={(e) => setActual(Number(e.target.value))} />
        <div className={clsx('flex justify-between rounded-lg border px-3 py-2.5 text-sm', diff === 0 ? 'border-b9-border text-b9-muted' : diff > 0 ? 'border-b9-success/40 bg-b9-success/10 text-b9-success' : 'border-b9-error/40 bg-b9-error/10 text-b9-error')}>
          <span>Variance</span>
          <span className="font-semibold">{money(diff)}</span>
        </div>
        <Textarea label="Notes" value={notes} onChange={(e) => setNotes(e.target.value)} />
      </div>
    </Modal>
  );
}

function ExpenseModal({ busy, registerId, onClose, onSave }: { busy: boolean; registerId?: number; onClose: () => void; onSave: (body: Record<string, unknown>) => void }) {
  const [form, setForm] = useState({ category: 'SUPPLIES', description: '', amount: 0, paymentMode: 'CASH', expenseDate: todayISO() });
  return (
    <Modal
      open
      onClose={onClose}
      title="Record expense"
      size="sm"
      footer={
        <>
          <Button variant="ghost" size="sm" onClick={onClose}>Cancel</Button>
          <Button size="sm" loading={busy} disabled={!form.description.trim() || form.amount <= 0} onClick={() => onSave({ ...form, amount: Number(form.amount), registerId })}>
            Record expense
          </Button>
        </>
      }
    >
      <div className="space-y-3">
        <Select label="Category" value={form.category} onChange={(e) => setForm({ ...form, category: e.target.value })}>
          {['SUPPLIES', 'GROCERIES', 'UTILITIES', 'RENT', 'SALARIES', 'MAINTENANCE', 'MARKETING', 'MISCELLANEOUS'].map((c) => (
            <option key={c} value={c}>{smartLabel(c)}</option>
          ))}
        </Select>
        <Input label="Description" value={form.description} onChange={(e) => setForm({ ...form, description: e.target.value })} />
        <Input label="Amount (₹)" type="number" min={1} step="0.01" value={form.amount} onChange={(e) => setForm({ ...form, amount: Number(e.target.value) })} />
        <div className="grid grid-cols-2 gap-2">
          <Select label="Payment mode" value={form.paymentMode} onChange={(e) => setForm({ ...form, paymentMode: e.target.value })}>
            {['CASH', 'UPI', 'CARD', 'BANK_TRANSFER'].map((m) => <option key={m} value={m}>{smartLabel(m)}</option>)}
          </Select>
          <Input label="Date" type="date" value={form.expenseDate} onChange={(e) => setForm({ ...form, expenseDate: e.target.value })} />
        </div>
      </div>
    </Modal>
  );
}
