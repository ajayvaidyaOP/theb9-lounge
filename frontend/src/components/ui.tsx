import { ReactNode, forwardRef, ButtonHTMLAttributes, InputHTMLAttributes, SelectHTMLAttributes, TextareaHTMLAttributes } from 'react';
import { clsx } from 'clsx';
import { Loader2, X, Inbox } from 'lucide-react';
import { STATUS_COLORS, smartLabel } from '@/lib/format';

// ---------------- Button ----------------
type ButtonVariant = 'primary' | 'secondary' | 'ghost' | 'danger' | 'outline' | 'success';
type ButtonSize = 'sm' | 'md' | 'lg';

const btnVariants: Record<ButtonVariant, string> = {
  primary: 'bg-b9-gold text-b9-bg hover:bg-b9-goldSoft font-semibold',
  secondary: 'bg-b9-surface2 text-b9-ivory hover:bg-b9-border border border-b9-border',
  ghost: 'bg-transparent text-b9-ivory hover:bg-b9-surface2',
  danger: 'bg-b9-error/90 text-white hover:bg-b9-error',
  success: 'bg-b9-success/90 text-white hover:bg-b9-success',
  outline: 'bg-transparent text-b9-gold border border-b9-gold/50 hover:bg-b9-gold/10',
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
        'inline-flex select-none items-center justify-center whitespace-nowrap rounded-lg transition active:scale-[0.98] disabled:cursor-not-allowed disabled:opacity-50',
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
        <input ref={ref} className={clsx('b9-input', error && 'border-b9-error')} {...rest} />
        {error && <p className="mt-1 text-xs text-b9-error">{error}</p>}
      </div>
    );
  },
);

export const Select = forwardRef<HTMLSelectElement, SelectHTMLAttributes<HTMLSelectElement> & { label?: string }>(
  function Select({ label, className, children, ...rest }, ref) {
    return (
      <div className={className}>
        {label && <label className="b9-label">{label}</label>}
        <select ref={ref} className="b9-input appearance-none" {...rest}>
          {children}
        </select>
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
        'inline-flex items-center gap-1 rounded-full border px-2 py-0.5 text-[10px] font-semibold uppercase tracking-wide',
        STATUS_COLORS[key] ?? 'bg-b9-surface2 text-b9-muted border-b9-border',
        className,
      )}
    >
      {children ?? smartLabel(status)}
    </span>
  );
}

// ---------------- Card ----------------
export function Card({ children, className, title, action }: { children: ReactNode; className?: string; title?: ReactNode; action?: ReactNode }) {
  return (
    <div className={clsx('b9-card', className)}>
      {(title || action) && (
        <div className="flex items-center justify-between border-b border-b9-border px-4 py-3">
          <h3 className="text-sm font-semibold text-b9-ivory">{title}</h3>
          {action}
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
  if (!open) return null;
  const width = { sm: 'max-w-md', md: 'max-w-lg', lg: 'max-w-2xl', xl: 'max-w-4xl' }[size];
  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-4 no-print">
      <div className="absolute inset-0 bg-black/65 backdrop-blur-sm" onClick={onClose} />
      <div className={clsx('relative w-full overflow-hidden rounded-2xl border border-b9-border bg-b9-surface shadow-2xl', width)}>
        <div className="flex items-center justify-between border-b border-b9-border px-5 py-3.5">
          <h2 className="text-base font-semibold text-b9-ivory">{title}</h2>
          <button onClick={onClose} className="rounded-lg p-1 text-b9-muted transition hover:bg-b9-surface2 hover:text-b9-ivory">
            <X className="h-4 w-4" />
          </button>
        </div>
        <div className="max-h-[72vh] overflow-y-auto px-5 py-4">{children}</div>
        {footer && <div className="flex justify-end gap-2 border-t border-b9-border px-5 py-3">{footer}</div>}
      </div>
    </div>
  );
}

// ---------------- Empty / Loading ----------------
export function EmptyState({ title, hint, icon }: { title: string; hint?: string; icon?: ReactNode }) {
  return (
    <div className="flex flex-col items-center justify-center gap-2 px-6 py-12 text-center">
      <div className="rounded-2xl bg-b9-surface2 p-3 text-b9-muted">{icon ?? <Inbox className="h-6 w-6" />}</div>
      <p className="text-sm font-medium text-b9-ivory">{title}</p>
      {hint && <p className="max-w-sm text-xs text-b9-muted">{hint}</p>}
    </div>
  );
}

export function PageLoader() {
  return (
    <div className="flex h-64 items-center justify-center">
      <Loader2 className="h-6 w-6 animate-spin text-b9-gold" />
    </div>
  );
}

export function SkeletonRows({ rows = 5 }: { rows?: number }) {
  return (
    <div className="space-y-2 p-4">
      {Array.from({ length: rows }).map((_, i) => (
        <div key={i} className="skeleton h-9 w-full" />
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
  const accentClass = {
    gold: 'text-b9-gold bg-b9-gold/10',
    green: 'text-b9-success bg-b9-success/10',
    amber: 'text-b9-warning bg-b9-warning/10',
    red: 'text-b9-error bg-b9-error/10',
    blue: 'text-blue-400 bg-blue-400/10',
  }[accent];
  return (
    <div className="b9-card flex items-start justify-between p-4">
      <div className="min-w-0">
        <p className="b9-eyebrow">{label}</p>
        <p className="mt-1.5 truncate text-xl font-semibold text-b9-ivory">{value}</p>
        {sub && <p className="mt-0.5 text-xs text-b9-muted">{sub}</p>}
      </div>
      {icon && <div className={clsx('rounded-xl p-2', accentClass)}>{icon}</div>}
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
    <div className="flex flex-wrap gap-1 rounded-xl border border-b9-border bg-b9-surface p-1">
      {tabs.map((t) => (
        <button
          key={t.id}
          onClick={() => onChange(t.id)}
          className={clsx(
            'rounded-lg px-3 py-1.5 text-xs font-medium transition',
            value === t.id ? 'bg-b9-gold text-b9-bg' : 'text-b9-muted hover:bg-b9-surface2 hover:text-b9-ivory',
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
    <div className="rounded-lg border border-b9-error/40 bg-b9-error/10 px-3 py-2 text-xs text-b9-error">{message}</div>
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
        'relative h-5 w-9 shrink-0 rounded-full border transition',
        checked ? 'border-b9-gold bg-b9-gold/80' : 'border-b9-border bg-b9-surface2',
        disabled && 'cursor-not-allowed opacity-50',
      )}
    >
      <span
        className={clsx(
          'absolute top-1/2 h-3.5 w-3.5 -translate-y-1/2 rounded-full bg-b9-ivory transition',
          checked ? 'left-[18px]' : 'left-[2px]',
        )}
      />
    </button>
  );
}
