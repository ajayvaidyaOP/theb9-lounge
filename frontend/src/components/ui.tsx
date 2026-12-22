import {
  ReactNode, forwardRef, useEffect, useRef, ButtonHTMLAttributes, InputHTMLAttributes,
  SelectHTMLAttributes, TextareaHTMLAttributes,
} from 'react';
import { clsx } from 'clsx';
import { Loader2, X, Inbox, ChevronDown, RefreshCw } from 'lucide-react';
import { STATUS_COLORS, smartLabel } from '@/lib/format';

// ---------------- Button ----------------
type ButtonVariant = 'primary' | 'secondary' | 'ghost' | 'danger' | 'outline' | 'success';
type ButtonSize = 'sm' | 'md' | 'lg';

const btnVariants: Record<ButtonVariant, string> = {
  primary:
    'bg-b9-gold bg-b9-gold-grad text-b9-bg font-semibold shadow-[0_2px_10px_-2px_rgba(212,163,95,0.45)] hover:brightness-110 hover:shadow-[0_4px_16px_-2px_rgba(212,163,95,0.55)]',
  secondary:
    'bg-b9-surface2 text-b9-ivory border border-b9-border hover:border-b9-gold/40 hover:bg-b9-surface3',
  ghost: 'bg-transparent text-b9-ivory/85 hover:bg-b9-surface2 hover:text-b9-ivory',
  danger: 'bg-b9-error text-white shadow-[0_2px_10px_-2px_rgba(226,109,109,0.45)] hover:brightness-110',
  success: 'bg-b9-success text-b9-bg font-semibold shadow-[0_2px_10px_-2px_rgba(70,179,137,0.4)] hover:brightness-110',
  outline: 'bg-transparent text-b9-gold border border-b9-gold/45 hover:border-b9-gold/70 hover:bg-b9-gold/10',
};
const btnSizes: Record<ButtonSize, string> = {
  sm: 'h-8 px-2.5 text-xs gap-1.5',
  md: 'h-9 px-3.5 text-sm gap-2',
  lg: 'h-11 px-5 text-sm gap-2',
};

interface ButtonProps extends ButtonHTMLAttributes<HTMLButtonElement> {
  variant?: ButtonVariant;
  size?: ButtonSize;
  loading?: boolean;
  icon?: ReactNode;
}

export const Button = forwardRef<HTMLButtonElement, ButtonProps>(function Button(
  { variant = 'primary', size = 'md', loading, icon, className, children, disabled, ...rest },
  ref,
) {
  return (
    <button
      ref={ref}
      disabled={disabled || loading}
      className={clsx(
        'inline-flex select-none items-center justify-center whitespace-nowrap rounded-lg transition duration-150 ease-b9-out active:scale-[0.975] disabled:cursor-not-allowed disabled:opacity-50 disabled:shadow-none b9-focus-ring',
        btnVariants[variant],
        btnSizes[size],
        className,
      )}
      {...rest}
    >
      {loading ? <Loader2 className="h-4 w-4 animate-spin" /> : icon}
      {children}
    </button>
  );
});

// ---------------- Inputs ----------------
export const Input = forwardRef<HTMLInputElement, InputHTMLAttributes<HTMLInputElement> & { label?: string; error?: string }>(
  function Input({ label, error, className, ...rest }, ref) {
    return (
      <div className={className}>
        {label && <label className="b9-label">{label}</label>}
        <input ref={ref} className={clsx('b9-input', error && 'b9-input-error')} {...rest} />
        {error && <p className="mt-1.5 flex items-center gap-1 text-xs text-b9-error">{error}</p>}
      </div>
    );
  },
);

export const Select = forwardRef<HTMLSelectElement, SelectHTMLAttributes<HTMLSelectElement> & { label?: string }>(
  function Select({ label, className, children, ...rest }, ref) {
    return (
      <div className={className}>
        {label && <label className="b9-label">{label}</label>}
        <div className="relative">
          <select ref={ref} className="b9-input appearance-none pr-9" {...rest}>
            {children}
          </select>
          <ChevronDown className="pointer-events-none absolute right-3 top-1/2 h-4 w-4 -translate-y-1/2 text-b9-muted" />
        </div>
      </div>
    );
  },
);

export const Textarea = forwardRef<HTMLTextAreaElement, TextareaHTMLAttributes<HTMLTextAreaElement> & { label?: string }>(
  function Textarea({ label, className, ...rest }, ref) {
    return (
      <div className={className}>
        {label && <label className="b9-label">{label}</label>}
        <textarea ref={ref} className="b9-input min-h-[76px] resize-y" {...rest} />
      </div>
    );
  },
);

// ---------------- Badge / Status pill ----------------
export function Badge({ status, children, className }: { status?: string; children?: ReactNode; className?: string }) {
  const key = (status ?? '').toUpperCase();
  return (
    <span
      className={clsx(
        'inline-flex items-center gap-1.5 rounded-full border px-2 py-0.5 text-[10px] font-semibold uppercase tracking-wide',
        STATUS_COLORS[key] ?? 'bg-b9-surface2 text-b9-muted border-b9-border',
        className,
      )}
    >
      <span className="h-1.5 w-1.5 rounded-full bg-current opacity-80" />
      {children ?? smartLabel(status)}
    </span>
  );
}

// ---------------- Card ----------------
export function Card({
  children, className, title, action, subtitle,
}: {
  children: ReactNode;
  className?: string;
  title?: ReactNode;
  action?: ReactNode;
  subtitle?: ReactNode;
}) {
  return (
    <div className={clsx('b9-card overflow-hidden', className)}>
      {(title || action) && (
        <div className="flex items-center justify-between gap-3 border-b border-b9-border/70 px-4 py-3">
          <div className="min-w-0">
            <h3 className="truncate text-sm font-semibold text-b9-ivory">{title}</h3>
            {subtitle && <p className="mt-0.5 text-xs text-b9-muted">{subtitle}</p>}
          </div>
          {action && <div className="shrink-0">{action}</div>}
        </div>
      )}
      {children}
    </div>
  );
}

// ---------------- Modal ----------------
export function Modal({
  open,
  onClose,
  title,
  children,
  footer,
  size = 'md',
}: {
  open: boolean;
  onClose: () => void;
  title: ReactNode;
  children: ReactNode;
  footer?: ReactNode;
  size?: 'sm' | 'md' | 'lg' | 'xl';
}) {
  // Esc-to-close — hooks must run unconditionally, so we keep them above the early return.
  const onCloseRef = useRef(onClose);
  onCloseRef.current = onClose;
  useEffect(() => {
    if (!open) return;
    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape') onCloseRef.current();
    };
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, [open]);

  if (!open) return null;
  const width = { sm: 'max-w-md', md: 'max-w-lg', lg: 'max-w-2xl', xl: 'max-w-4xl' }[size];
  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-4 no-print" role="dialog" aria-modal="true">
      <div className="absolute inset-0 bg-b9-bgDeep/80 backdrop-blur-sm animate-b9-fade-in" onClick={onClose} />
      <div
        className={clsx(
          'relative w-full overflow-hidden rounded-2xl border border-b9-border bg-b9-surface shadow-pop animate-b9-rise-in',
          width,
        )}
      >
        <div className="flex items-center justify-between gap-3 border-b border-b9-border/80 bg-b9-sheen px-5 py-3.5">
          <h2 className="text-base font-semibold text-b9-ivory">{title}</h2>
          <button
            onClick={onClose}
            aria-label="Close dialog"
            className="rounded-lg p-1.5 text-b9-muted transition hover:bg-b9-surface2 hover:text-b9-ivory b9-focus-ring"
          >
            <X className="h-4 w-4" />
          </button>
        </div>
        <div className="max-h-[72vh] overflow-y-auto px-5 py-4">{children}</div>
        {footer && (
          <div className="flex justify-end gap-2 border-t border-b9-border/80 bg-b9-bgDeep/40 px-5 py-3">{footer}</div>
        )}
      </div>
    </div>
  );
}

// ---------------- Empty / Loading ----------------
export function EmptyState({ title, hint, icon }: { title: string; hint?: string; icon?: ReactNode }) {
  return (
    <div className="flex flex-col items-center justify-center gap-2 px-6 py-12 text-center">
      <div className="rounded-2xl border border-b9-border/70 bg-b9-surface2 p-3.5 text-b9-muted shadow-card">
        {icon ?? <Inbox className="h-6 w-6" />}
      </div>
      <p className="mt-1 text-sm font-medium text-b9-ivory">{title}</p>
      {hint && <p className="max-w-sm text-xs leading-relaxed text-b9-muted">{hint}</p>}
    </div>
  );
}

export function PageLoader() {
  return (
    <div className="flex h-64 items-center justify-center">
      <div className="flex flex-col items-center gap-3">
        <div className="relative flex h-12 w-12 items-center justify-center">
          <span className="absolute inset-0 rounded-full border-2 border-b9-gold/15" />
          <span className="absolute inset-0 animate-spin rounded-full border-2 border-transparent border-t-b9-gold" />
          <span className="h-1.5 w-1.5 rounded-full bg-b9-gold animate-b9-pulse-soft" />
        </div>
        <span className="text-[11px] font-medium uppercase tracking-[0.18em] text-b9-muted">Loading</span>
      </div>
    </div>
  );
}

export function SkeletonRows({ rows = 5 }: { rows?: number }) {
  return (
    <div className="space-y-2.5 p-4">
      {Array.from({ length: rows }).map((_, i) => (
        <div key={i} className="skeleton h-9 w-full" style={{ opacity: 1 - i * 0.1 }} />
      ))}
    </div>
  );
}

// ---------------- Stat card ----------------
export function StatCard({
  label,
  value,
  sub,
  icon,
  accent = 'gold',
}: {
  label: string;
  value: ReactNode;
  sub?: ReactNode;
  icon?: ReactNode;
  accent?: 'gold' | 'green' | 'amber' | 'red' | 'blue';
}) {
  const accentMap = {
    gold: { icon: 'text-b9-gold bg-b9-gold/10 border-b9-gold/25', bar: 'bg-b9-gold' },
    green: { icon: 'text-b9-success bg-b9-success/10 border-b9-success/25', bar: 'bg-b9-success' },
    amber: { icon: 'text-b9-warning bg-b9-warning/10 border-b9-warning/25', bar: 'bg-b9-warning' },
    red: { icon: 'text-b9-error bg-b9-error/10 border-b9-error/25', bar: 'bg-b9-error' },
    blue: { icon: 'text-b9-info bg-b9-info/10 border-b9-info/25', bar: 'bg-b9-info' },
  }[accent];
  return (
    <div className="b9-card b9-card-hover group overflow-hidden">
      <div className={clsx('absolute inset-x-0 top-0 h-[2px] opacity-70', accentMap.bar)} />
      <div className="flex items-start justify-between gap-3 p-4">
        <div className="min-w-0">
          <p className="b9-eyebrow">{label}</p>
          <p className="mt-1.5 truncate text-[22px] font-semibold leading-tight tracking-tight text-b9-ivory">{value}</p>
          {sub && <p className="mt-1 text-xs leading-relaxed text-b9-muted">{sub}</p>}
        </div>
        {icon && (
          <div className={clsx('shrink-0 rounded-xl border p-2.5 transition duration-200 group-hover:scale-105', accentMap.icon)}>
            {icon}
          </div>
        )}
      </div>
    </div>
  );
}

// ---------------- Load-failure recovery ----------------
/**
 * Shared error state for pages whose primary query failed and has no data to show yet.
 * Polls nothing itself — callers pair this with `refetchInterval` on error so the
 * screen heals on its own; the button gives the user an immediate retry too.
 */
export function LoadErrorCard({
  title = 'Could not load this screen',
  message,
  retrying,
  onRetry,
}: {
  title?: string;
  message?: string;
  retrying?: boolean;
  onRetry?: () => void;
}) {
  return (
    <div className="b9-card mx-auto max-w-xl p-8 text-center">
      <div className="mx-auto mb-4 flex h-12 w-12 items-center justify-center rounded-2xl border border-b9-warning/30 bg-b9-warning/10 text-b9-warning">
        <RefreshCw className={`h-5 w-5 ${retrying ? 'animate-spin' : ''}`} />
      </div>
      <p className="text-sm font-semibold text-b9-ivory">{title}</p>
      <p className="mt-1 text-xs leading-relaxed text-b9-muted">
        {message || 'The server may still be starting up. Retrying automatically — no need to refresh.'}
      </p>
      {onRetry && (
        <div className="mt-5 flex justify-center">
          <button
            onClick={() => onRetry()}
            disabled={retrying}
            className="inline-flex h-9 items-center gap-2 rounded-lg bg-b9-gold-grad px-4 text-xs font-semibold text-b9-bg transition hover:brightness-110 disabled:opacity-60"
          >
            <RefreshCw className={`h-3.5 w-3.5 ${retrying ? 'animate-spin' : ''}`} />
            {retrying ? 'Retrying…' : 'Try again now'}
          </button>
        </div>
      )}
    </div>
  );
}

// ---------------- Tabs ----------------
export function Tabs<T extends string>({
  tabs,
  value,
  onChange,
}: {
  tabs: { id: T; label: string; count?: number }[];
  value: T;
  onChange: (id: T) => void;
}) {
  return (
    <div className="inline-flex flex-wrap gap-1 rounded-xl border border-b9-border/80 bg-b9-surface p-1 shadow-card">
      {tabs.map((t) => (
        <button
          key={t.id}
          onClick={() => onChange(t.id)}
          className={clsx(
            'rounded-lg px-3 py-1.5 text-xs font-medium transition duration-150 b9-focus-ring',
            value === t.id
              ? 'bg-b9-gold bg-b9-gold-grad text-b9-bg shadow-[0_2px_8px_-2px_rgba(212,163,95,0.5)]'
              : 'text-b9-muted hover:bg-b9-surface2 hover:text-b9-ivory',
          )}
        >
          {t.label}
          {t.count !== undefined && <span className="ml-1.5 opacity-70">{t.count}</span>}
        </button>
      ))}
    </div>
  );
}

// ---------------- Table wrapper ----------------
export function DataTable({ headers, children, empty }: { headers: string[]; children: ReactNode; empty?: boolean }) {
  return (
    <div className="overflow-x-auto">
      <table className="b9-table">
        <thead>
          <tr>
            {headers.map((h) => (
              <th key={h}>{h}</th>
            ))}
          </tr>
        </thead>
        <tbody>{children}</tbody>
      </table>
      {empty && <EmptyState title="No records found" />}
    </div>
  );
}

export function ErrorBox({ message }: { message: string }) {
  return (
    <div className="flex items-start gap-2 rounded-lg border border-b9-error/35 bg-b9-error/10 px-3 py-2 text-xs leading-relaxed text-b9-error">
      {message}
    </div>
  );
}

// ---------------- Toggle ----------------
export function Toggle({ checked, onChange, disabled }: { checked: boolean; onChange: () => void; disabled?: boolean }) {
  return (
    <button
      type="button"
      role="switch"
      aria-checked={checked}
      disabled={disabled}
      onClick={(e) => {
        e.preventDefault();
        e.stopPropagation();
        onChange();
      }}
      className={clsx(
        'relative h-5 w-9 shrink-0 rounded-full border transition duration-200 b9-focus-ring',
        checked
          ? 'border-b9-gold/60 bg-b9-gold/80 shadow-[0_0_10px_-2px_rgba(212,163,95,0.6)]'
          : 'border-b9-border bg-b9-surface3',
        disabled && 'cursor-not-allowed opacity-50',
      )}
    >
      <span
        className={clsx(
          'absolute top-1/2 h-3.5 w-3.5 -translate-y-1/2 rounded-full transition-all duration-200 ease-b9-out',
          checked ? 'left-[18px] bg-b9-bg' : 'left-[2px] bg-b9-muted',
        )}
      />
    </button>
  );
}
