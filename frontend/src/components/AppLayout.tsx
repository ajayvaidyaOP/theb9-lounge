import { ReactNode, useEffect, useMemo, useState } from 'react';
import { NavLink, useLocation, useNavigate } from 'react-router-dom';
import { clsx } from 'clsx';
import {
  LayoutDashboard, UtensilsCrossed, Grid2x2, CalendarClock, ShoppingBag, ChefHat, Wine,
  ReceiptText, Users, Package, UserCog, BarChart3, Settings, QrCode, Bell, LogOut,
  Menu as MenuIcon, X, Search, ClipboardList, Wallet, MessageSquareHeart, ChevronRight,
  Megaphone, Activity,
} from 'lucide-react';
import { useAuthStore } from '@/stores/authStore';
import { useUiStore } from '@/stores/uiStore';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { apiGet, apiPost, stomp } from '@/lib/api';
import type { NotificationItem } from '@/types';
import { fmtDateTime, smartLabel } from '@/lib/format';
import { Toaster } from './Toaster';

interface NavItem {
  to: string;
  label: string;
  icon: ReactNode;
  permission?: string | string[];
  end?: boolean;
}

interface NavGroup {
  label: string;
  items: NavItem[];
}

const NAV: NavGroup[] = [
  {
    label: 'Overview',
    items: [
      { to: '/', label: 'Dashboard', icon: <LayoutDashboard className="h-[18px] w-[18px]" />, end: true },
      { to: '/tables', label: 'Floor & Tables', icon: <Grid2x2 className="h-[18px] w-[18px]" />, permission: 'FLOOR_VIEW' },
    ],
  },
  {
    label: 'Service',
    items: [
      { to: '/orders', label: 'Orders', icon: <ShoppingBag className="h-[18px] w-[18px]" />, permission: ['ORDER_VIEW', 'ORDER_CREATE'] },
      { to: '/kitchen', label: 'Kitchen Display', icon: <ChefHat className="h-[18px] w-[18px]" />, permission: ['KITCHEN_VIEW', 'KITCHEN_MANAGE'] },
      { to: '/bar', label: 'Bar Display', icon: <Wine className="h-[18px] w-[18px]" />, permission: ['BAR_VIEW', 'BAR_MANAGE'] },
      { to: '/reservations', label: 'Reservations', icon: <CalendarClock className="h-[18px] w-[18px]" />, permission: 'RESERVATION_VIEW' },
    ],
  },
  {
    label: 'Commerce',
    items: [
      { to: '/billing', label: 'Billing & Payments', icon: <ReceiptText className="h-[18px] w-[18px]" />, permission: ['BILLING_MANAGE', 'PAYMENT_MANAGE'] },
      { to: '/cash-register', label: 'Cash Register', icon: <Wallet className="h-[18px] w-[18px]" />, permission: ['CASH_REGISTER_MANAGE', 'EXPENSE_MANAGE'] },
      { to: '/menu', label: 'Menu', icon: <UtensilsCrossed className="h-[18px] w-[18px]" />, permission: 'MENU_VIEW' },
      { to: '/qr-codes', label: 'QR Codes', icon: <QrCode className="h-[18px] w-[18px]" />, permission: 'QR_MANAGE' },
    ],
  },
  {
    label: 'Guests',
    items: [
      { to: '/customers', label: 'Customers & CRM', icon: <Users className="h-[18px] w-[18px]" />, permission: 'CUSTOMER_VIEW' },
      { to: '/campaigns', label: 'Campaigns', icon: <Megaphone className="h-[18px] w-[18px]" />, permission: ['CRM_CAMPAIGN_MANAGE', 'CRM_AUTOMATION_MANAGE'] },
      { to: '/crm-analytics', label: 'Customer Insights', icon: <Activity className="h-[18px] w-[18px]" />, permission: 'CRM_DATA_MANAGE' },
      { to: '/feedback', label: 'Feedback', icon: <MessageSquareHeart className="h-[18px] w-[18px]" />, permission: 'FEEDBACK_VIEW' },
    ],
  },
  {
    label: 'Back Office',
    items: [
      { to: '/inventory', label: 'Inventory & Suppliers', icon: <Package className="h-[18px] w-[18px]" />, permission: ['INVENTORY_VIEW', 'INVENTORY_MANAGE', 'PURCHASE_MANAGE'] },
      { to: '/staff', label: 'Staff & Shifts', icon: <UserCog className="h-[18px] w-[18px]" />, permission: ['USER_VIEW', 'STAFF_VIEW', 'SHIFT_MANAGE'] },
      { to: '/reports', label: 'Reports', icon: <BarChart3 className="h-[18px] w-[18px]" />, permission: ['REPORT_VIEW', 'ANALYTICS_VIEW'] },
      { to: '/audit', label: 'Audit & Logins', icon: <ClipboardList className="h-[18px] w-[18px]" />, permission: 'AUDIT_VIEW' },
      { to: '/settings', label: 'Settings', icon: <Settings className="h-[18px] w-[18px]" />, permission: 'SETTINGS_VIEW' },
    ],
  },
];

export function AppLayout({ children }: { children: ReactNode }) {
  const { user, clearSession, hasPermission, hasAny } = useAuthStore();
  const { sidebarOpen, setSidebarOpen, error: toastError } = useUiStore();
  const navigate = useNavigate();
  const location = useLocation();
  const queryClient = useQueryClient();
  const [notifOpen, setNotifOpen] = useState(false);

  const visibleNav = useMemo(
    () =>
      NAV.map((g) => ({
        ...g,
        items: g.items.filter((i) => {
          if (!i.permission) return true;
          const perms = Array.isArray(i.permission) ? i.permission : [i.permission];
          return hasAny(...perms);
        }),
      })).filter((g) => g.items.length > 0),
    // eslint-disable-next-line react-hooks/exhaustive-deps
    [user, hasPermission],
  );

  // Live notifications (best-effort: polling + websocket)
  const canViewNotifications = hasPermission('NOTIFICATION_VIEW');
  const { data: notificationsData } = useQuery<{ content: NotificationItem[]; unread: number }>({
    queryKey: ['notifications'],
    queryFn: () =>
      apiGet<{ content: NotificationItem[]; unread: number }>('/notifications', { page: 0, size: 30 }).catch(() => ({
        content: [] as NotificationItem[],
        unread: 0,
      })),
    refetchInterval: 30000,
    enabled: canViewNotifications && !!user,
  });
  const notifications = notificationsData?.content ?? [];
  const unreadCount = notificationsData?.unread ?? 0;

  useEffect(() => {
    if (!user) return;
    const off = stomp.subscribe('/topic/notifications', () => {
      queryClient.invalidateQueries({ queryKey: ['notifications'] });
    });
    return off;
  }, [user, queryClient]);

  // Close mobile sidebar on route change
  useEffect(() => {
    setSidebarOpen(false);
    setNotifOpen(false);
  }, [location.pathname, setSidebarOpen]);

  async function handleLogout() {
    try {
      await apiPost('/auth/logout');
    } catch {
      // ignore network failures on logout
    }
    clearSession();
    queryClient.clear();
    navigate('/login');
  }

  async function markAllRead() {
    try {
      await apiPost('/notifications/read-all');
      queryClient.invalidateQueries({ queryKey: ['notifications'] });
    } catch {
      toastError('Could not mark notifications read');
    }
  }

  const initials = (user?.fullName ?? user?.username ?? 'U')
    .split(' ')
    .map((p) => p.charAt(0))
    .slice(0, 2)
    .join('')
    .toUpperCase();

  return (
    <div className="flex min-h-screen bg-b9-bg">
      {/* Sidebar */}
      <aside
        className={clsx(
          'fixed inset-y-0 left-0 z-40 flex w-[260px] flex-col border-r border-b9-border bg-b9-surface/95 backdrop-blur transition-transform lg:translate-x-0 no-print',
          sidebarOpen ? 'translate-x-0' : '-translate-x-full',
        )}
      >
        <div className="flex items-center gap-3 border-b border-b9-border px-5 py-5">
          <div className="flex h-11 w-11 items-center justify-center rounded-xl border border-b9-gold/40 bg-b9-gold/10 font-display text-xl font-bold text-b9-gold">
            B9
          </div>
          <div className="leading-tight">
            <p className="font-display text-lg font-semibold tracking-wide text-b9-ivory">THE B9 LOUNGE</p>
            <p className="text-[10px] uppercase tracking-[0.15em] text-b9-muted">Hospitality OS</p>
          </div>
          <button className="ml-auto rounded-lg p-1 text-b9-muted lg:hidden" onClick={() => setSidebarOpen(false)}>
            <X className="h-4 w-4" />
          </button>
        </div>

        <nav className="flex-1 overflow-y-auto px-3 py-4">
          {visibleNav.map((group) => (
            <div key={group.label} className="mb-4">
              <p className="px-3 pb-1.5 text-[10px] font-semibold uppercase tracking-[0.16em] text-b9-muted/70">{group.label}</p>
              <div className="space-y-0.5">
                {group.items.map((item) => (
                  <NavLink
                    key={item.to}
                    to={item.to}
                    end={item.end}
                    className={({ isActive }) =>
                      clsx(
                        'group flex items-center gap-3 rounded-lg px-3 py-2 text-sm transition',
                        isActive
                          ? 'bg-b9-gold/12 font-medium text-b9-gold'
                          : 'text-b9-ivory/75 hover:bg-b9-surface2 hover:text-b9-ivory',
                      )
                    }
                  >
                    {item.icon}
                    <span className="flex-1 truncate">{item.label}</span>
                    <ChevronRight className="h-3.5 w-3.5 opacity-0 transition group-hover:opacity-50" />
                  </NavLink>
                ))}
              </div>
            </div>
          ))}
        </nav>

        <div className="border-t border-b9-border p-3">
          <div className="flex items-center gap-3 rounded-xl bg-b9-surface2/60 px-3 py-2.5">
            <div className="flex h-9 w-9 items-center justify-center rounded-full bg-b9-gold/15 text-xs font-semibold text-b9-gold">
              {initials}
            </div>
            <div className="min-w-0 flex-1">
              <p className="truncate text-sm font-medium text-b9-ivory">{user?.fullName}</p>
              <p className="truncate text-[11px] text-b9-muted">{user?.roleName ?? smartLabel(user?.roleCode)}</p>
            </div>
            <button onClick={handleLogout} title="Sign out" className="rounded-lg p-1.5 text-b9-muted transition hover:bg-b9-error/15 hover:text-b9-error">
              <LogOut className="h-4 w-4" />
            </button>
          </div>
        </div>
      </aside>

      {sidebarOpen && <div className="fixed inset-0 z-30 bg-black/60 lg:hidden no-print" onClick={() => setSidebarOpen(false)} />}

      {/* Main */}
      <div className="flex min-w-0 flex-1 flex-col lg:pl-[260px]">
        <header className="sticky top-0 z-20 flex h-16 items-center gap-3 border-b border-b9-border bg-b9-bg/85 px-4 backdrop-blur-md lg:px-6 no-print">
          <button className="rounded-lg p-2 text-b9-muted hover:bg-b9-surface2 lg:hidden" onClick={() => setSidebarOpen(true)}>
            <MenuIcon className="h-5 w-5" />
          </button>
          <div className="hidden items-center gap-2 rounded-lg border border-b9-border bg-b9-surface px-3 py-1.5 text-xs text-b9-muted sm:flex">
            <Search className="h-3.5 w-3.5" />
            <span>Press </span>
            <kbd className="rounded border border-b9-border bg-b9-bg px-1.5 py-0.5 text-[10px]">/</kbd>
            <span> to search orders</span>
          </div>
          <div className="ml-auto flex items-center gap-2">
            <div className="hidden text-right sm:block">
              <p className="text-xs font-medium text-b9-ivory">{user?.fullName}</p>
              <p className="text-[10px] uppercase tracking-wider text-b9-gold">{smartLabel(user?.roleCode)}</p>
            </div>
            <div className="relative">
              <button
                onClick={() => setNotifOpen((o) => !o)}
                className="relative rounded-lg border border-b9-border bg-b9-surface p-2 text-b9-muted transition hover:text-b9-ivory"
              >
                <Bell className="h-4 w-4" />
                {unreadCount > 0 && (
                  <span className="absolute -right-1 -top-1 flex h-4 min-w-4 items-center justify-center rounded-full bg-b9-error px-1 text-[9px] font-bold text-white">
                    {unreadCount > 9 ? '9+' : unreadCount}
                  </span>
                )}
              </button>
              {notifOpen && (
                <div className="absolute right-0 mt-2 w-80 overflow-hidden rounded-xl border border-b9-border bg-b9-surface shadow-2xl">
                  <div className="flex items-center justify-between border-b border-b9-border px-4 py-2.5">
                    <span className="text-sm font-semibold text-b9-ivory">Notifications</span>
                    <button onClick={markAllRead} className="text-[11px] text-b9-gold hover:underline">
                      Mark all read
                    </button>
                  </div>
                  <div className="max-h-96 overflow-y-auto">
                    {notifications.length === 0 ? (
                      <p className="px-4 py-8 text-center text-xs text-b9-muted">You're all caught up.</p>
                    ) : (
                      notifications.map((n) => (
                        <div
                          key={n.id}
                          className={clsx(
                            'border-b border-b9-border/60 px-4 py-2.5 text-xs',
                            (!n.isRead || !n.read) && 'bg-b9-gold/[0.04]',
                          )}
                        >
                          <div className="flex items-start justify-between gap-2">
                            <p className="font-medium text-b9-ivory">{n.title}</p>
                            <span className="shrink-0 text-[10px] text-b9-muted">{fmtDateTime(n.createdAt)}</span>
                          </div>
                          <p className="mt-0.5 text-b9-muted">{n.message}</p>
                        </div>
                      ))
                    )}
                  </div>
                </div>
              )}
            </div>
          </div>
        </header>

        <main className="flex-1 p-4 lg:p-6">{children}</main>
      </div>

      <Toaster />
    </div>
  );
}

export function PageHeader({
  eyebrow,
  title,
  subtitle,
  actions,
}: {
  eyebrow?: string;
  title: string;
  subtitle?: string;
  actions?: ReactNode;
}) {
  return (
    <div className="mb-5 flex flex-wrap items-end justify-between gap-3">
      <div>
        {eyebrow && <p className="b9-eyebrow">{eyebrow}</p>}
        <h1 className="font-display text-2xl font-semibold tracking-wide text-b9-ivory lg:text-[28px]">{title}</h1>
        {subtitle && <p className="mt-0.5 text-sm text-b9-muted">{subtitle}</p>}
      </div>
      {actions && <div className="flex flex-wrap items-center gap-2">{actions}</div>}
    </div>
  );
}
