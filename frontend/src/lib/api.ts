import axios, { AxiosError, AxiosInstance, InternalAxiosRequestConfig } from 'axios';
import { useAuthStore } from '@/stores/authStore';
import type { ApiResponse, AuthResponse } from '@/types';

/**
 * Central HTTP client.
 * - Attaches the JWT access token to every request.
 * - On 401 (expired access token) performs a single-flight refresh using the
 *   rotating refresh token, then retries the original request.
 * - Normalises backend ApiResponse errors into ApiError with a readable message.
 */
export class ApiError extends Error {
  code: string;
  status: number;
  details?: unknown;

  constructor(message: string, code: string, status: number, details?: unknown) {
    super(message);
    this.name = 'ApiError';
    this.code = code;
    this.status = status;
    this.details = details;
  }
}

export const api: AxiosInstance = axios.create({
  baseURL: '/api/v1',
  timeout: 30000,
  headers: { 'Content-Type': 'application/json' },
});

api.interceptors.request.use((config: InternalAxiosRequestConfig) => {
  const token = useAuthStore.getState().accessToken;
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  const fingerprint = getDeviceFingerprint();
  if (fingerprint) {
    config.headers['X-Device-Fingerprint'] = fingerprint;
  }
  return config;
});

let refreshPromise: Promise<string | null> | null = null;

async function refreshAccessToken(): Promise<string | null> {
  const { refreshToken, setSession, clearSession } = useAuthStore.getState();
  if (!refreshToken) return null;
  try {
    const res = await axios.post<ApiResponse<AuthResponse>>('/api/v1/auth/refresh', { refreshToken });
    const data = res.data.data;
    if (!data) return null;
    setSession(data);
    return data.accessToken;
  } catch {
    clearSession();
    return null;
  }
}

/**
 * Retry predicate for React Query: retry only transient failures (network blips,
 * 5xx, 429) — never 4xx like 400/403/404 which will not succeed on a replay.
 * Non-ApiError exceptions (bug in a queryFn) are retried once so a flaky render
 * does not permanently strand the screen.
 */
export function shouldRetryQuery(failureCount: number, error: unknown): boolean {
  if (failureCount >= 2) return false;
  if (error instanceof ApiError) {
    return error.status === 0 || error.status >= 500 || error.status === 429;
  }
  return failureCount < 1;
}

api.interceptors.response.use(
  (response) => response,
  async (error: AxiosError<ApiResponse<unknown>>) => {
    const original = error.config as InternalAxiosRequestConfig & { _retry?: boolean };
    const status = error.response?.status ?? 0;

    if (status === 401 && original && !original._retry && !original.url?.includes('/auth/login') && !original.url?.includes('/auth/refresh')) {
      original._retry = true;
      if (!refreshPromise) {
        refreshPromise = refreshAccessToken().finally(() => {
          refreshPromise = null;
        });
      }
      const newToken = await refreshPromise;
      if (newToken) {
        original.headers = original.headers ?? {};
        (original.headers as Record<string, string>).Authorization = `Bearer ${newToken}`;
        return api(original);
      }
      // Refresh failed (or there was no refresh token): drop the dead session so the
      // app falls back to the login screen instead of hammering 401s forever.
      const store = useAuthStore.getState();
      if (store.accessToken || store.refreshToken || store.user) {
        store.clearSession();
      }
    }

    const raw = error.response?.data as ApiResponse<unknown> | string | undefined;
    const payload = raw && typeof raw === 'object' ? raw : undefined;
    const message =
      payload?.message ??
      (status === 0
        ? 'Network error — unable to reach the server. Please check your connection.'
        : status === 429
          ? 'Too many requests — please wait a moment and try again.'
          : status >= 500
            ? `The server is not responding correctly (${status}). It may be restarting — retrying automatically.`
            : 'Something went wrong.');
    const code = payload?.errorCode ?? (status === 0 ? 'NETWORK_ERROR' : 'REQUEST_FAILED');
    return Promise.reject(new ApiError(message, code, status, payload?.data));
  },
);

/** Unwraps the ApiResponse envelope. */
export async function apiGet<T>(url: string, params?: Record<string, unknown>): Promise<T> {
  const res = await api.get<ApiResponse<T>>(url, { params });
  return res.data.data as T;
}

export async function apiPost<T>(url: string, body?: unknown, params?: Record<string, unknown>): Promise<T> {
  const res = await api.post<ApiResponse<T>>(url, body, { params });
  return res.data.data as T;
}

export async function apiPut<T>(url: string, body?: unknown): Promise<T> {
  const res = await api.put<ApiResponse<T>>(url, body);
  return res.data.data as T;
}

export async function apiPatch<T>(url: string, body?: unknown): Promise<T> {
  const res = await api.patch<ApiResponse<T>>(url, body);
  return res.data.data as T;
}

export async function apiDelete<T>(url: string): Promise<T> {
  const res = await api.delete<ApiResponse<T>>(url);
  return res.data.data as T;
}

/** Returns full ApiResponse including message (for toasts). */
export async function apiPostFull<T>(url: string, body?: unknown): Promise<ApiResponse<T>> {
  const res = await api.post<ApiResponse<T>>(url, body);
  return res.data;
}

/** Downloads a binary export (csv/xlsx/pdf) and triggers browser download. */
export async function downloadFile(url: string, params: Record<string, unknown>, fallbackName: string): Promise<void> {
  const res = await api.get(url, { params, responseType: 'blob' });
  const blob = new Blob([res.data]);
  const disposition = res.headers['content-disposition'] as string | undefined;
  let filename = fallbackName;
  if (disposition) {
    const match = /filename="?([^"]+)"?/.exec(disposition);
    if (match) filename = match[1];
  }
  const link = document.createElement('a');
  link.href = URL.createObjectURL(blob);
  link.download = filename;
  document.body.appendChild(link);
  link.click();
  link.remove();
  URL.revokeObjectURL(link.href);
}

export function getErrorMessage(err: unknown): string {
  if (err instanceof ApiError) return err.message;
  if (err instanceof Error) return err.message;
  return 'Something went wrong';
}

// ---------------- Device fingerprint (stable per browser, used by QR session binding) ----------------
export function getDeviceFingerprint(): string {
  try {
    const key = 'b9_device_fp';
    let fp = localStorage.getItem(key);
    if (!fp) {
      const random = new Uint8Array(16);
      crypto.getRandomValues(random);
      fp = Array.from(random, (b) => b.toString(16).padStart(2, '0')).join('');
      localStorage.setItem(key, fp);
    }
    return fp;
  } catch {
    return '';
  }
}

// ---------------- Realtime WebSocket (STOMP over native WebSocket) ----------------
type StompHandler = (payload: unknown) => void;

class StompClient {
  private ws: WebSocket | null = null;
  private subscriptions = new Map<string, Set<StompHandler>>();
  private reconnectTimer: number | null = null;

  connect(): void {
    if (this.ws && (this.ws.readyState === WebSocket.OPEN || this.ws.readyState === WebSocket.CONNECTING)) return;
    const protocol = window.location.protocol === 'https:' ? 'wss:' : 'ws:';
    const url = `${protocol}//${window.location.host}/ws`;
    try {
      const ws = new WebSocket(url);
      this.ws = ws;
      ws.onopen = () => {
        ws.send('CONNECT\naccept-version:1.2\nheart-beat:10000,10000\n\n\u0000');
      };
      ws.onmessage = (event) => {
        const frame = String(event.data);
        if (frame.startsWith('CONNECTED')) {
          // Re-subscribe all topics after (re)connect.
          for (const topic of this.subscriptions.keys()) {
            ws.send(`SUBSCRIBE\nid:sub-${topic}\ndestination:${topic}\n\n\u0000`);
          }
          return;
        }
        if (frame.startsWith('MESSAGE')) {
          const sep = frame.indexOf('\n\n');
          const headers = frame.slice(0, sep);
          const body = frame.slice(sep + 2).replace(/\u0000$/, '');
          const destMatch = /destination:([^\n]+)/.exec(headers);
          if (!destMatch) return;
          const handlers = this.subscriptions.get(destMatch[1].trim());
          if (!handlers) return;
          let parsed: unknown = body;
          try {
            parsed = JSON.parse(body);
          } catch {
            // keep raw string
          }
          handlers.forEach((h) => h(parsed));
        }
      };
      ws.onclose = () => {
        this.ws = null;
        if (this.subscriptions.size > 0) {
          this.reconnectTimer = window.setTimeout(() => this.connect(), 4000);
        }
      };
      ws.onerror = () => {
        // onclose handles reconnect
      };
    } catch {
      // WebSocket unavailable — screens still poll via React Query.
    }
  }

  subscribe(topic: string, handler: StompHandler): () => void {
    if (!this.subscriptions.has(topic)) {
      this.subscriptions.set(topic, new Set());
      if (this.ws && this.ws.readyState === WebSocket.OPEN) {
        this.ws.send(`SUBSCRIBE\nid:sub-${topic}\ndestination:${topic}\n\n\u0000`);
      }
    }
    this.subscriptions.get(topic)!.add(handler);
    this.connect();
    return () => {
      const set = this.subscriptions.get(topic);
      if (!set) return;
      set.delete(handler);
      if (set.size === 0) {
        this.subscriptions.delete(topic);
        if (this.ws && this.ws.readyState === WebSocket.OPEN) {
          this.ws.send(`UNSUBSCRIBE\nid:sub-${topic}\n\n\u0000`);
        }
      }
    };
  }
}

export const stomp = new StompClient();
