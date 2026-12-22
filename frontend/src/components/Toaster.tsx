import { CheckCircle2, Info, AlertTriangle, XCircle, X } from 'lucide-react';
import { clsx } from 'clsx';
import { useUiStore, ToastKind } from '@/stores/uiStore';

const KIND: Record<ToastKind, { icon: JSX.Element; cls: string; bar: string; chip: string }> = {
  success: {
    icon: <CheckCircle2 className="h-4 w-4" />,
    cls: 'border-b9-success/35',
    bar: 'bg-b9-success',
    chip: 'bg-b9-success/12 text-b9-success',
  },
  error: {
    icon: <XCircle className="h-4 w-4" />,
    cls: 'border-b9-error/35',
    bar: 'bg-b9-error',
    chip: 'bg-b9-error/12 text-b9-error',
  },
  info: {
    icon: <Info className="h-4 w-4" />,
    cls: 'border-b9-info/35',
    bar: 'bg-b9-info',
    chip: 'bg-b9-info/12 text-b9-info',
  },
  warning: {
    icon: <AlertTriangle className="h-4 w-4" />,
    cls: 'border-b9-warning/35',
    bar: 'bg-b9-warning',
    chip: 'bg-b9-warning/12 text-b9-warning',
  },
};

export function Toaster() {
  const { toasts, dismiss } = useUiStore();
  return (
    <div className="pointer-events-none fixed bottom-4 right-4 z-[100] flex w-full max-w-sm flex-col gap-2 px-4 sm:px-0 no-print">
      {toasts.map((t) => {
        const k = KIND[t.kind];
        return (
          <div
            key={t.id}
            role="status"
            className={clsx(
              'pointer-events-auto relative flex items-start gap-3 overflow-hidden rounded-xl border bg-b9-surface/95 px-3.5 py-3 shadow-pop backdrop-blur-xl animate-b9-toast-in',
              k.cls,
            )}
          >
            <span className={clsx('absolute inset-y-0 left-0 w-[3px]', k.bar)} />
            <span className={clsx('mt-0.5 flex h-6 w-6 shrink-0 items-center justify-center rounded-lg', k.chip)}>
              {k.icon}
            </span>
            <div className="min-w-0 flex-1">
              <p className="text-sm font-semibold text-b9-ivory">{t.title}</p>
              {t.message && <p className="mt-0.5 break-words text-xs leading-relaxed text-b9-muted">{t.message}</p>}
            </div>
            <button onClick={() => dismiss(t.id)} aria-label="Dismiss" className="text-b9-muted transition hover:text-b9-ivory">
              <X className="h-3.5 w-3.5" />
            </button>
          </div>
        );
      })}
    </div>
  );
}
