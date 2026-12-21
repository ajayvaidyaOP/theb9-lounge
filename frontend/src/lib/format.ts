import { format, parseISO, isValid } from 'date-fns';

export function money(value: number | string | null | undefined, opts: { compact?: boolean } = {}): string {
  const n = typeof value === 'string' ? Number(value) : value ?? 0;
  const safe = Number.isFinite(n) ? n : 0;
  if (opts.compact && Math.abs(safe) >= 10000000) return `₹${(safe / 10000000).toFixed(2)} Cr`;
  if (opts.compact && Math.abs(safe) >= 100000) return `₹${(safe / 100000).toFixed(2)} L`;
  if (opts.compact && Math.abs(safe) >= 10000) return `₹${(safe / 1000).toFixed(1)}k`;
  return `₹${safe.toLocaleString('en-IN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`;
}

export function num(value: number | string | null | undefined): string {
  const n = typeof value === 'string' ? Number(value) : value ?? 0;
  return (Number.isFinite(n) ? n : 0).toLocaleString('en-IN');
}

export function toDate(value?: string | null): Date | null {
  if (!value) return null;
  try {
    const d = parseISO(value);
    return isValid(d) ? d : new Date(value);
  } catch {
    return null;
  }
}

export function fmtDate(value?: string | null, pattern = 'dd MMM yyyy'): string {
  const d = toDate(value);
  return d ? format(d, pattern) : '—';
}

export function fmtDateTime(value?: string | null): string {
  const d = toDate(value);
  return d ? format(d, 'dd MMM, HH:mm') : '—';
}

export function fmtTime(value?: string | null): string {
  const d = toDate(value);
  return d ? format(d, 'HH:mm') : '—';
}

export function todayISO(): string {
  return format(new Date(), 'yyyy-MM-dd');
}

export function dateISO(d: Date): string {
  return format(d, 'yyyy-MM-dd');
}

export function smartLabel(value?: string | null): string {
  if (!value) return '—';
  return value
    .toLowerCase()
    .split('_')
    .map((w) => w.charAt(0).toUpperCase() + w.slice(1))
    .join(' ');
}

export const ORDER_STATUS_FLOW = [
  'NEW',
  'ACCEPTED',
  'PREPARING',
  'PARTIALLY_READY',
  'READY',
  'SERVED',
  'BILLING_REQUESTED',
  'COMPLETED',
];

export const STATUS_COLORS: Record<string, string> = {
  // Orders
  NEW: 'bg-blue-500/15 text-blue-300 border-blue-500/30',
  ACCEPTED: 'bg-indigo-500/15 text-indigo-300 border-indigo-500/30',
  PREPARING: 'bg-amber-500/15 text-amber-300 border-amber-500/30',
  PARTIALLY_READY: 'bg-orange-500/15 text-orange-300 border-orange-500/30',
  READY: 'bg-emerald-500/15 text-emerald-300 border-emerald-500/30',
  SERVED: 'bg-teal-500/15 text-teal-300 border-teal-500/30',
  BILLING_REQUESTED: 'bg-fuchsia-500/15 text-fuchsia-300 border-fuchsia-500/30',
  COMPLETED: 'bg-zinc-500/15 text-zinc-300 border-zinc-500/30',
  CANCELLED: 'bg-red-500/15 text-red-300 border-red-500/30',
  // Payments / invoices
  UNPAID: 'bg-red-500/15 text-red-300 border-red-500/30',
  PARTIAL: 'bg-amber-500/15 text-amber-300 border-amber-500/30',
  PAID: 'bg-emerald-500/15 text-emerald-300 border-emerald-500/30',
  SUCCESS: 'bg-emerald-500/15 text-emerald-300 border-emerald-500/30',
  FAILED: 'bg-red-500/15 text-red-300 border-red-500/30',
  PENDING: 'bg-amber-500/15 text-amber-300 border-amber-500/30',
  DRAFT: 'bg-zinc-500/15 text-zinc-300 border-zinc-500/30',
  FINALIZED: 'bg-emerald-500/15 text-emerald-300 border-emerald-500/30',
  REFUNDED: 'bg-fuchsia-500/15 text-fuchsia-300 border-fuchsia-500/30',
  // Tables / floor
  AVAILABLE: 'bg-emerald-500/15 text-emerald-300 border-emerald-500/30',
  OCCUPIED: 'bg-amber-500/15 text-amber-300 border-amber-500/30',
  BILLING: 'bg-fuchsia-500/15 text-fuchsia-300 border-fuchsia-500/30',
  RESERVED: 'bg-blue-500/15 text-blue-300 border-blue-500/30',
  // Reservations
  CONFIRMED: 'bg-emerald-500/15 text-emerald-300 border-emerald-500/30',
  SEATED: 'bg-teal-500/15 text-teal-300 border-teal-500/30',
  NO_SHOW: 'bg-red-500/15 text-red-300 border-red-500/30',
  // Sessions / QR
  ACTIVE: 'bg-emerald-500/15 text-emerald-300 border-emerald-500/30',
  REVOKED: 'bg-red-500/15 text-red-300 border-red-500/30',
  DISABLED: 'bg-zinc-500/15 text-zinc-300 border-zinc-500/30',
  CLOSED: 'bg-zinc-500/15 text-zinc-300 border-zinc-500/30',
  // Priority / severity
  URGENT: 'bg-red-500/15 text-red-300 border-red-500/30',
  HIGH: 'bg-amber-500/15 text-amber-300 border-amber-500/30',
  NORMAL: 'bg-blue-500/15 text-blue-300 border-blue-500/30',
  LOW: 'bg-zinc-500/15 text-zinc-300 border-zinc-500/30',
  INFO: 'bg-blue-500/15 text-blue-300 border-blue-500/30',
  WARNING: 'bg-amber-500/15 text-amber-300 border-amber-500/30',
  CRITICAL: 'bg-red-500/15 text-red-300 border-red-500/30',
  OPEN: 'bg-amber-500/15 text-amber-300 border-amber-500/30',
  IN_REVIEW: 'bg-blue-500/15 text-blue-300 border-blue-500/30',
  RESOLVED: 'bg-emerald-500/15 text-emerald-300 border-emerald-500/30',
  DISMISSED: 'bg-zinc-500/15 text-zinc-300 border-zinc-500/30',
  WAITING: 'bg-amber-500/15 text-amber-300 border-amber-500/30',
  // Inventory
  APPROVED: 'bg-emerald-500/15 text-emerald-300 border-emerald-500/30',
  ORDERED: 'bg-blue-500/15 text-blue-300 border-blue-500/30',
  RECEIVED: 'bg-emerald-500/15 text-emerald-300 border-emerald-500/30',
  SCHEDULED: 'bg-blue-500/15 text-blue-300 border-blue-500/30',
  CHECKED_IN: 'bg-emerald-500/15 text-emerald-300 border-emerald-500/30',
  // CRM / campaigns / automations
  QUEUED: 'bg-blue-500/15 text-blue-300 border-blue-500/30',
  SENDING: 'bg-amber-500/15 text-amber-300 border-amber-500/30',
  SENT: 'bg-emerald-500/15 text-emerald-300 border-emerald-500/30',
  SKIPPED: 'bg-zinc-500/15 text-zinc-300 border-zinc-500/30',
  FAILED_HANDLED: 'bg-zinc-500/15 text-zinc-300 border-zinc-500/30',
  PAUSED: 'bg-amber-500/15 text-amber-300 border-amber-500/30',
  BIRTHDAY: 'bg-fuchsia-500/15 text-fuchsia-300 border-fuchsia-500/30',
  ANNIVERSARY: 'bg-pink-500/15 text-pink-300 border-pink-500/30',
  WINBACK: 'bg-amber-500/15 text-amber-300 border-amber-500/30',
  CUSTOM: 'bg-blue-500/15 text-blue-300 border-blue-500/30',
  WHATSAPP: 'bg-emerald-500/15 text-emerald-300 border-emerald-500/30',
  EMAIL: 'bg-blue-500/15 text-blue-300 border-blue-500/30',
  SMS: 'bg-violet-500/15 text-violet-300 border-violet-500/30',
  // Customer segments
  REGULAR: 'bg-sky-500/15 text-sky-300 border-sky-500/30',
  FREQUENT: 'bg-emerald-500/15 text-emerald-300 border-emerald-500/30',
  VIP: 'bg-amber-400/20 text-amber-200 border-amber-400/40',
  DORMANT: 'bg-zinc-500/15 text-zinc-300 border-zinc-500/30',
  INACTIVE: 'bg-zinc-500/15 text-zinc-300 border-zinc-500/30',
  // CRM note types / loyalty ledger
  GENERAL: 'bg-blue-500/15 text-blue-300 border-blue-500/30',
  PREFERENCE: 'bg-teal-500/15 text-teal-300 border-teal-500/30',
  OCCASION: 'bg-pink-500/15 text-pink-300 border-pink-500/30',
  FOLLOW_UP: 'bg-amber-500/15 text-amber-300 border-amber-500/30',
  COMPLAINT: 'bg-red-500/15 text-red-300 border-red-500/30',
  EARN: 'bg-emerald-500/15 text-emerald-300 border-emerald-500/30',
  BONUS: 'bg-amber-500/15 text-amber-300 border-amber-500/30',
  REDEEM: 'bg-fuchsia-500/15 text-fuchsia-300 border-fuchsia-500/30',
  TRANSFER: 'bg-blue-500/15 text-blue-300 border-blue-500/30',
  NOTE: 'bg-blue-500/15 text-blue-300 border-blue-500/30',
  MEDIUM: 'bg-amber-500/15 text-amber-300 border-amber-500/30',
};
