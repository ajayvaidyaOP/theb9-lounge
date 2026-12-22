import { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { clsx } from 'clsx';
import { BarChart3, Download, FileSpreadsheet, FileText, RefreshCw, CalendarRange } from 'lucide-react';
import { apiGet, downloadFile, getErrorMessage } from '@/lib/api';
import { useUiStore } from '@/stores/uiStore';
import { PageHeader } from '@/components/AppLayout';
import { Button, Card, EmptyState, PageLoader } from '@/components/ui';
import { dateISO, todayISO } from '@/lib/format';

const REPORTS = [
  { id: 'sales', label: 'Sales Summary', hint: 'Day-wise orders, discounts, taxes and net revenue' },
  { id: 'items', label: 'Item Sales', hint: 'Menu item quantities and revenue ranking' },
  { id: 'tax', label: 'GST / Tax', hint: 'Tax category-wise taxable value and GST split' },
  { id: 'payments', label: 'Payments & Reconciliation', hint: 'Collections by payment mode and status' },
  { id: 'inventory', label: 'Inventory Valuation', hint: 'On-hand stock, reorder status and value' },
  { id: 'expenses', label: 'Expenses', hint: 'Expense ledger by category for the period' },
  { id: 'customers', label: 'Customers', hint: 'Guest list with loyalty points and spend' },
] as const;

type ReportId = (typeof REPORTS)[number]['id'];

interface ReportTable {
  title: string;
  headers: string[];
  rows: string[][];
}

function defaultFrom(): string {
  const d = new Date();
  d.setDate(1);
  return dateISO(d);
}

export function ReportsPage() {
  const { success, error: toastError } = useUiStore();
  const [type, setType] = useState<ReportId>('sales');
  const [from, setFrom] = useState(defaultFrom());
  const [to, setTo] = useState(todayISO());
  const [exporting, setExporting] = useState<string | null>(null);

  const { data, isLoading, isError, error, refetch, isFetching } = useQuery<ReportTable>({
    queryKey: ['report', type, from, to],
    queryFn: () => apiGet(`/reports/${type}`, { from, to }),
    // Keep polling while a report fails so it recovers on its own once the API is back.
    refetchInterval: (q) => (q.state.status === 'error' ? 4000 : false),
  });

  async function exportAs(format: 'csv' | 'xlsx' | 'pdf') {
    setExporting(format);
    try {
      await downloadFile(`/reports/${type}/export`, { from, to, format }, `${type}_${to}.${format}`);
      success(`Exported ${format.toUpperCase()}`, 'Your download has started.');
    } catch (err) {
      toastError('Export failed', getErrorMessage(err));
    } finally {
      setExporting(null);
    }
  }

  return (
    <>
      <PageHeader
        eyebrow="Analytics"
        title="Reports"
        subtitle="Every figure is computed live from transactional data — export to CSV, Excel or PDF"
        actions={
          <Button variant="ghost" size="sm" icon={<RefreshCw className={clsx('h-4 w-4', isFetching && 'animate-spin')} />} onClick={() => refetch()}>
            Refresh
          </Button>
        }
      />

      <div className="grid gap-4 lg:grid-cols-[260px_1fr]">
        {/* Report picker */}
        <div className="space-y-3">
          <Card>
            <div className="border-b border-b9-border px-4 py-3">
              <p className="text-sm font-semibold text-b9-ivory">Report type</p>
            </div>
            <div className="p-2">
              {REPORTS.map((r) => (
                <button
                  key={r.id}
                  onClick={() => setType(r.id)}
                  className={clsx(
                    'w-full rounded-lg px-3 py-2 text-left text-xs font-medium transition',
                    type === r.id ? 'bg-b9-gold/10 text-b9-gold' : 'text-b9-muted hover:bg-b9-surface2 hover:text-b9-ivory',
                  )}
                >
                  {r.label}
                </button>
              ))}
            </div>
          </Card>

          <Card>
            <div className="space-y-3 p-4">
              <div className="flex items-center gap-2 text-[11px] uppercase tracking-wider text-b9-muted">
                <CalendarRange className="h-3.5 w-3.5 text-b9-gold" /> Period
              </div>
              <div>
                <label className="b9-label">From</label>
                <input className="b9-input" type="date" value={from} onChange={(e) => setFrom(e.target.value)} />
              </div>
              <div>
                <label className="b9-label">To</label>
                <input className="b9-input" type="date" value={to} onChange={(e) => setTo(e.target.value)} />
              </div>
            </div>
          </Card>

          <Card title="Export">
            <div className="grid gap-2 p-4">
              <Button variant="secondary" size="sm" icon={<FileText className="h-3.5 w-3.5" />} loading={exporting === 'csv'} onClick={() => exportAs('csv')}>
                Download CSV
              </Button>
              <Button variant="secondary" size="sm" icon={<FileSpreadsheet className="h-3.5 w-3.5" />} loading={exporting === 'xlsx'} onClick={() => exportAs('xlsx')}>
                Download Excel (.xlsx)
              </Button>
              <Button variant="secondary" size="sm" icon={<Download className="h-3.5 w-3.5" />} loading={exporting === 'pdf'} onClick={() => exportAs('pdf')}>
                Download PDF
              </Button>
            </div>
          </Card>
        </div>

        {/* Report table */}
        <div>
          <div className="mb-3">
            <p className="b9-eyebrow">{REPORTS.find((r) => r.id === type)?.label}</p>
            <p className="text-xs text-b9-muted">{REPORTS.find((r) => r.id === type)?.hint}</p>
          </div>

          {isLoading ? (
            <PageLoader />
          ) : !data ? (
            <Card>
              <div className="mx-auto max-w-md p-8 text-center">
                <div className="mx-auto mb-4 flex h-12 w-12 items-center justify-center rounded-2xl border border-b9-warning/30 bg-b9-warning/10 text-b9-warning">
                  <BarChart3 className="h-5 w-5" />
                </div>
                <p className="text-sm font-semibold text-b9-ivory">Report could not be loaded</p>
                <p className="mt-1 text-xs leading-relaxed text-b9-muted">
                  {isError ? getErrorMessage(error) || 'The server may still be starting up. Retrying automatically.' : 'No report data available.'}
                </p>
                <div className="mt-4 flex justify-center">
                  <Button size="sm" variant="secondary" icon={<RefreshCw className={`h-4 w-4 ${isFetching ? 'animate-spin' : ''}`} />} loading={isFetching} onClick={() => refetch()}>
                    Try again
                  </Button>
                </div>
              </div>
            </Card>
          ) : (
            <Card>
              <div className="flex flex-wrap items-center justify-between gap-2 border-b border-b9-border px-4 py-3">
                <h3 className="text-sm font-semibold text-b9-ivory">{data.title}</h3>
                <span className="text-[11px] text-b9-muted">
                  {data.rows.length} row{data.rows.length === 1 ? '' : 's'} · {from} → {to}
                </span>
              </div>
              {data.rows.length === 0 ? (
                <EmptyState title="No records in this period" hint="Try widening the date range." icon={<BarChart3 className="h-6 w-6" />} />
              ) : (
                <div className="max-h-[70vh] overflow-auto">
                  <table className="b9-table">
                    <thead className="sticky top-0 bg-b9-surface">
                      <tr>
                        {data.headers.map((h) => (
                          <th key={h}>{h}</th>
                        ))}
                      </tr>
                    </thead>
                    <tbody>
                      {data.rows.map((row, i) => (
                        <tr key={i}>
                          {row.map((cell, j) => (
                            <td key={j} className={clsx(j === 0 ? 'font-medium text-b9-ivory' : 'text-b9-muted')}>
                              {cell}
                            </td>
                          ))}
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </Card>
          )}
        </div>
      </div>
    </>
  );
}
