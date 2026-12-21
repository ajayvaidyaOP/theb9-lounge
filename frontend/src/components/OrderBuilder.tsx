import { useMemo, useState } from 'react';
import { useMutation, useQuery } from '@tanstack/react-query';
import { clsx } from 'clsx';
import { Minus, Plus, Search, ShoppingBag, Send, Trash2, UtensilsCrossed, X } from 'lucide-react';
import { apiGet, apiPost, getErrorMessage } from '@/lib/api';
import { useUiStore } from '@/stores/uiStore';
import type { FloorPlan, MenuCategory, MenuItem, OrderView, PageResponse, Customer } from '@/types';
import { Badge, Button, Input, Modal, Select, Textarea } from '@/components/ui';
import { money } from '@/lib/format';

interface BuilderLine {
  key: string;
  menuItemId: number;
  name: string;
  variantId?: number;
  variantName?: string;
  unitPrice: number;
  quantity: number;
  addons: { addonId: number; name: string; price: number }[];
  specialInstructions?: string;
  prepStation: string;
}

interface Props {
  existingOrder?: OrderView;
  onClose: () => void;
  onCreated: (order: OrderView) => void;
}

const ORDER_TYPES = [
  { id: 'WAITER_ASSISTED', label: 'Waiter assisted' },
  { id: 'WALK_IN', label: 'Walk-in' },
  { id: 'BAR', label: 'Bar' },
  { id: 'MANAGER', label: 'Manager' },
];

export function OrderBuilder({ existingOrder, onClose, onCreated }: Props) {
  const { success, error: toastError } = useUiStore();
  const [orderType, setOrderType] = useState(existingOrder ? existingOrder.orderType : 'WAITER_ASSISTED');
  const [tableId, setTableId] = useState<string>(existingOrder?.tableId ? String(existingOrder.tableId) : '');
  const [guestCount, setGuestCount] = useState<number>(existingOrder?.guestCount ?? 2);
  const [customerId, setCustomerId] = useState<string>(existingOrder?.customerId ? String(existingOrder.customerId) : '');
  const [instructions, setInstructions] = useState(existingOrder?.specialInstructions ?? '');
  const [activeCategory, setActiveCategory] = useState<number | 'all'>('all');
  const [search, setSearch] = useState('');
  const [cart, setCart] = useState<BuilderLine[]>([]);
  const [itemNotes, setItemNotes] = useState<{ key: string; text: string } | null>(null);

  const { data: plan } = useQuery<FloorPlan>({
    queryKey: ['floor-plan'],
    queryFn: () => apiGet('/floor-plan'),
    enabled: !existingOrder,
  });
  const { data: categories = [] } = useQuery<MenuCategory[]>({
    queryKey: ['menu-categories'],
    queryFn: () => apiGet('/menu/categories', { activeOnly: true }),
  });
  const { data: menuResp } = useQuery<{ items: MenuItem[]; total: number }>({
    queryKey: ['menu-items', 'order-builder'],
    queryFn: () => apiGet('/menu/items', { activeOnly: true }),
  });
  const { data: customersPage } = useQuery<PageResponse<Customer> | null>({
    queryKey: ['customers', 'order-builder'],
    queryFn: () => apiGet<PageResponse<Customer>>('/customers', { page: 0, size: 100 }).catch(() => null),
    enabled: !existingOrder,
  });

  const items = useMemo(() => menuResp?.items ?? [], [menuResp]);
  const filtered = useMemo(() => {
    let list = items.filter((i) => i.isAvailable);
    if (activeCategory !== 'all') list = list.filter((i) => i.categoryId === activeCategory);
    if (search.trim()) {
      const q = search.trim().toLowerCase();
      list = list.filter((i) => i.name.toLowerCase().includes(q));
    }
    return list;
  }, [items, activeCategory, search]);

  const tables = (plan?.tables ?? []).filter((t) => !t.mergedIntoTableId);

  type MenuVariant = NonNullable<MenuItem['variants']>[number];
  function addItem(item: MenuItem, variant?: MenuVariant) {
    const key = `${item.id}-${variant?.id ?? 'base'}`;
    setCart((prev) => {
      const found = prev.find((l) => l.key === key);
      if (found) return prev.map((l) => (l.key === key ? { ...l, quantity: Math.min(50, l.quantity + 1) } : l));
      return [
        ...prev,
        {
          key,
          menuItemId: item.id,
          name: item.name,
          variantId: variant?.id,
          variantName: variant?.name,
          unitPrice: variant?.price ?? item.price,
          quantity: 1,
          addons: [],
          prepStation: item.prepStation,
        },
      ];
    });
  }

  const total = cart.reduce((sum, l) => sum + (l.unitPrice + l.addons.reduce((a, ad) => a + ad.price, 0)) * l.quantity, 0);

  const submit = useMutation({
    mutationFn: async () => {
      const payloadItems = cart.map((l) => ({
        menuItemId: l.menuItemId,
        variantId: l.variantId,
        quantity: l.quantity,
        addons: l.addons.length ? l.addons.map((a) => ({ addonId: a.addonId, quantity: 1 })) : undefined,
        specialInstructions: l.specialInstructions,
      }));
      if (existingOrder) {
        return apiPost<OrderView>(`/orders/${existingOrder.id}/items`, {
          items: payloadItems,
          clientRequestId: `staff-${Date.now()}-${Math.random().toString(36).slice(2, 8)}`,
        });
      }
      return apiPost<OrderView>('/orders', {
        orderType,
        tableId: tableId ? Number(tableId) : undefined,
        customerId: customerId ? Number(customerId) : undefined,
        guestCount,
        specialInstructions: instructions.trim() || undefined,
        clientRequestId: `staff-${Date.now()}-${Math.random().toString(36).slice(2, 8)}`,
        items: payloadItems,
      });
    },
    onSuccess: (order) => {
      success(existingOrder ? 'Items added' : 'Order created', order.orderNumber);
      onCreated(order);
    },
    onError: (err) => toastError('Could not save order', getErrorMessage(err)),
  });

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-3 no-print">
      <div className="absolute inset-0 bg-black/70 backdrop-blur-sm" onClick={onClose} />
      <div className="relative flex h-[92vh] w-full max-w-6xl flex-col overflow-hidden rounded-2xl border border-b9-border bg-b9-surface shadow-2xl">
        <div className="flex items-center justify-between border-b border-b9-border px-5 py-4">
          <div>
            <p className="b9-eyebrow">{existingOrder ? `Adding to ${existingOrder.orderNumber}` : 'New order'}</p>
            <h2 className="font-display text-xl font-semibold text-b9-ivory">{existingOrder ? 'Add items' : 'Build order'}</h2>
          </div>
          <button onClick={onClose} className="rounded-lg p-1.5 text-b9-muted hover:bg-b9-surface2">
            <X className="h-4 w-4" />
          </button>
        </div>

        <div className="grid min-h-0 flex-1 grid-cols-1 lg:grid-cols-[1.6fr_1fr]">
          {/* Menu picker */}
          <div className="flex min-h-0 flex-col border-b border-b9-border lg:border-b-0 lg:border-r">
            <div className="space-y-3 border-b border-b9-border p-4">
              <div className="relative">
                <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-b9-muted" />
                <input className="b9-input pl-9" placeholder="Search the menu…" value={search} onChange={(e) => setSearch(e.target.value)} />
              </div>
              <div className="flex gap-1.5 overflow-x-auto pb-0.5">
                <button
                  onClick={() => setActiveCategory('all')}
                  className={clsx(
                    'shrink-0 rounded-lg border px-3 py-1.5 text-xs font-medium',
                    activeCategory === 'all' ? 'border-b9-gold bg-b9-gold/10 text-b9-gold' : 'border-b9-border text-b9-muted hover:text-b9-ivory',
                  )}
                >
                  All
                </button>
                {categories.map((c) => (
                  <button
                    key={c.id}
                    onClick={() => setActiveCategory(c.id)}
                    className={clsx(
                      'shrink-0 rounded-lg border px-3 py-1.5 text-xs font-medium',
                      activeCategory === c.id ? 'border-b9-gold bg-b9-gold/10 text-b9-gold' : 'border-b9-border text-b9-muted hover:text-b9-ivory',
                    )}
                  >
                    {c.name}
                  </button>
                ))}
              </div>
            </div>

            <div className="min-h-0 flex-1 overflow-y-auto p-4">
              {filtered.length === 0 ? (
                <div className="flex flex-col items-center gap-2 py-16 text-center text-b9-muted">
                  <UtensilsCrossed className="h-6 w-6" />
                  <p className="text-xs">No items match.</p>
                </div>
              ) : (
                <div className="grid gap-2 sm:grid-cols-2">
                  {filtered.map((item) => (
                    <div key={item.id} className="rounded-xl border border-b9-border bg-b9-bg/50 p-3">
                      <div className="flex items-start justify-between gap-2">
                        <div className="min-w-0">
                          <p className="truncate text-sm font-medium text-b9-ivory">{item.name}</p>
                          <div className="mt-1 flex items-center gap-2 text-[11px] text-b9-muted">
                            <span className="font-semibold text-b9-gold">{money(item.price)}</span>
                            {item.isAlcoholic && <span className="text-[10px] uppercase text-b9-gold">Bar</span>}
                            {!item.isAvailable && <Badge status="UNAVAILABLE" />}
                          </div>
                        </div>
                        <button
                          onClick={() => addItem(item)}
                          className="rounded-lg border border-b9-gold/50 bg-b9-gold/10 p-1.5 text-b9-gold transition hover:bg-b9-gold hover:text-b9-bg"
                        >
                          <Plus className="h-3.5 w-3.5" />
                        </button>
                      </div>
                      {(item.variants?.length ?? 0) > 0 && (
                        <div className="mt-2 flex flex-wrap gap-1.5">
                          {item.variants!.filter((v) => v.isActive).map((v) => (
                            <button
                              key={v.id}
                              onClick={() => addItem(item, v)}
                              className="rounded-md border border-b9-border px-2 py-0.5 text-[10px] text-b9-muted transition hover:border-b9-gold/50 hover:text-b9-gold"
                            >
                              {v.name} · {money(v.price)}
                            </button>
                          ))}
                        </div>
                      )}
                    </div>
                  ))}
                </div>
              )}
            </div>
          </div>

          {/* Cart / details */}
          <div className="flex min-h-0 flex-col">
            {!existingOrder && (
              <div className="grid grid-cols-2 gap-3 border-b border-b9-border p-4">
                <Select label="Order type" value={orderType} onChange={(e) => setOrderType(e.target.value)}>
                  {ORDER_TYPES.map((t) => (
                    <option key={t.id} value={t.id}>{t.label}</option>
                  ))}
                </Select>
                <Select label="Table" value={tableId} onChange={(e) => setTableId(e.target.value)}>
                  <option value="">No table (takeaway)</option>
                  {tables.map((t) => (
                    <option key={t.id} value={t.id}>
                      {t.tableNumber} · {t.capacity} seats{t.occupied ? ' · occupied' : ''}
                    </option>
                  ))}
                </Select>
                <Input label="Guests" type="number" min={1} max={50} value={guestCount} onChange={(e) => setGuestCount(Math.max(1, Number(e.target.value)))} />
                <Select label="Customer" value={customerId} onChange={(e) => setCustomerId(e.target.value)}>
                  <option value="">Walk-in guest</option>
                  {(customersPage?.content ?? []).map((c) => (
                    <option key={c.id} value={c.id}>{c.fullName} · {c.mobile}</option>
                  ))}
                </Select>
              </div>
            )}

            <div className="min-h-0 flex-1 overflow-y-auto p-4">
              <p className="b9-eyebrow mb-2 flex items-center gap-2">
                <ShoppingBag className="h-3.5 w-3.5" /> Items ({cart.reduce((n, l) => n + l.quantity, 0)})
              </p>
              {cart.length === 0 ? (
                <div className="rounded-xl border border-dashed border-b9-border px-4 py-10 text-center text-xs text-b9-muted">
                  Tap menu items to add them to this order.
                </div>
              ) : (
                <div className="space-y-2">
                  {cart.map((l) => (
                    <div key={l.key} className="rounded-xl border border-b9-border bg-b9-bg/50 p-3">
                      <div className="flex items-start justify-between gap-2">
                        <div className="min-w-0">
                          <p className="truncate text-sm font-medium text-b9-ivory">
                            {l.name}
                            {l.variantName && <span className="text-b9-muted"> · {l.variantName}</span>}
                          </p>
                          <p className="text-[11px] text-b9-gold">{money(l.unitPrice * l.quantity)}</p>
                        </div>
                        <div className="flex items-center gap-1">
                          <button
                            onClick={() =>
                              setCart((prev) =>
                                prev
                                  .map((x) => (x.key === l.key ? { ...x, quantity: x.quantity - 1 } : x))
                                  .filter((x) => x.quantity > 0),
                              )
                            }
                            className="rounded border border-b9-border p-1 text-b9-muted hover:text-b9-ivory"
                          >
                            <Minus className="h-3 w-3" />
                          </button>
                          <span className="w-6 text-center text-xs font-semibold text-b9-ivory">{l.quantity}</span>
                          <button
                            onClick={() => setCart((prev) => prev.map((x) => (x.key === l.key ? { ...x, quantity: Math.min(50, x.quantity + 1) } : x)))}
                            className="rounded border border-b9-border p-1 text-b9-muted hover:text-b9-ivory"
                          >
                            <Plus className="h-3 w-3" />
                          </button>
                          <button onClick={() => setCart((prev) => prev.filter((x) => x.key !== l.key))} className="ml-1 rounded p-1 text-b9-error hover:bg-b9-error/10">
                            <Trash2 className="h-3 w-3" />
                          </button>
                        </div>
                      </div>
                      <button
                        onClick={() => setItemNotes({ key: l.key, text: l.specialInstructions ?? '' })}
                        className="mt-1 text-[10px] text-b9-muted hover:text-b9-gold"
                      >
                        {l.specialInstructions ? `“${l.specialInstructions}” · edit note` : '+ Add item note'}
                      </button>
                      {itemNotes?.key === l.key && (
                        <div className="mt-2 flex gap-2">
                          <input
                            autoFocus
                            className="b9-input h-8 text-xs"
                            placeholder="e.g. no onion, extra spicy"
                            value={itemNotes.text}
                            onChange={(e) => setItemNotes({ key: l.key, text: e.target.value })}
                            onKeyDown={(e) => {
                              if (e.key === 'Enter') {
                                setCart((prev) => prev.map((x) => (x.key === l.key ? { ...x, specialInstructions: itemNotes.text.trim() || undefined } : x)));
                                setItemNotes(null);
                              }
                            }}
                          />
                          <Button
                            size="sm"
                            onClick={() => {
                              setCart((prev) => prev.map((x) => (x.key === l.key ? { ...x, specialInstructions: itemNotes.text.trim() || undefined } : x)));
                              setItemNotes(null);
                            }}
                          >
                            Save
                          </Button>
                        </div>
                      )}
                    </div>
                  ))}
                </div>
              )}

              {!existingOrder && (
                <div className="mt-3">
                  <Textarea label="Order instructions" placeholder="Celebration, allergies, timing…" value={instructions} onChange={(e) => setInstructions(e.target.value)} />
                </div>
              )}
            </div>

            <div className="border-t border-b9-border p-4">
              <div className="mb-3 flex items-center justify-between text-sm">
                <span className="text-b9-muted">Estimated subtotal</span>
                <span className="text-base font-semibold text-b9-gold">{money(total)}</span>
              </div>
              <Button
                className="w-full"
                size="lg"
                loading={submit.isPending}
                disabled={cart.length === 0}
                icon={<Send className="h-4 w-4" />}
                onClick={() => submit.mutate()}
              >
                {existingOrder ? 'Add items to order' : 'Create order'}
              </Button>
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}
