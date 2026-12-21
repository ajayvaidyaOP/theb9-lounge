import { CheckCircle2, Info, AlertTriangle, XCircle, X } from 'lucide-react';
import { clsx } from 'clsx';
import { useUiStore, ToastKind } from '@/stores/uiStore';

const KIND: Record<ToastKind, { icon: JSX.Element; cls: string }> = {
  success: { icon: <CheckCircle2 className="h-4 w-4" />, cls: 'border-b9-success/40 text-b9-success' },
  error: { icon: <XCircle className="h-4 w-4" />, cls: 'border-b9-error/40 text-b9-error' },
  info: { icon: <Info className="h-4 w-4" />, cls: 'border-blue-500/40 text-blue-300' },
  warning: { icon: <AlertTriangle className="h-4 w-4" />, cls: 'border-b9-warning/40 text-b9-warning' },
};

export function Toaster() {
  const { toasts, dismiss } = useUiStore();
  return (
    <div className="pointer-events-none fixed bottom-4 right-4 z-[100] flex w-full max-w-sm flex-col gap-2 no-print">
      {toasts.map((t) => {
        const k = KIND[t.kind];
        return (
          <div
            key={t.id}
            className={clsx(
              'pointer-events-auto flex items-start gap-3 rounded-xl border bg-b9-surface px-3.5 py-3 shadow-2xl animate-in',
              k.cls,
            )}
          >
            <div className="mt-0.5">{k.icon}</div>
            <div className="min-w-0 flex-1">
              <p className="text-sm font-semibold text-b9-ivory">{t.title}</p>
              {t.message && <p className="mt-0.5 break-words text-xs text-b9-muted">{t.message}</p>}
            </div>
            <button onClick={() => dismiss(t.id)} className="text-b9-muted hover:text-b9-ivory">
              <X className="h-3.5 w-3.5" />
            </button>
          </div>
        );
      })}
    </div>
  );
}
