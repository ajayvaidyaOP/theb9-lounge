import { create } from 'zustand';
import { persist } from 'zustand/middleware';
import type { AuthResponse, UserSummary } from '@/types';

interface AuthState {
  accessToken: string | null;
  refreshToken: string | null;
  user: UserSummary | null;
  permissions: string[];
  setSession: (auth: AuthResponse) => void;
  clearSession: () => void;
  hasPermission: (permission: string) => boolean;
  hasAny: (...permissions: string[]) => boolean;
}

/**
 * Auth state. Access + refresh tokens and the signed-in user live in localStorage so a
 * page refresh keeps the session (the backend runs short-lived JWTs + rotating refresh tokens).
 */
export const useAuthStore = create<AuthState>()(
  persist(
    (set, get) => ({
      accessToken: null,
      refreshToken: null,
      user: null,
      permissions: [],
      setSession: (auth) =>
        set({
          accessToken: auth.accessToken,
          refreshToken: auth.refreshToken,
          user: auth.user,
          permissions: auth.permissions ?? [],
        }),
      clearSession: () =>
        set({ accessToken: null, refreshToken: null, user: null, permissions: [] }),
      hasPermission: (permission) => {
        const perms = get().permissions;
        // Owners / super admins hold wildcard access on the backend; mirror that client-side.
        const role = get().user?.roleCode ?? '';
        if (role === 'OWNER' || role === 'SUPER_ADMIN') return true;
        return perms.includes(permission) || perms.includes('PERM_' + permission) || perms.includes('*');
      },
      hasAny: (...permissions) => permissions.some((p) => get().hasPermission(p)),
    }),
    { name: 'b9_auth' },
  ),
);
