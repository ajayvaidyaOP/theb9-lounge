import { create } from 'zustand';

export type ToastKind = 'success' | 'error' | 'info' | 'warning';
export interface Toast {
  id: number;
  kind: ToastKind;
  title: string;
  message?: string;
}

interface UiState {
  toasts: Toast[];
  toast: (kind: ToastKind, title: string, message?: string) => void;
  success: (title: string, message?: string) => void;
  error: (title: string, message?: string) => void;
  info: (title: string, message?: string) => void;
  dismiss: (id: number) => void;
  sidebarOpen: boolean;
  setSidebarOpen: (open: boolean) => void;
}

let nextId = 1;

export const useUiStore = create<UiState>((set, get) => ({
  toasts: [],
  toast: (kind, title, message) => {
    const id = nextId++;
    set({ toasts: [...get().toasts, { id, kind, title, message }] });
    setTimeout(() => get().dismiss(id), 5000);
  },
  success: (title, message) => get().toast('success', title, message),
  error: (title, message) => get().toast('error', title, message),
  info: (title, message) => get().toast('info', title, message),
  dismiss: (id) => set({ toasts: get().toasts.filter((t) => t.id !== id) }),
  sidebarOpen: false,
  setSidebarOpen: (open) => set({ sidebarOpen: open }),
}));
