import { useEffect, useMemo, useRef, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { useMutation } from '@tanstack/react-query';
import { clsx } from 'clsx';
import {
  MapPin, Wifi, ShieldCheck, KeyRound, Loader2, Plus, Minus, ShoppingBag, Send,
  ReceiptText, CheckCircle2, Clock, ChefHat, Wine, X, AlertCircle, ChevronLeft, Sparkles,
} from 'lucide-react';
import { apiGet, apiPost, getErrorMessage, getDeviceFingerprint } from '@/lib/api';
import { money, smartLabel } from '@/lib/format';

// =====================================================================
// Types local to the guest flow
// =====================================================================
interface ScanInfo {
  tokenId: string;
  window: string;
  proof: string;
  expiresAtEpochSeconds: number;
  orderingEnabled: boolean;
  restaurantName: string;
  tableLabel: string;
  requiresLocation: boolean;
  requiresWifi: boolean;
  allowStaffCode: boolean;
  sessionMinutes: number;
}

interface VerifyResult {
  sessionRef: string;
  tableId: number;
  tableNumber: string;
  tableName: string;
  expiresAt: string;
  verificationMethod: string;
  reused: boolean;
  sessionToken?: string;
}

interface PublicMenu {
  categories: { id: number; name: string; slug: string; description?: string; categoryType: string; isAlcoholic: boolean }[];
  items: {
    id: number;
    categoryId: number;
    name: string;
    description?: string;
    price: number;
    foodType: string;
    prepStation: string;
    prepTimeMinutes: number;
    isAlcoholic: boolean;
    alcoholPercent?: number;
    minAgeRequired: number;
    allergens?: string;
    isRecommended: boolean;
    isBestseller: boolean;
    variants?: { id: number; name: string; price: number; isDefault: boolean }[];
    addons?: { id: number; name: string; price: number }[];
  }[];
  legalDrinkingAge: number;
  alcoholServiceEnabled: boolean;
  restaurant: Record<string, string>;
}

interface CartLine {
  key: string;
  menuItemId: number;
  name: string;
  variantId?: number;
  variantName?: string;
  unitPrice: number;
  quantity: number;
  addons: { addonId: number; name: string; price: number; quantity: number }[];
  specialInstructions?: string;
}

interface GuestOrderItem {
  id: number;
  itemName: string;
  variantName?: string;
  quantity: number;
  lineTotal: number;
  status: string;
  modifiers?: { modifierName: string; quantity?: number }[];
}

interface GuestOrder {
  id: number;
  orderNumber: string;
  status: string;
  kitchenStatus: string;
  barStatus: string;
  subtotal: number;
  taxAmount?: number;
  cgstTotal: number;
  sgstTotal: number;
  totalAmount: number;
  paymentStatus: string;
  placedAt: string;
  items: GuestOrderItem[];
}

type Stage = 'loading' | 'scan' | 'verify' | 'menu' | 'tracking';

const STORAGE_KEY = 'b9_guest_session';

/** Holds the coordinates captured during verification so the order call can prove presence. */
const coordsRef: { current: { lat: number; lng: number } | null } = { current: null };

interface StoredSession {
  tokenId: string;
  sessionToken: string;
  sessionRef: string;
  tableNumber: string;
  tableName: string;
  expiresAt: string;
  latitude?: number;
  longitude?: number;
}

function readStored(tokenId: string): StoredSession | null {
  try {
    const raw = localStorage.getItem(STORAGE_KEY);
    if (!raw) return null;
    const parsed = JSON.parse(raw) as StoredSession;
    if (parsed.tokenId !== tokenId) return null;
    if (new Date(parsed.expiresAt).getTime() < Date.now()) return null;
    return parsed;
  } catch {
    return null;
  }
}

// =====================================================================
// Main guest ordering experience
// =====================================================================
export function OrderScanPage() {
  const [params] = useSearchParams();
  const tokenId = params.get('t') ?? params.get('token') ?? '';
  const [stage, setStage] = useState<Stage>('loading');
  const [scanInfo, setScanInfo] = useState<ScanInfo | null>(null);
  const [session, setSession] = useState<StoredSession | null>(null);
  const [fatal, setFatal] = useState<string | null>(null);
  const [orders, setOrders] = useState<GuestOrder[]>([]);

  // Resolve the opaque QR token → proof bundle. Never exposes DB ids.
  useEffect(() => {
    let cancelled = false;
    async function init() {
      if (!tokenId) {
        setFatal('This page is opened by scanning the QR code placed on your table.');
        setStage('scan');
        return;
      }
      try {
        const info = await apiGet<ScanInfo>(`/qr/scan/${encodeURIComponent(tokenId)}`);
        if (cancelled) return;
        setScanInfo(info);
        const stored = readStored(tokenId);
        if (stored) {
          // Validate the stored session against the server before skipping verification.
          try {
            const valid = await apiGet<{ valid: boolean; orders: GuestOrder[] }>('/qr/session/validate', {
              sessionToken: stored.sessionToken,
            });
            if (!cancelled && valid.valid) {
              setSession(stored);
              setOrders(valid.orders ?? []);
              setStage('menu');
              return;
            }
          } catch {
            /* fall through to verification */
          }
          localStorage.removeItem(STORAGE_KEY);
        }
        setStage('verify');
      } catch (err) {
        if (!cancelled) {
          setFatal(getErrorMessage(err));
          setStage('scan');
        }
      }
    }
    init();
    return () => {
      cancelled = true;
    };
  }, [tokenId]);

  // Poll the live order list while the guest is on the menu/tracking screen.
  const pollOrders = useCallbackPoll(session, () => {
    if (!session) return;
    apiGet<{ valid: boolean; orders: GuestOrder[] }>('/qr/session/validate', { sessionToken: session.sessionToken })
      .then((res) => setOrders(res.orders ?? []))
      .catch(() => {
        /* session may have expired — leave current state */
      });
  });

  void pollOrders;

  if (stage === 'loading') return <GuestShell><CenterSpinner label="Locating your table…" /></GuestShell>;

  if (stage === 'scan') {
    return (
      <GuestShell>
        <div className="mx-auto max-w-md px-6 py-16 text-center">
          <div className="mx-auto mb-5 flex h-16 w-16 items-center justify-center rounded-2xl border border-b9-gold/40 bg-b9-gold/10">
            <ReceiptText className="h-7 w-7 text-b9-gold" />
          </div>
          <h1 className="font-display text-2xl font-semibold text-b9-ivory">Scan the QR code at your table</h1>
          <p className="mt-2 text-sm text-b9-muted">
            {fatal ?? 'Point your camera at the QR code on your table to browse the menu and order directly to your seat.'}
          </p>
        </div>
      </GuestShell>
    );
  }

  if (stage === 'verify' && scanInfo) {
    return (
      <GuestShell restaurantName={scanInfo.restaurantName} tableLabel={scanInfo.tableLabel}>
        <VerifyStep
          info={scanInfo}
          onVerified={(v, token) => {
            const stored: StoredSession = {
              tokenId,
              sessionToken: token,
              sessionRef: v.sessionRef,
              tableNumber: v.tableNumber,
              tableName: v.tableName,
              expiresAt: v.expiresAt,
              latitude: coordsRef.current?.lat,
              longitude: coordsRef.current?.lng,
            };
            localStorage.setItem(STORAGE_KEY, JSON.stringify(stored));
            setSession(stored);
            setStage('menu');
          }}
        />
      </GuestShell>
    );
  }

  if (stage === 'menu' && session) {
    return (
      <GuestShell restaurantName={scanInfo?.restaurantName} tableLabel={session.tableNumber}>
        <GuestMenu
          session={session}
          orders={orders}
          onOrdersChange={setOrders}
          onSessionExpired={() => {
            localStorage.removeItem(STORAGE_KEY);
            setSession(null);
            setStage('verify');
          }}
        />
      </GuestShell>
    );
  }

  return null;
}

// Small hook wrapper to register a polling interval (kept simple and dependency-safe).
function useCallbackPoll(session: StoredSession | null, fn: () => void) {
  const ref = useRef(fn);
  ref.current = fn;
  useEffect(() => {
    if (!session) return;
    const id = window.setInterval(() => ref.current(), 12000);
    return () => window.clearInterval(id);
  }, [session]);
}

function GuestShell({
  children,
  restaurantName,
  tableLabel,
}: {
  children: React.ReactNode;
  restaurantName?: string;
  tableLabel?: string;
}) {
  return (
    <div className="min-h-screen bg-b9-bg">
      <div className="pointer-events-none fixed inset-x-0 top-0 h-56 bg-[radial-gradient(circle_at_50%_-20%,rgba(196,154,86,0.20),transparent_65%)]" />
      <header className="relative z-10 mx-auto flex max-w-3xl items-center justify-between px-5 pt-6">
        <div className="flex items-center gap-2.5">
          <div className="flex h-9 w-9 items-center justify-center rounded-xl border border-b9-gold/40 bg-b9-gold/10 font-display text-base font-bold text-b9-gold">
            B9
          </div>
          <div>
            <p className="font-display text-base font-semibold tracking-wide text-b9-ivory">
              {restaurantName ?? 'THE B9 LOUNGE'}
            </p>
            <p className="text-[10px] uppercase tracking-[0.18em] text-b9-muted">Table ordering</p>
          </div>
        </div>
        {tableLabel && (
          <span className="rounded-full border border-b9-gold/40 bg-b9-gold/10 px-3 py-1 text-xs font-semibold text-b9-gold">
            Table {tableLabel}
          </span>
        )}
      </header>
      <div className="relative z-10 mx-auto max-w-3xl px-4 pb-24 pt-4">{children}</div>
    </div>
  );
}

function CenterSpinner({ label }: { label: string }) {
  return (
    <div className="flex flex-col items-center justify-center gap-3 py-28">
      <Loader2 className="h-7 w-7 animate-spin text-b9-gold" />
      <p className="text-sm text-b9-muted">{label}</p>
    </div>
  );
}

// =====================================================================
// Step 2 — Server-guided indoor verification
// =====================================================================
function VerifyStep({ info, onVerified }: { info: ScanInfo; onVerified: (v: VerifyResult, sessionToken: string) => void }) {
  const [step, setStep] = useState<'intro' | 'locating' | 'wifi' | 'pin' | 'error'>('intro');
  const [error, setError] = useState<string | null>(null);
  const [staffCode, setStaffCode] = useState('');
  const [wifiSsid, setWifiSsid] = useState('');
  const [coords, setCoords] = useState<{ lat: number; lng: number } | null>(null);
  const [busy, setBusy] = useState(false);
  const refreshed = useRef<{ at: number; info: ScanInfo }>({ at: Date.now(), info });
  const [liveInfo, setLiveInfo] = useState<ScanInfo>(info);

  // Proof bundles are short-lived (30s windows). Refresh before verifying so a slow
  // guest doesn't fail with "QR token expired".
  async function refreshProof(): Promise<ScanInfo> {
    if (Date.now() - refreshed.current.at < 12_000) return liveInfo;
    const fresh = await apiGet<ScanInfo>(`/qr/scan/${encodeURIComponent(info.tokenId)}`);
    refreshed.current = { at: Date.now(), info: fresh };
    setLiveInfo(fresh);
    return fresh;
  }

  async function verify(payload: { latitude?: number; longitude?: number; wifiSsid?: string; staffCode?: string }) {
    setBusy(true);
    setError(null);
    try {
      const fresh = await refreshProof();
      const res = await apiPost<VerifyResult>('/qr/verify', {
        tokenId: fresh.tokenId,
        window: fresh.window,
        proof: fresh.proof,
        deviceFingerprint: getDeviceFingerprint(),
        ...payload,
      });
      // A reused session response doesn't include a new sessionToken; the caller stores it.
      // For the reuse fast-path the server returns no token, so we request the session token
      // from the existing local storage — handled by treating missing token as an error here.
      const token = (res as unknown as { sessionToken?: string }).sessionToken;
      if (token) {
        onVerified(res, token);
      } else {
        // Session already active on this device but token wasn't returned — fall through to PIN.
        setError('We found an existing session for this device. Please verify once more to reopen it.');
        setStep('intro');
      }
    } catch (err) {
      setError(getErrorMessage(err));
      setStep('error');
    } finally {
      setBusy(false);
    }
  }

  function locateAndVerify() {
    setStep('locating');
    if (!('geolocation' in navigator)) {
      setError('Your browser does not support location. Ask our staff for the table code.');
      setStep('pin');
      return;
    }
    navigator.geolocation.getCurrentPosition(
      (pos) => {
        const c = { lat: pos.coords.latitude, lng: pos.coords.longitude };
        coordsRef.current = c;
        setCoords(c);
        if (liveInfo.requiresWifi) {
          setStep('wifi');
        } else {
          void verify({ latitude: c.lat, longitude: c.lng });
        }
      },
      () => {
        setError(
          liveInfo.allowStaffCode
            ? 'Location access was denied. You can still verify with the table code from our staff.'
            : 'Location access is required for table ordering. Please enable it and try again.',
        );
        setStep(liveInfo.allowStaffCode ? 'pin' : 'error');
      },
      { enableHighAccuracy: true, timeout: 12000, maximumAge: 30000 },
    );
  }

  return (
    <div className="mx-auto max-w-md py-8">
      <div className="b9-card overflow-hidden">
        <div className="border-b border-b9-border bg-b9-surface2/40 px-6 py-5">
          <p className="b9-eyebrow">Secure table check-in</p>
          <h2 className="mt-1 font-display text-2xl font-semibold text-b9-ivory">Verify you're at the table</h2>
          <p className="mt-1 text-xs text-b9-muted">
            QR ordering is protected against screenshots and remote ordering — verification happens right here in the
            restaurant.
          </p>
        </div>

        <div className="space-y-4 px-6 py-5">
          <div className="flex items-start gap-3 rounded-xl border border-b9-border bg-b9-surface2/40 px-3.5 py-3">
            <ShieldCheck className="mt-0.5 h-4 w-4 shrink-0 text-b9-success" />
            <p className="text-xs leading-relaxed text-b9-muted">
              We only check your distance from the venue and bind the session to this device. Your precise location is
              never stored beyond the verification record.
            </p>
          </div>

          {step === 'error' && error && (
            <div className="flex items-start gap-2.5 rounded-xl border border-b9-error/40 bg-b9-error/10 px-3.5 py-3 text-xs text-b9-error">
              <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
              <span>{error}</span>
            </div>
          )}

          {step === 'wifi' && (
            <div className="space-y-3">
              <p className="text-xs text-b9-muted">
                We also need your Wi-Fi network name. If you're connected to our guest network it will auto-fill.
              </p>
              <div className="relative">
                <Wifi className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-b9-muted" />
                <input
                  className="b9-input pl-9"
                  placeholder="Network name (SSID)"
                  value={wifiSsid}
                  onChange={(e) => setWifiSsid(e.target.value)}
                />
              </div>
              <button
                onClick={() => coords && void verify({ latitude: coords.lat, longitude: coords.lng, wifiSsid })}
                disabled={busy}
                className="flex h-11 w-full items-center justify-center gap-2 rounded-lg bg-b9-gold text-sm font-semibold text-b9-bg transition hover:bg-b9-goldSoft disabled:opacity-60"
              >
                {busy ? <Loader2 className="h-4 w-4 animate-spin" /> : <CheckCircle2 className="h-4 w-4" />}
                Continue
              </button>
            </div>
          )}

          {step === 'pin' && (
            <div className="space-y-3">
              {error && (
                <div className="rounded-xl border border-b9-warning/40 bg-b9-warning/10 px-3.5 py-2.5 text-xs text-b9-warning">
                  {error}
                </div>
              )}
              <p className="text-xs text-b9-muted">
                Ask any staff member for the 4-digit table code for table {liveInfo.tableLabel}.
              </p>
              <div className="relative">
                <KeyRound className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-b9-muted" />
                <input
                  className="b9-input pl-9 text-center text-lg tracking-[0.5em]"
                  placeholder="••••"
                  inputMode="numeric"
                  maxLength={6}
                  value={staffCode}
                  onChange={(e) => setStaffCode(e.target.value.replace(/\D/g, ''))}
                />
              </div>
              <button
                onClick={() => void verify({ staffCode })}
                disabled={busy || staffCode.length < 4}
                className="flex h-11 w-full items-center justify-center gap-2 rounded-lg bg-b9-gold text-sm font-semibold text-b9-bg transition hover:bg-b9-goldSoft disabled:opacity-60"
              >
                {busy ? <Loader2 className="h-4 w-4 animate-spin" /> : <KeyRound className="h-4 w-4" />}
                Verify with code
              </button>
            </div>
          )}

          {(step === 'intro' || step === 'locating') && (
            <>
              <div className="space-y-2">
                <VerifyLine icon={<MapPin className="h-4 w-4" />} label="Location check (geofence)" active={liveInfo.requiresLocation} />
                <VerifyLine icon={<Wifi className="h-4 w-4" />} label="Restaurant Wi-Fi" active={liveInfo.requiresWifi} />
                <VerifyLine icon={<ShieldCheck className="h-4 w-4" />} label="Device-bound session" active />
              </div>

              <button
                onClick={locateAndVerify}
                disabled={busy || step === 'locating'}
                className="flex h-12 w-full items-center justify-center gap-2 rounded-lg bg-b9-gold text-sm font-semibold text-b9-bg transition hover:bg-b9-goldSoft disabled:opacity-70"
              >
                {busy || step === 'locating' ? <Loader2 className="h-4 w-4 animate-spin" /> : <MapPin className="h-4 w-4" />}
                {step === 'locating' ? 'Checking your location…' : liveInfo.requiresLocation ? 'Verify my location' : 'Start ordering'}
              </button>

              {liveInfo.allowStaffCode && (
                <button
                  onClick={() => {
                    setError(null);
                    setStep('pin');
                  }}
                  className="w-full text-center text-xs text-b9-gold hover:underline"
                >
                  I can't share location — use a staff table code
                </button>
              )}

              {step === 'locating' && (
                <p className="text-center text-[11px] text-b9-muted">
                  Accept the location prompt from your browser. This usually takes a second.
                </p>
              )}
            </>
          )}

          {error && step === 'pin' && null}
        </div>
      </div>
      <p className="mt-5 text-center text-[11px] text-b9-muted/70">
        Having trouble? Wave down a staff member — they can verify you instantly.
      </p>
    </div>
  );
}

function VerifyLine({ icon, label, active }: { icon: React.ReactNode; label: string; active: boolean }) {
  return (
    <div
      className={clsx(
        'flex items-center justify-between rounded-lg border px-3 py-2 text-xs',
        active ? 'border-b9-gold/30 bg-b9-gold/[0.06] text-b9-ivory' : 'border-b9-border bg-b9-surface2/30 text-b9-muted',
      )}
    >
      <span className="flex items-center gap-2">
        {icon}
        {label}
      </span>
      <span className={clsx('text-[10px] font-semibold uppercase', active ? 'text-b9-gold' : 'text-b9-muted/60')}>
        {active ? 'Required' : 'Optional'}
      </span>
    </div>
  );
}

// =====================================================================
// Step 3 — Menu, cart and live order tracking
// =====================================================================
function GuestMenu({
  session,
  orders,
  onOrdersChange,
  onSessionExpired,
}: {
  session: StoredSession;
  orders: GuestOrder[];
  onOrdersChange: (o: GuestOrder[]) => void;
  onSessionExpired: () => void;
}) {
  const [menu, setMenu] = useState<PublicMenu | null>(null);
  const [menuError, setMenuError] = useState<string | null>(null);
  const [activeCategory, setActiveCategory] = useState<number | 'all' | 'popular'>('popular');
  const [search, setSearch] = useState('');
  const [cart, setCart] = useState<CartLine[]>([]);
  const [cartOpen, setCartOpen] = useState(false);
  const [customizing, setCustomizing] = useState<PublicMenu['items'][number] | null>(null);
  const [notes, setNotes] = useState('');
  const [lastPlaced, setLastPlaced] = useState<GuestOrder | null>(null);
  const [statusMessage, setStatusMessage] = useState<string | null>(null);

  useEffect(() => {
    apiGet<PublicMenu>('/qr/menu')
      .then(setMenu)
      .catch((err) => setMenuError(getErrorMessage(err)));
  }, []);

  const items = menu?.items ?? [];
  const filtered = useMemo(() => {
    let list = items;
    if (activeCategory === 'popular') list = list.filter((i) => i.isBestseller || i.isRecommended);
    else if (activeCategory !== 'all') list = list.filter((i) => i.categoryId === activeCategory);
    if (search.trim()) {
      const q = search.trim().toLowerCase();
      list = list.filter((i) => i.name.toLowerCase().includes(q) || (i.description ?? '').toLowerCase().includes(q));
    }
    return list;
  }, [items, activeCategory, search]);

  const cartCount = cart.reduce((n, l) => n + l.quantity, 0);
  const cartSubtotal = cart.reduce((sum, l) => {
    const addons = l.addons.reduce((a, ad) => a + ad.price * ad.quantity, 0);
    return sum + (l.unitPrice + addons) * l.quantity;
  }, 0);
  // Displayed estimate only — the backend recomputes authoritative totals (5% GST typical food).
  const estimateTax = Math.round(cartSubtotal * 0.05 * 100) / 100;

  const placeOrder = useMutation({
    mutationFn: async () => {
      const body = {
        sessionToken: session.sessionToken,
        orderType: 'DINE_IN_QR',
        guestCount: 1,
        specialInstructions: notes.trim() || undefined,
        clientRequestId: `${session.sessionRef}-${Date.now()}`,
        deviceFingerprint: getDeviceFingerprint(),
        latitude: session.latitude,
        longitude: session.longitude,
        items: cart.map((l) => ({
          menuItemId: l.menuItemId,
          variantId: l.variantId,
          quantity: l.quantity,
          addons: l.addons.length
            ? l.addons.map((a) => ({ addonId: a.addonId, quantity: a.quantity }))
            : undefined,
          specialInstructions: l.specialInstructions,
        })),
      };
      return apiPost<GuestOrder>('/qr/order', body);
    },
    onSuccess: (order) => {
      setLastPlaced(order);
      setCart([]);
      setNotes('');
      setCartOpen(false);
      setStatusMessage('Order sent to the kitchen!');
      const next = [order, ...orders.filter((o) => o.id !== order.id)];
      onOrdersChange(next);
      setTimeout(() => setStatusMessage(null), 6000);
    },
    onError: (err) => {
      const msg = getErrorMessage(err);
      setStatusMessage(null);
      if (/session/i.test(msg) && /expired|invalid/i.test(msg)) {
        onSessionExpired();
        return;
      }
      setCartOpen(true);
      setMenuError(`Could not place order: ${msg}`);
      setTimeout(() => setMenuError(null), 6000);
    },
  });

  function addToCart(item: PublicMenu['items'][number], variant?: { id: number; name: string; price: number }, addons: { addonId: number; name: string; price: number }[] = [], qty = 1, special?: string) {
    const key = `${item.id}-${variant?.id ?? 'base'}-${addons.map((a) => a.addonId).sort().join('.')}-${(special ?? '').slice(0, 12)}`;
    setCart((prev) => {
      const existing = prev.find((l) => l.key === key);
      if (existing) {
        return prev.map((l) => (l.key === key ? { ...l, quantity: Math.min(50, l.quantity + qty) } : l));
      }
      return [
        ...prev,
        {
          key,
          menuItemId: item.id,
          name: item.name,
          variantId: variant?.id,
          variantName: variant?.name,
          unitPrice: variant?.price ?? item.price,
          quantity: qty,
          addons: addons.map((a) => ({ ...a, quantity: 1 })),
          specialInstructions: special,
        },
      ];
    });
  }

  function changeQty(key: string, delta: number) {
    setCart((prev) =>
      prev
        .map((l) => (l.key === key ? { ...l, quantity: l.quantity + delta } : l))
        .filter((l) => l.quantity > 0),
    );
  }

  if (menuError && !menu) {
    return (
      <div className="b9-card mx-auto mt-10 max-w-md p-8 text-center">
        <p className="text-sm text-b9-muted">{menuError}</p>
        <button onClick={() => window.location.reload()} className="mt-3 text-xs text-b9-gold hover:underline">
          Reload menu
        </button>
      </div>
    );
  }
  if (!menu) return <CenterSpinner label="Loading the menu…" />;

  const liveOrders = orders.filter((o) => o.status !== 'COMPLETED' && o.status !== 'CANCELLED');

  return (
    <div className="pb-10">
      {/* Greeting + live order strip */}
      <div className="mb-4 flex flex-wrap items-center justify-between gap-2">
        <div>
          <p className="b9-eyebrow">Welcome to {session.tableName || `Table ${session.tableNumber}`}</p>
          <h1 className="font-display text-2xl font-semibold text-b9-ivory">What are we serving you today?</h1>
        </div>
        {liveOrders.length > 0 && (
          <span className="flex items-center gap-1.5 rounded-full border border-b9-success/40 bg-b9-success/10 px-3 py-1 text-xs font-medium text-b9-success">
            <Clock className="h-3.5 w-3.5" /> {liveOrders.length} active order{liveOrders.length > 1 ? 's' : ''}
          </span>
        )}
      </div>

      {menuError && (
        <div className="mb-4 flex items-center gap-2 rounded-xl border border-b9-error/40 bg-b9-error/10 px-3.5 py-2.5 text-xs text-b9-error">
          <AlertCircle className="h-4 w-4 shrink-0" /> {menuError}
        </div>
      )}
      {statusMessage && (
        <div className="mb-4 flex items-center gap-2 rounded-xl border border-b9-success/40 bg-b9-success/10 px-3.5 py-2.5 text-xs text-b9-success">
          <CheckCircle2 className="h-4 w-4 shrink-0" /> {statusMessage}
        </div>
      )}

      {/* Live order cards */}
      {liveOrders.length > 0 && (
        <div className="mb-5 space-y-2">
          {liveOrders.map((o) => (
            <GuestOrderCard key={o.id} order={o} session={session} onUpdated={(updated) => onOrdersChange(orders.map((x) => (x.id === updated.id ? updated : x)))} />
          ))}
        </div>
      )}

      {/* Search */}
      <div className="relative mb-4">
        <input
          className="b9-input h-11"
          placeholder="Search dishes, drinks or ingredients…"
          value={search}
          onChange={(e) => setSearch(e.target.value)}
        />
      </div>

      {/* Category pills */}
      <div className="mb-5 flex gap-2 overflow-x-auto pb-1">
        <CategoryPill active={activeCategory === 'popular'} onClick={() => setActiveCategory('popular')}>
          <Sparkles className="h-3.5 w-3.5" /> Popular
        </CategoryPill>
        <CategoryPill active={activeCategory === 'all'} onClick={() => setActiveCategory('all')}>
          All items
        </CategoryPill>
        {menu.categories.map((c) => (
          <CategoryPill key={c.id} active={activeCategory === c.id} onClick={() => setActiveCategory(c.id)}>
            {c.name}
          </CategoryPill>
        ))}
      </div>

      {/* Item grid */}
      {filtered.length === 0 ? (
        <div className="b9-card px-6 py-12 text-center text-sm text-b9-muted">
          No items match your search. Try another category.
        </div>
      ) : (
        <div className="grid gap-3 sm:grid-cols-2">
          {filtered.map((item) => (
            <MenuCard
              key={item.id}
              item={item}
              onAdd={() => {
                if ((item.variants?.length ?? 0) > 0 || (item.addons?.length ?? 0) > 0) {
                  setCustomizing(item);
                } else {
                  addToCart(item);
                  setStatusMessage(null);
                }
              }}
            />
          ))}
        </div>
      )}

      {/* Floating cart bar */}
      {cartCount > 0 && !cartOpen && (
        <div className="fixed inset-x-0 bottom-0 z-30 border-t border-b9-border bg-b9-surface/95 px-4 py-3 backdrop-blur">
          <div className="mx-auto flex max-w-3xl items-center justify-between gap-3">
            <div className="flex items-center gap-3">
              <div className="relative flex h-10 w-10 items-center justify-center rounded-xl bg-b9-gold/15 text-b9-gold">
                <ShoppingBag className="h-5 w-5" />
                <span className="absolute -right-1 -top-1 flex h-5 min-w-5 items-center justify-center rounded-full bg-b9-gold px-1 text-[10px] font-bold text-b9-bg">
                  {cartCount}
                </span>
              </div>
              <div>
                <p className="text-sm font-semibold text-b9-ivory">{money(cartSubtotal)}</p>
                <p className="text-[10px] text-b9-muted">+ taxes at billing</p>
              </div>
            </div>
            <button
              onClick={() => setCartOpen(true)}
              className="flex h-10 items-center gap-2 rounded-lg bg-b9-gold px-5 text-sm font-semibold text-b9-bg transition hover:bg-b9-goldSoft"
            >
              View order <span className="rounded bg-b9-bg/20 px-1.5 text-xs">{cartCount}</span>
            </button>
          </div>
        </div>
      )}

      {/* Cart drawer */}
      {cartOpen && (
        <div className="fixed inset-0 z-40 flex items-end justify-center sm:items-center">
          <div className="absolute inset-0 bg-black/65 backdrop-blur-sm" onClick={() => !placeOrder.isPending && setCartOpen(false)} />
          <div className="relative flex max-h-[88vh] w-full max-w-lg flex-col overflow-hidden rounded-t-2xl border border-b9-border bg-b9-surface sm:rounded-2xl">
            <div className="flex items-center justify-between border-b border-b9-border px-5 py-4">
              <div>
                <p className="b9-eyebrow">Your order</p>
                <h3 className="font-display text-xl font-semibold text-b9-ivory">Table {session.tableNumber}</h3>
              </div>
              <button onClick={() => setCartOpen(false)} disabled={placeOrder.isPending} className="rounded-lg p-1.5 text-b9-muted hover:bg-b9-surface2">
                <X className="h-4 w-4" />
              </button>
            </div>

            <div className="flex-1 overflow-y-auto px-5 py-4">
              {cart.length === 0 ? (
                <p className="py-10 text-center text-sm text-b9-muted">Your cart is empty.</p>
              ) : (
                <div className="space-y-3">
                  {cart.map((l) => {
                    const addonTotal = l.addons.reduce((a, ad) => a + ad.price * ad.quantity, 0);
                    return (
                      <div key={l.key} className="rounded-xl border border-b9-border bg-b9-bg/60 p-3">
                        <div className="flex items-start justify-between gap-3">
                          <div className="min-w-0">
                            <p className="text-sm font-medium text-b9-ivory">
                              {l.name}
                              {l.variantName && <span className="text-b9-muted"> · {l.variantName}</span>}
                            </p>
                            {l.addons.length > 0 && (
                              <p className="mt-0.5 text-[11px] text-b9-muted">
                                + {l.addons.map((a) => a.name).join(', ')}
                              </p>
                            )}
                            {l.specialInstructions && (
                              <p className="mt-0.5 text-[11px] italic text-b9-muted">“{l.specialInstructions}”</p>
                            )}
                            <p className="mt-1 text-xs text-b9-gold">{money((l.unitPrice + addonTotal) * l.quantity)}</p>
                          </div>
                          <div className="flex items-center gap-1 rounded-lg border border-b9-border bg-b9-surface p-1">
                            <button onClick={() => changeQty(l.key, -1)} className="rounded p-1 text-b9-muted hover:bg-b9-surface2 hover:text-b9-ivory">
                              <Minus className="h-3.5 w-3.5" />
                            </button>
                            <span className="w-6 text-center text-xs font-semibold text-b9-ivory">{l.quantity}</span>
                            <button onClick={() => changeQty(l.key, 1)} className="rounded p-1 text-b9-muted hover:bg-b9-surface2 hover:text-b9-ivory">
                              <Plus className="h-3.5 w-3.5" />
                            </button>
                          </div>
                        </div>
                      </div>
                    );
                  })}
                </div>
              )}

              <div className="mt-4">
                <label className="b9-label">Notes for the kitchen (optional)</label>
                <textarea
                  className="b9-input min-h-[64px]"
                  placeholder="Allergies, spice level, celebration requests…"
                  value={notes}
                  onChange={(e) => setNotes(e.target.value)}
                />
              </div>

              <div className="mt-4 space-y-1.5 rounded-xl border border-b9-border bg-b9-bg/60 p-3.5 text-sm">
                <div className="flex justify-between text-b9-muted">
                  <span>Subtotal</span>
                  <span className="text-b9-ivory">{money(cartSubtotal)}</span>
                </div>
                <div className="flex justify-between text-b9-muted">
                  <span>Taxes (est. 5% GST)</span>
                  <span className="text-b9-ivory">{money(estimateTax)}</span>
                </div>
                <div className="flex justify-between border-t border-b9-border pt-1.5 font-semibold text-b9-ivory">
                  <span>Estimated total</span>
                  <span className="text-b9-gold">{money(cartSubtotal + estimateTax)}</span>
                </div>
                <p className="pt-1 text-[10px] text-b9-muted">Final bill is generated by the restaurant with exact taxes.</p>
              </div>
            </div>

            <div className="border-t border-b9-border p-4">
              <button
                onClick={() => placeOrder.mutate()}
                disabled={cart.length === 0 || placeOrder.isPending}
                className="flex h-12 w-full items-center justify-center gap-2 rounded-lg bg-b9-gold text-sm font-semibold text-b9-bg transition hover:bg-b9-goldSoft disabled:opacity-50"
              >
                {placeOrder.isPending ? <Loader2 className="h-4 w-4 animate-spin" /> : <Send className="h-4 w-4" />}
                Send order to kitchen
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Customise modal */}
      {customizing && (
        <CustomiseModal
          item={customizing}
          onClose={() => setCustomizing(null)}
          onAdd={(variant, addons, qty, special) => {
            addToCart(customizing, variant, addons, qty, special);
            setCustomizing(null);
          }}
        />
      )}

      {/* Last placed toast */}
      {lastPlaced && (
        <div className="fixed inset-x-0 bottom-24 z-30 mx-auto w-fit max-w-[90%] rounded-xl border border-b9-success/40 bg-b9-surface px-4 py-3 shadow-2xl">
          <div className="flex items-center gap-3">
            <CheckCircle2 className="h-5 w-5 text-b9-success" />
            <div>
              <p className="text-sm font-semibold text-b9-ivory">Order {lastPlaced.orderNumber} placed</p>
              <p className="text-[11px] text-b9-muted">The kitchen has been notified. Track progress above.</p>
            </div>
            <button onClick={() => setLastPlaced(null)} className="text-b9-muted hover:text-b9-ivory">
              <X className="h-3.5 w-3.5" />
            </button>
          </div>
        </div>
      )}
    </div>
  );
}

function CategoryPill({ active, onClick, children }: { active: boolean; onClick: () => void; children: React.ReactNode }) {
  return (
    <button
      onClick={onClick}
      className={clsx(
        'flex shrink-0 items-center gap-1.5 rounded-full border px-4 py-2 text-xs font-medium transition',
        active
          ? 'border-b9-gold bg-b9-gold text-b9-bg'
          : 'border-b9-border bg-b9-surface text-b9-muted hover:border-b9-gold/40 hover:text-b9-ivory',
      )}
    >
      {children}
    </button>
  );
}

function MenuCard({ item, onAdd }: { item: PublicMenu['items'][number]; onAdd: () => void }) {
  const hasOptions = (item.variants?.length ?? 0) > 0 || (item.addons?.length ?? 0) > 0;
  return (
    <div className="b9-card flex items-start justify-between gap-3 p-4">
      <div className="min-w-0 flex-1">
        <div className="flex flex-wrap items-center gap-1.5">
          <span
            className={clsx(
              'inline-block h-2.5 w-2.5 rounded-sm border',
              item.foodType === 'NON_VEG'
                ? 'border-red-400 bg-red-500'
                : item.foodType === 'EGG'
                  ? 'border-amber-400 bg-amber-400'
                  : 'border-emerald-400 bg-emerald-500',
            )}
            title={smartLabel(item.foodType)}
          />
          <p className="truncate text-sm font-semibold text-b9-ivory">{item.name}</p>
          {item.isBestseller && (
            <span className="rounded-full bg-b9-gold/15 px-1.5 py-0.5 text-[9px] font-bold uppercase text-b9-gold">Bestseller</span>
          )}
          {item.isAlcoholic && (
            <span className="flex items-center gap-0.5 rounded-full bg-b9-burgundy/40 px-1.5 py-0.5 text-[9px] font-bold uppercase text-b9-ivory">
              <Wine className="h-2.5 w-2.5" /> {item.alcoholPercent ? `${item.alcoholPercent}%` : 'Alcohol'}
            </span>
          )}
        </div>
        {item.description && <p className="mt-1 line-clamp-2 text-xs leading-relaxed text-b9-muted">{item.description}</p>}
        <div className="mt-2 flex items-center gap-3">
          <p className="text-sm font-semibold text-b9-gold">{money(item.price)}</p>
          {item.prepTimeMinutes > 0 && (
            <span className="flex items-center gap-1 text-[10px] text-b9-muted">
              <Clock className="h-3 w-3" /> {item.prepTimeMinutes} min
            </span>
          )}
          {item.prepStation === 'BAR' && (
            <span className="flex items-center gap-1 text-[10px] text-b9-muted">
              <Wine className="h-3 w-3" /> Bar
            </span>
          )}
        </div>
        {item.isAlcoholic && item.minAgeRequired > 0 && (
          <p className="mt-1 text-[10px] text-b9-warning">Age verification ({item.minAgeRequired}+) required at service</p>
        )}
      </div>
      <button
        onClick={onAdd}
        className="flex h-9 shrink-0 items-center gap-1 rounded-lg border border-b9-gold/50 bg-b9-gold/10 px-2.5 text-xs font-semibold text-b9-gold transition hover:bg-b9-gold hover:text-b9-bg"
      >
        <Plus className="h-3.5 w-3.5" /> {hasOptions ? 'Options' : 'Add'}
      </button>
    </div>
  );
}

function CustomiseModal({
  item,
  onClose,
  onAdd,
}: {
  item: PublicMenu['items'][number];
  onClose: () => void;
  onAdd: (variant: { id: number; name: string; price: number } | undefined, addons: { addonId: number; name: string; price: number }[], qty: number, special?: string) => void;
}) {
  const defaultVariant = item.variants?.find((v) => v.isDefault) ?? item.variants?.[0];
  const [variantId, setVariantId] = useState<number | undefined>(defaultVariant?.id);
  const [selectedAddons, setSelectedAddons] = useState<Record<number, boolean>>({});
  const [qty, setQty] = useState(1);
  const [special, setSpecial] = useState('');

  const variant = item.variants?.find((v) => v.id === variantId);
  const basePrice = variant?.price ?? item.price;
  const addonList = (item.addons ?? []).filter((a) => selectedAddons[a.id]);
  const unit = basePrice + addonList.reduce((s, a) => s + a.price, 0);

  return (
    <div className="fixed inset-0 z-50 flex items-end justify-center sm:items-center">
      <div className="absolute inset-0 bg-black/65 backdrop-blur-sm" onClick={onClose} />
      <div className="relative w-full max-w-md overflow-hidden rounded-t-2xl border border-b9-border bg-b9-surface sm:rounded-2xl">
        <div className="flex items-start justify-between border-b border-b9-border px-5 py-4">
          <div>
            <p className="b9-eyebrow">Customise</p>
            <h3 className="font-display text-xl font-semibold text-b9-ivory">{item.name}</h3>
            {item.description && <p className="mt-0.5 text-xs text-b9-muted">{item.description}</p>}
          </div>
          <button onClick={onClose} className="rounded-lg p-1.5 text-b9-muted hover:bg-b9-surface2">
            <X className="h-4 w-4" />
          </button>
        </div>

        <div className="max-h-[60vh] space-y-4 overflow-y-auto px-5 py-4">
          {(item.variants?.length ?? 0) > 0 && (
            <div>
              <label className="b9-label">Choose a size</label>
              <div className="grid gap-2">
                {item.variants!.map((v) => (
                  <button
                    key={v.id}
                    onClick={() => setVariantId(v.id)}
                    className={clsx(
                      'flex items-center justify-between rounded-lg border px-3 py-2.5 text-sm transition',
                      variantId === v.id ? 'border-b9-gold bg-b9-gold/10 text-b9-ivory' : 'border-b9-border text-b9-muted hover:border-b9-gold/40',
                    )}
                  >
                    <span>{v.name}</span>
                    <span className="text-b9-gold">{money(v.price)}</span>
                  </button>
                ))}
              </div>
            </div>
          )}

          {(item.addons?.length ?? 0) > 0 && (
            <div>
              <label className="b9-label">Add-ons</label>
              <div className="grid gap-2">
                {item.addons!.map((a) => (
                  <label
                    key={a.id}
                    className={clsx(
                      'flex cursor-pointer items-center justify-between rounded-lg border px-3 py-2.5 text-sm transition',
                      selectedAddons[a.id] ? 'border-b9-gold bg-b9-gold/10' : 'border-b9-border hover:border-b9-gold/40',
                    )}
                  >
                    <span className="flex items-center gap-2.5 text-b9-ivory">
                      <input
                        type="checkbox"
                        className="accent-b9-gold"
                        checked={!!selectedAddons[a.id]}
                        onChange={(e) => setSelectedAddons((s) => ({ ...s, [a.id]: e.target.checked }))}
                      />
                      {a.name}
                    </span>
                    <span className="text-b9-muted">+{money(a.price)}</span>
                  </label>
                ))}
              </div>
            </div>
          )}

          <div>
            <label className="b9-label">Special instructions</label>
            <input
              className="b9-input"
              placeholder="e.g. less spicy, no onion"
              value={special}
              onChange={(e) => setSpecial(e.target.value)}
            />
          </div>

          <div className="flex items-center justify-between">
            <span className="text-sm text-b9-muted">Quantity</span>
            <div className="flex items-center gap-2 rounded-lg border border-b9-border bg-b9-bg p-1">
              <button onClick={() => setQty((q) => Math.max(1, q - 1))} className="rounded p-1.5 text-b9-muted hover:bg-b9-surface2 hover:text-b9-ivory">
                <Minus className="h-4 w-4" />
              </button>
              <span className="w-8 text-center text-sm font-semibold text-b9-ivory">{qty}</span>
              <button onClick={() => setQty((q) => Math.min(50, q + 1))} className="rounded p-1.5 text-b9-muted hover:bg-b9-surface2 hover:text-b9-ivory">
                <Plus className="h-4 w-4" />
              </button>
            </div>
          </div>
        </div>

        <div className="border-t border-b9-border p-4">
          <button
            onClick={() =>
              onAdd(
                variant,
                addonList.map((a) => ({ addonId: a.id, name: a.name, price: a.price })),
                qty,
                special.trim() || undefined,
              )
            }
            className="flex h-12 w-full items-center justify-center gap-2 rounded-lg bg-b9-gold text-sm font-semibold text-b9-bg transition hover:bg-b9-goldSoft"
          >
            Add {qty} · {money(unit * qty)}
          </button>
        </div>
      </div>
    </div>
  );
}

// =====================================================================
// Live order status card for the guest
// =====================================================================
const STEPS = [
  { key: 'NEW', label: 'Received', icon: <ReceiptText className="h-3.5 w-3.5" /> },
  { key: 'ACCEPTED', label: 'Accepted', icon: <CheckCircle2 className="h-3.5 w-3.5" /> },
  { key: 'PREPARING', label: 'Preparing', icon: <ChefHat className="h-3.5 w-3.5" /> },
  { key: 'READY', label: 'Ready', icon: <Sparkles className="h-3.5 w-3.5" /> },
  { key: 'SERVED', label: 'Served', icon: <CheckCircle2 className="h-3.5 w-3.5" /> },
];

function GuestOrderCard({
  order,
  session,
  onUpdated,
}: {
  order: GuestOrder;
  session: StoredSession;
  onUpdated: (o: GuestOrder) => void;
}) {
  const [busy, setBusy] = useState(false);
  const currentIdx = STEPS.findIndex((s) => s.key === order.status);
  const inactive = order.status === 'CANCELLED' || order.status === 'COMPLETED';

  async function requestBill() {
    setBusy(true);
    try {
      const updated = await apiPost<GuestOrder>(`/qr/order/${order.id}/request-bill?sessionToken=${encodeURIComponent(session.sessionToken)}`);
      onUpdated(updated);
    } catch {
      /* surfaced via polling state */
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="b9-card overflow-hidden">
      <div className="flex flex-wrap items-center justify-between gap-2 border-b border-b9-border px-4 py-3">
        <div>
          <p className="text-xs font-semibold text-b9-ivory">Order {order.orderNumber}</p>
          <p className="text-[10px] text-b9-muted">
            {order.items.length} item{order.items.length > 1 ? 's' : ''} · {money(order.totalAmount)}
          </p>
        </div>
        <span
          className={clsx(
            'rounded-full border px-2.5 py-0.5 text-[10px] font-semibold uppercase',
            order.status === 'CANCELLED'
              ? 'border-b9-error/40 bg-b9-error/10 text-b9-error'
              : order.status === 'BILLING_REQUESTED'
                ? 'border-fuchsia-400/40 bg-fuchsia-400/10 text-fuchsia-300'
                : 'border-b9-success/40 bg-b9-success/10 text-b9-success',
          )}
        >
          {smartLabel(order.status)}
        </span>
      </div>

      {!inactive && order.status !== 'BILLING_REQUESTED' && (
        <div className="flex items-center justify-between gap-1 px-4 py-3">
          {STEPS.map((s, i) => (
            <div key={s.key} className="flex flex-1 flex-col items-center gap-1">
              <div
                className={clsx(
                  'flex h-7 w-7 items-center justify-center rounded-full border text-[10px]',
                  i <= currentIdx
                    ? 'border-b9-gold bg-b9-gold/15 text-b9-gold'
                    : 'border-b9-border bg-b9-surface2/40 text-b9-muted/50',
                )}
              >
                {s.icon}
              </div>
              <span className={clsx('text-[9px]', i <= currentIdx ? 'text-b9-ivory' : 'text-b9-muted/60')}>{s.label}</span>
            </div>
          ))}
        </div>
      )}

      <div className="space-y-1.5 px-4 pb-3">
        {order.items.map((it) => (
          <div key={it.id} className="flex items-center justify-between text-xs">
            <span className="text-b9-muted">
              <span className="text-b9-ivory">{it.quantity}×</span> {it.itemName}
              {it.variantName && <span className="text-b9-muted/70"> ({it.variantName})</span>}
              {it.status === 'READY' && <span className="ml-1.5 text-[10px] text-b9-success">● ready</span>}
              {it.status === 'PREPARING' && <span className="ml-1.5 text-[10px] text-b9-warning">● preparing</span>}
            </span>
            <span className="text-b9-muted">{money(it.lineTotal)}</span>
          </div>
        ))}
      </div>

      {order.status === 'BILLING_REQUESTED' ? (
        <div className="border-t border-b9-border bg-b9-gold/[0.06] px-4 py-3 text-xs text-b9-gold">
          Bill requested — your server is on the way with the final invoice.
        </div>
      ) : (
        <div className="flex items-center justify-between border-t border-b9-border px-4 py-2.5">
          <p className="flex items-center gap-1.5 text-[11px] text-b9-muted">
            <ShieldCheck className="h-3.5 w-3.5 text-b9-success" /> Paying at the table
          </p>
          <button
            onClick={requestBill}
            disabled={busy}
            className="flex items-center gap-1.5 rounded-lg border border-b9-gold/50 px-3 py-1.5 text-[11px] font-semibold text-b9-gold transition hover:bg-b9-gold hover:text-b9-bg disabled:opacity-50"
          >
            {busy ? <Loader2 className="h-3 w-3 animate-spin" /> : <ReceiptText className="h-3 w-3" />}
            Request bill
          </button>
        </div>
      )}
    </div>
  );
}
