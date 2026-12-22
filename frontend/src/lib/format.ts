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
  NEW: 'bg-b9-info/15 text-b9-info border-b9-info/30',
  ACCEPTED: 'bg-b9-violet/15 text-b9-violet border-b9-violet/30',
  PREPARING: 'bg-b9-warning/15 text-b9-warning border-b9-warning/30',
  PARTIALLY_READY: 'bg-b9-copper/15 text-b9-copper border-b9-copper/30',
  READY: 'bg-b9-success/15 text-b9-success border-b9-success/30',
  SERVED: 'bg-b9-teal/15 text-b9-teal border-b9-teal/30',
  BILLING_REQUESTED: 'bg-b9-rose/15 text-b9-rose border-b9-rose/30',
  COMPLETED: 'bg-b9-surface3/60 text-b9-muted border-b9-border',
  CANCELLED: 'bg-b9-error/15 text-b9-error border-b9-error/30',
  // Payments / invoices
  UNPAID: 'bg-b9-error/15 text-b9-error border-b9-error/30',
  PARTIAL: 'bg-b9-warning/15 text-b9-warning border-b9-warning/30',
  PAID: 'bg-b9-success/15 text-b9-success border-b9-success/30',
  SUCCESS: 'bg-b9-success/15 text-b9-success border-b9-success/30',
  FAILED: 'bg-b9-error/15 text-b9-error border-b9-error/30',
  PENDING: 'bg-b9-warning/15 text-b9-warning border-b9-warning/30',
  DRAFT: 'bg-b9-surface3/60 text-b9-muted border-b9-border',
  FINALIZED: 'bg-b9-success/15 text-b9-success border-b9-success/30',
  REFUNDED: 'bg-b9-rose/15 text-b9-rose border-b9-rose/30',
  // Tables / floor
  AVAILABLE: 'bg-b9-success/15 text-b9-success border-b9-success/30',
  OCCUPIED: 'bg-b9-warning/15 text-b9-warning border-b9-warning/30',
  BILLING: 'bg-b9-rose/15 text-b9-rose border-b9-rose/30',
  RESERVED: 'bg-b9-info/15 text-b9-info border-b9-info/30',
  // Reservations
  CONFIRMED: 'bg-b9-success/15 text-b9-success border-b9-success/30',
  SEATED: 'bg-b9-teal/15 text-b9-teal border-b9-teal/30',
  NO_SHOW: 'bg-b9-error/15 text-b9-error border-b9-error/30',
  // Sessions / QR
  ACTIVE: 'bg-b9-success/15 text-b9-success border-b9-success/30',
  REVOKED: 'bg-b9-error/15 text-b9-error border-b9-error/30',
  DISABLED: 'bg-b9-surface3/60 text-b9-muted border-b9-border',
  CLOSED: 'bg-b9-surface3/60 text-b9-muted border-b9-border',
  // Priority / severity
  URGENT: 'bg-b9-error/15 text-b9-error border-b9-error/30',
  HIGH: 'bg-b9-warning/15 text-b9-warning border-b9-warning/30',
  NORMAL: 'bg-b9-info/15 text-b9-info border-b9-info/30',
  LOW: 'bg-b9-surface3/60 text-b9-muted border-b9-border',
  INFO: 'bg-b9-info/15 text-b9-info border-b9-info/30',
  WARNING: 'bg-b9-warning/15 text-b9-warning border-b9-warning/30',
  CRITICAL: 'bg-b9-error/15 text-b9-error border-b9-error/30',
  OPEN: 'bg-b9-warning/15 text-b9-warning border-b9-warning/30',
  IN_REVIEW: 'bg-b9-info/15 text-b9-info border-b9-info/30',
  RESOLVED: 'bg-b9-success/15 text-b9-success border-b9-success/30',
  DISMISSED: 'bg-b9-surface3/60 text-b9-muted border-b9-border',
  WAITING: 'bg-b9-warning/15 text-b9-warning border-b9-warning/30',
  // Inventory
  APPROVED: 'bg-b9-success/15 text-b9-success border-b9-success/30',
  ORDERED: 'bg-b9-info/15 text-b9-info border-b9-info/30',
  RECEIVED: 'bg-b9-success/15 text-b9-success border-b9-success/30',
  SCHEDULED: 'bg-b9-info/15 text-b9-info border-b9-info/30',
  CHECKED_IN: 'bg-b9-success/15 text-b9-success border-b9-success/30',
  // CRM / campaigns / automations
  QUEUED: 'bg-b9-info/15 text-b9-info border-b9-info/30',
  SENDING: 'bg-b9-warning/15 text-b9-warning border-b9-warning/30',
  SENT: 'bg-b9-success/15 text-b9-success border-b9-success/30',
  SKIPPED: 'bg-b9-surface3/60 text-b9-muted border-b9-border',
  FAILED_HANDLED: 'bg-b9-surface3/60 text-b9-muted border-b9-border',
  PAUSED: 'bg-b9-warning/15 text-b9-warning border-b9-warning/30',
  BIRTHDAY: 'bg-b9-rose/15 text-b9-rose border-b9-rose/30',
  ANNIVERSARY: 'bg-b9-rose/15 text-b9-rose border-b9-rose/30',
  WINBACK: 'bg-b9-warning/15 text-b9-warning border-b9-warning/30',
  CUSTOM: 'bg-b9-info/15 text-b9-info border-b9-info/30',
  WHATSAPP: 'bg-b9-success/15 text-b9-success border-b9-success/30',
  EMAIL: 'bg-b9-info/15 text-b9-info border-b9-info/30',
  SMS: 'bg-b9-violet/15 text-b9-violet border-b9-violet/30',
  // Customer segments
  REGULAR: 'bg-b9-sky/15 text-b9-sky border-b9-sky/30',
  FREQUENT: 'bg-b9-success/15 text-b9-success border-b9-success/30',
  VIP: 'bg-b9-gold/20 text-b9-goldSoft border-b9-gold/40',
  DORMANT: 'bg-b9-surface3/60 text-b9-muted border-b9-border',
  INACTIVE: 'bg-b9-surface3/60 text-b9-muted border-b9-border',
  // CRM note types / loyalty ledger
  GENERAL: 'bg-b9-info/15 text-b9-info border-b9-info/30',
  PREFERENCE: 'bg-b9-teal/15 text-b9-teal border-b9-teal/30',
  OCCASION: 'bg-b9-rose/15 text-b9-rose border-b9-rose/30',
  FOLLOW_UP: 'bg-b9-warning/15 text-b9-warning border-b9-warning/30',
  COMPLAINT: 'bg-b9-error/15 text-b9-error border-b9-error/30',
  EARN: 'bg-b9-success/15 text-b9-success border-b9-success/30',
  BONUS: 'bg-b9-warning/15 text-b9-warning border-b9-warning/30',
  REDEEM: 'bg-b9-rose/15 text-b9-rose border-b9-rose/30',
  TRANSFER: 'bg-b9-info/15 text-b9-info border-b9-info/30',
  NOTE: 'bg-b9-info/15 text-b9-info border-b9-info/30',
  MEDIUM: 'bg-b9-warning/15 text-b9-warning border-b9-warning/30',
};
