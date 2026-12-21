import { ReactNode, lazy, Suspense } from 'react';
import { Navigate, Route, Routes, useLocation } from 'react-router-dom';
import { useAuthStore } from '@/stores/authStore';
import { AppLayout } from '@/components/AppLayout';
import { PageLoader } from '@/components/ui';
import { LoginPage } from '@/pages/LoginPage';

const DashboardPage = lazy(() => import('@/pages/DashboardPage').then((m) => ({ default: m.DashboardPage })));
const TablesPage = lazy(() => import('@/pages/TablesPage').then((m) => ({ default: m.TablesPage })));
const OrdersPage = lazy(() => import('@/pages/OrdersPage').then((m) => ({ default: m.OrdersPage })));
const KitchenPage = lazy(() => import('@/pages/KitchenPage').then((m) => ({ default: m.KitchenPage })));
const BarPage = lazy(() => import('@/pages/BarPage').then((m) => ({ default: m.BarPage })));
const BillingPage = lazy(() => import('@/pages/BillingPage').then((m) => ({ default: m.BillingPage })));
const MenuPage = lazy(() => import('@/pages/MenuPage').then((m) => ({ default: m.MenuPage })));
const ReservationsPage = lazy(() => import('@/pages/ReservationsPage').then((m) => ({ default: m.ReservationsPage })));
const CustomersPage = lazy(() => import('@/pages/CustomersPage').then((m) => ({ default: m.CustomersPage })));
const CampaignsPage = lazy(() => import('@/pages/CampaignsPage').then((m) => ({ default: m.CampaignsPage })));
const CrmAnalyticsPage = lazy(() => import('@/pages/CrmAnalyticsPage').then((m) => ({ default: m.CrmAnalyticsPage })));
const FeedbackPage = lazy(() => import('@/pages/FeedbackPage').then((m) => ({ default: m.FeedbackPage })));
const InventoryPage = lazy(() => import('@/pages/InventoryPage').then((m) => ({ default: m.InventoryPage })));
const StaffPage = lazy(() => import('@/pages/StaffPage').then((m) => ({ default: m.StaffPage })));
const ReportsPage = lazy(() => import('@/pages/ReportsPage').then((m) => ({ default: m.ReportsPage })));
const SettingsPage = lazy(() => import('@/pages/SettingsPage').then((m) => ({ default: m.SettingsPage })));
const QrCodesPage = lazy(() => import('@/pages/QrCodesPage').then((m) => ({ default: m.QrCodesPage })));
const CashRegisterPage = lazy(() => import('@/pages/CashRegisterPage').then((m) => ({ default: m.CashRegisterPage })));
const AuditPage = lazy(() => import('@/pages/AuditPage').then((m) => ({ default: m.AuditPage })));
const OrderScanPage = lazy(() => import('@/pages/OrderScanPage').then((m) => ({ default: m.OrderScanPage })));
const NotFoundPage = lazy(() => import('@/pages/NotFoundPage').then((m) => ({ default: m.NotFoundPage })));

function RequireAuth({ children, permission }: { children: ReactNode; permission?: string | string[] }) {
  const { accessToken, user, hasAny } = useAuthStore();
  const location = useLocation();
  if (!accessToken || !user) {
    return <Navigate to="/login" state={{ from: location }} replace />;
  }
  if (permission) {
    const perms = Array.isArray(permission) ? permission : [permission];
    if (!hasAny(...perms)) {
      return (
        <AppLayout>
          <div className="b9-card mx-auto mt-16 max-w-md p-8 text-center">
            <p className="b9-eyebrow">Access restricted</p>
            <h2 className="mt-2 font-display text-2xl font-semibold text-b9-ivory">You don't have permission</h2>
            <p className="mt-2 text-sm text-b9-muted">
              Your role ({user.roleName}) does not include access to this module. Contact your administrator if you
              believe this is a mistake.
            </p>
          </div>
        </AppLayout>
      );
    }
  }
  return <AppLayout>{children}</AppLayout>;
}

export default function App() {
  // A session is only usable when we have BOTH the token and the signed-in user.
  // RequireAuth checks both; if /login redirected on the token alone, a persisted
  // state with a token but no user would bounce between / and /login forever.
  const accessToken = useAuthStore((s) => s.accessToken);
  const user = useAuthStore((s) => s.user);
  const signedIn = !!accessToken && !!user;

  return (
    <Suspense fallback={<PageLoader />}>
      <Routes>
        {/* Guest / customer table ordering flow — no staff auth required */}
        <Route path="/order" element={<OrderScanPage />} />
        <Route path="/order/scan" element={<OrderScanPage />} />

        <Route path="/login" element={signedIn ? <Navigate to="/" replace /> : <LoginPage />} />

        {/* Authenticated staff workspace */}
        <Route path="/" element={<RequireAuth permission="DASHBOARD_VIEW"><DashboardPage /></RequireAuth>} />
        {/* Friendly alias: the dashboard lives at "/", but people bookmark /dashboard. */}
        <Route path="/dashboard" element={<Navigate to="/" replace />} />
        <Route path="/tables" element={<RequireAuth permission="FLOOR_VIEW"><TablesPage /></RequireAuth>} />
        <Route path="/orders" element={<RequireAuth permission={['ORDER_VIEW', 'ORDER_CREATE']}><OrdersPage /></RequireAuth>} />
        <Route path="/kitchen" element={<RequireAuth permission={['KITCHEN_VIEW', 'KITCHEN_MANAGE']}><KitchenPage /></RequireAuth>} />
        <Route path="/bar" element={<RequireAuth permission={['BAR_VIEW', 'BAR_MANAGE']}><BarPage /></RequireAuth>} />
        <Route path="/billing" element={<RequireAuth permission={['BILLING_MANAGE', 'PAYMENT_MANAGE']}><BillingPage /></RequireAuth>} />
        <Route path="/menu" element={<RequireAuth permission="MENU_VIEW"><MenuPage /></RequireAuth>} />
        <Route path="/reservations" element={<RequireAuth permission="RESERVATION_VIEW"><ReservationsPage /></RequireAuth>} />
        <Route path="/customers" element={<RequireAuth permission="CUSTOMER_VIEW"><CustomersPage /></RequireAuth>} />
        <Route path="/campaigns" element={<RequireAuth permission={['CRM_CAMPAIGN_MANAGE', 'CRM_AUTOMATION_MANAGE']}><CampaignsPage /></RequireAuth>} />
        <Route path="/crm-analytics" element={<RequireAuth permission="CRM_DATA_MANAGE"><CrmAnalyticsPage /></RequireAuth>} />
        <Route path="/feedback" element={<RequireAuth permission="FEEDBACK_VIEW"><FeedbackPage /></RequireAuth>} />
        <Route path="/inventory" element={<RequireAuth permission={['INVENTORY_VIEW', 'INVENTORY_MANAGE', 'PURCHASE_MANAGE']}><InventoryPage /></RequireAuth>} />
        <Route path="/staff" element={<RequireAuth permission={['USER_VIEW', 'STAFF_VIEW', 'SHIFT_MANAGE']}><StaffPage /></RequireAuth>} />
        <Route path="/reports" element={<RequireAuth permission={['REPORT_VIEW', 'ANALYTICS_VIEW']}><ReportsPage /></RequireAuth>} />
        <Route path="/settings" element={<RequireAuth permission="SETTINGS_VIEW"><SettingsPage /></RequireAuth>} />
        <Route path="/qr-codes" element={<RequireAuth permission="QR_MANAGE"><QrCodesPage /></RequireAuth>} />
        <Route path="/cash-register" element={<RequireAuth permission={['CASH_REGISTER_MANAGE', 'EXPENSE_MANAGE']}><CashRegisterPage /></RequireAuth>} />
        <Route path="/audit" element={<RequireAuth permission="AUDIT_VIEW"><AuditPage /></RequireAuth>} />

        <Route path="*" element={<NotFoundPage />} />
      </Routes>
    </Suspense>
  );
}
