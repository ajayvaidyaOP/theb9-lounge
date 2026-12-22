import { useMemo, useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { clsx } from 'clsx';
import {
  Package, Plus, Search, RefreshCw, AlertTriangle, TrendingDown, TrendingUp, Truck, ClipboardList,
  Warehouse, ReceiptText, ArrowUpDown,
} from 'lucide-react';
import { apiGet, apiPost, apiPut, getErrorMessage } from '@/lib/api';
import { useAuthStore } from '@/stores/authStore';
import { useUiStore } from '@/stores/uiStore';
import type { InventoryItem, PageResponse, PurchaseOrder, StockMovement, Supplier } from '@/types';
import { PageHeader } from '@/components/AppLayout';
import { Badge, Button, Card, EmptyState, Input, Modal, PageLoader, Select, StatCard, Tabs, Textarea, LoadErrorCard } from '@/components/ui';
import { fmtDate, fmtDateTime, money, num, smartLabel } from '@/lib/format';

type Tab = 'items' | 'movements' | 'suppliers' | 'purchase-orders';

const CATEGORIES = ['FOOD_INGREDIENT', 'BEVERAGE', 'ALCOHOL', 'PACKAGING', 'CLEANING', 'CONSUMABLE', 'OTHER'];
const AREAS = ['KITCHEN', 'BAR', 'STORE', 'COLD_ROOM'];
const UNITS = ['KG', 'GM', 'LITRE', 'ML', 'PIECE', 'PLATE', 'BOTTLE', 'PACKET', 'BOX'];

export function InventoryPage() {
  const queryClient = useQueryClient();
  const { hasPermission } = useAuthStore();
  const { success, error: toastError } = useUiStore();
  const [tab, setTab] = useState<Tab>('items');
  const [q, setQ] = useState('');
  const [lowOnly, setLowOnly] = useState(false);
  const [showItemForm, setShowItemForm] = useState<InventoryItem | 'new' | null>(null);
  const [adjustFor, setAdjustFor] = useState<InventoryItem | null>(null);
  const [showSupplierForm, setShowSupplierForm] = useState<Supplier | 'new' | null>(null);
  const [showPoForm, setShowPoForm] = useState(false);

  const canManageItems = hasPermission('INVENTORY_MANAGE');
  const canPurchase = hasPermission('PURCHASE_MANAGE');
  const canManageSuppliers = hasPermission('SUPPLIER_MANAGE');
  // The suppliers / purchase-order endpoints require SUPPLIER_VIEW or PURCHASE_MANAGE;
  // showing the tabs to other roles made them open on a 403 error.
  const canViewSuppliers = hasPermission('SUPPLIER_VIEW') || canPurchase;

  const { data: itemsResp, isLoading, isError: itemsError, refetch: refetchItems, isFetching: fetchingItems } = useQuery<{
    content: InventoryItem[];
    totalElements: number;
    totalStockValue: number;
    kitchenValue: number;
    barValue: number;
    lowStockCount: number;
  }>({
    queryKey: ['inventory-items', q, lowOnly],
    queryFn: () =>
      apiGet('/inventory/items', {
        page: 0,
        size: 200,
        ...(q.trim() ? { q: q.trim() } : {}),
        ...(lowOnly ? { lowStockOnly: true } : {}),
      }),
    enabled: tab === 'items',
    refetchInterval: (q) => (q.state.status === 'error' ? 4000 : false),
  });

  const { data: movementsPage } = useQuery<PageResponse<StockMovement>>({
    queryKey: ['inventory-movements'],
    queryFn: () => apiGet('/inventory/movements', { page: 0, size: 100 }),
    enabled: tab === 'movements',
  });

  const { data: suppliers = [] } = useQuery<Supplier[]>({
    queryKey: ['suppliers'],
    queryFn: () => apiGet('/suppliers'),
    enabled: canViewSuppliers && (tab === 'suppliers' || tab === 'purchase-orders' || showPoForm),
  });

  const { data: pos = [] } = useQuery<PurchaseOrder[]>({
    queryKey: ['purchase-orders'],
    queryFn: () => apiGet('/purchase-orders', { page: 0, size: 100 }).then((r: unknown) => {
      // endpoint returns a page wrapper or list
      if (Array.isArray(r)) return r as PurchaseOrder[];
      const page = r as { content?: PurchaseOrder[] };
      return page.content ?? [];
    }),
    enabled: canViewSuppliers && tab === 'purchase-orders',
  });

  const items = itemsResp?.content ?? [];

  const adjust = useMutation({
    mutationFn: ({ id, type, quantity, reason }: { id: number; type: string; quantity: number; reason: string }) =>
      apiPost(`/inventory/items/${id}/adjust`, { type, quantity, reason }),
    onSuccess: () => {
      success('Stock adjusted');
      setAdjustFor(null);
      queryClient.invalidateQueries({ queryKey: ['inventory-items'] });
      queryClient.invalidateQueries({ queryKey: ['inventory-movements'] });
    },
    onError: (err) => toastError('Adjustment failed', getErrorMessage(err)),
  });

  const poStatus = useMutation({
    mutationFn: ({ id, status }: { id: number; status: string }) => apiPost(`/purchase-orders/${id}/status?status=${status}`),
    onSuccess: () => {
      success('Purchase order updated');
      queryClient.invalidateQueries({ queryKey: ['purchase-orders'] });
    },
    onError: (err) => toastError('Update failed', getErrorMessage(err)),
  });

  return (
    <>
      <PageHeader
        eyebrow="Back office"
        title="Inventory & Procurement"
        subtitle="Stock levels, recipe deductions, suppliers and purchase orders"
        actions={
          <>
            <Button variant="ghost" size="sm" icon={<RefreshCw className="h-4 w-4" />} onClick={() => queryClient.invalidateQueries({ queryKey: ['inventory-items'] })}>
              Refresh
            </Button>
            {tab === 'items' && canManageItems && (
              <Button size="sm" icon={<Plus className="h-4 w-4" />} onClick={() => setShowItemForm('new')}>Add item</Button>
            )}
            {tab === 'suppliers' && canManageSuppliers && (
              <Button size="sm" icon={<Plus className="h-4 w-4" />} onClick={() => setShowSupplierForm('new')}>Add supplier</Button>
            )}
            {tab === 'purchase-orders' && canPurchase && (
              <Button size="sm" icon={<Plus className="h-4 w-4" />} onClick={() => setShowPoForm(true)}>New purchase order</Button>
            )}
          </>
        }
      />

      {tab === 'items' && (
        <div className="mb-4 grid gap-3 sm:grid-cols-2 xl:grid-cols-4">
          <StatCard label="Total stock value" value={money(itemsResp?.totalStockValue ?? 0, { compact: true })} icon={<Warehouse className="h-5 w-5" />} accent="gold" />
          <StatCard label="Kitchen stock" value={money(itemsResp?.kitchenValue ?? 0, { compact: true })} icon={<Package className="h-5 w-5" />} />
          <StatCard label="Bar stock" value={money(itemsResp?.barValue ?? 0, { compact: true })} icon={<Package className="h-5 w-5" />} accent="blue" />
          <StatCard label="Low stock items" value={num(itemsResp?.lowStockCount ?? 0)} sub="At or below reorder level" icon={<AlertTriangle className="h-5 w-5" />} accent={itemsResp?.lowStockCount ? 'red' : 'green'} />
        </div>
      )}

      <Tabs
        tabs={
          [
            { id: 'items', label: 'Stock Items' },
            { id: 'movements', label: 'Movements' },
            ...(canViewSuppliers
              ? [
                  { id: 'suppliers', label: 'Suppliers' },
                  { id: 'purchase-orders', label: 'Purchase Orders' },
                ]
              : []),
          ] as { id: Tab; label: string }[]
        }
        value={tab}
        onChange={setTab}
      />

      <div className="mt-4">
        {tab === 'items' && (
          <>
            <div className="mb-4 flex flex-wrap gap-2">
              <div className="relative min-w-[220px] flex-1">
                <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-b9-muted" />
                <input className="b9-input pl-9" placeholder="Search item name or SKU…" value={q} onChange={(e) => setQ(e.target.value)} />
              </div>
              <Button variant={lowOnly ? 'primary' : 'secondary'} size="sm" onClick={() => setLowOnly((v) => !v)}>
                {lowOnly ? 'Showing low stock' : 'Low stock only'}
              </Button>
            </div>

            {isLoading ? (
              <PageLoader />
            ) : !itemsResp && itemsError ? (
              <LoadErrorCard
                title="Inventory is taking a moment to load"
                message={getErrorMessage(itemsError)}
                retrying={fetchingItems}
                onRetry={() => refetchItems()}
              />
            ) : (
              <Card>
                {items.length === 0 ? (
                  <EmptyState title="No inventory items" hint="Add stock items to begin tracking." icon={<Package className="h-6 w-6" />} />
                ) : (
                  <div className="overflow-x-auto">
                    <table className="b9-table">
                      <thead>
                        <tr>
                          <th>Item</th>
                          <th>Category</th>
                          <th>Location</th>
                          <th>On hand</th>
                          <th>Reorder at</th>
                          <th>Unit cost</th>
                          <th>Value</th>
                          <th />
                        </tr>
                      </thead>
                      <tbody>
                        {items.map((it) => {
                          const low = Number(it.currentStock) <= Number(it.reorderLevel);
                          return (
                            <tr key={it.id}>
                              <td>
                                <p className="font-medium text-b9-ivory">{it.name}</p>
                                <p className="text-[10px] text-b9-muted">{it.sku}</p>
                              </td>
                              <td className="text-xs text-b9-muted">{smartLabel(it.category)}</td>
                              <td className="text-xs text-b9-muted">{smartLabel(it.storageArea)}</td>
                              <td>
                                <span className={clsx('text-sm font-medium', low ? 'text-b9-error' : 'text-b9-ivory')}>
                                  {Number(it.currentStock).toFixed(2)} {it.unit.toLowerCase()}
                                </span>
                              </td>
                              <td className="text-xs text-b9-muted">{Number(it.reorderLevel).toFixed(2)}</td>
                              <td className="text-xs text-b9-muted">{money(it.unitCost)}</td>
                              <td className="text-xs text-b9-gold">{money(Number(it.currentStock) * Number(it.unitCost))}</td>
                              <td>
                                {canManageItems && (
                                  <div className="flex gap-1">
                                    <Button size="sm" variant="secondary" onClick={() => setAdjustFor(it)}>Adjust</Button>
                                    <Button size="sm" variant="ghost" onClick={() => setShowItemForm(it)}>Edit</Button>
                                  </div>
                                )}
                              </td>
                            </tr>
                          );
                        })}
                      </tbody>
                    </table>
                  </div>
                )}
              </Card>
            )}
          </>
        )}

        {tab === 'movements' && (
          <Card>
            {(movementsPage?.content ?? []).length === 0 ? (
              <EmptyState title="No stock movements recorded yet" icon={<ArrowUpDown className="h-6 w-6" />} />
            ) : (
              <div className="overflow-x-auto">
                <table className="b9-table">
                  <thead>
                    <tr>
                      <th>Type</th>
                      <th>Quantity</th>
                      <th>Balance after</th>
                      <th>Reference</th>
                      <th>Reason</th>
                      <th>When</th>
                    </tr>
                  </thead>
                  <tbody>
                    {movementsPage!.content.map((m) => (
                      <tr key={m.id}>
                        <td>
                          <span className="flex items-center gap-1.5 text-xs">
                            {['PURCHASE', 'RETURN', 'TRANSFER_IN', 'OPENING'].includes(m.movementType) ? (
                              <TrendingUp className="h-3.5 w-3.5 text-b9-success" />
                            ) : (
                              <TrendingDown className="h-3.5 w-3.5 text-b9-error" />
                            )}
                            {smartLabel(m.movementType)}
                          </span>
                        </td>
                        <td className="text-xs">{Number(m.quantity).toFixed(2)}</td>
                        <td className="text-xs text-b9-muted">{Number(m.balanceAfter).toFixed(2)}</td>
                        <td className="text-xs text-b9-muted">{m.referenceType ? `${smartLabel(m.referenceType)} #${m.referenceId ?? '—'}` : '—'}</td>
                        <td className="max-w-[200px] truncate text-xs text-b9-muted">{m.reason ?? '—'}</td>
                        <td className="text-xs text-b9-muted">{fmtDateTime(m.createdAt)}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </Card>
        )}

        {tab === 'suppliers' && (
          <Card>
            {suppliers.length === 0 ? (
              <EmptyState title="No suppliers" hint="Add suppliers to raise purchase orders." icon={<Truck className="h-6 w-6" />} />
            ) : (
              <div className="overflow-x-auto">
                <table className="b9-table">
                  <thead>
                    <tr>
                      <th>Supplier</th>
                      <th>Contact</th>
                      <th>Category</th>
                      <th>Pending payable</th>
                      <th>Status</th>
                      <th />
                    </tr>
                  </thead>
                  <tbody>
                    {suppliers.map((s) => (
                      <tr key={s.id}>
                        <td>
                          <p className="font-medium text-b9-ivory">{s.name}</p>
                          <p className="text-[10px] text-b9-muted">{s.supplierCode}</p>
                        </td>
                        <td className="text-xs text-b9-muted">
                          {s.contactPerson ?? '—'}
                          {s.phone ? ` · ${s.phone}` : ''}
                        </td>
                        <td className="text-xs text-b9-muted">{s.category ?? '—'}</td>
                        <td className="text-xs text-b9-gold">{money(s.pendingPayable ?? 0)}</td>
                        <td><Badge status={s.isActive ? 'ACTIVE' : 'DISABLED'} /></td>
                        <td>
                          {canManageSuppliers && (
                            <Button size="sm" variant="ghost" onClick={() => setShowSupplierForm(s)}>Edit</Button>
                          )}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </Card>
        )}

        {tab === 'purchase-orders' && (
          <Card>
            {pos.length === 0 ? (
              <EmptyState title="No purchase orders" hint="Raise a PO to a supplier to restock." icon={<ClipboardList className="h-6 w-6" />} />
            ) : (
              <div className="overflow-x-auto">
                <table className="b9-table">
                  <thead>
                    <tr>
                      <th>PO</th>
                      <th>Supplier</th>
                      <th>Order date</th>
                      <th>Total</th>
                      <th>Paid</th>
                      <th>Status</th>
                      <th />
                    </tr>
                  </thead>
                  <tbody>
                    {pos.map((po) => (
                      <tr key={po.id}>
                        <td className="font-medium text-b9-ivory">{po.poNumber}</td>
                        <td className="text-xs text-b9-muted">{po.supplierName ?? `#${po.supplierId}`}</td>
                        <td className="text-xs text-b9-muted">{fmtDate(po.orderDate)}</td>
                        <td className="text-sm text-b9-gold">{money(po.totalAmount)}</td>
                        <td className="text-xs text-b9-muted">{money(po.paidAmount)}</td>
                        <td><Badge status={po.status} /></td>
                        <td>
                          {canPurchase && po.status === 'DRAFT' && (
                            <Button size="sm" variant="secondary" loading={poStatus.isPending} onClick={() => poStatus.mutate({ id: po.id, status: 'ORDERED' })}>
                              Send to supplier
                            </Button>
                          )}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </Card>
        )}
      </div>

      {showItemForm && (
        <InventoryItemForm
          item={showItemForm === 'new' ? null : showItemForm}
          onClose={() => setShowItemForm(null)}
          onSaved={() => {
            setShowItemForm(null);
            queryClient.invalidateQueries({ queryKey: ['inventory-items'] });
          }}
        />
      )}

      {adjustFor && (
        <AdjustModal
          item={adjustFor}
          busy={adjust.isPending}
          onClose={() => setAdjustFor(null)}
          onAdjust={(type, quantity, reason) => adjust.mutate({ id: adjustFor.id, type, quantity, reason })}
        />
      )}

      {showSupplierForm && (
        <SupplierForm
          supplier={showSupplierForm === 'new' ? null : showSupplierForm}
          onClose={() => setShowSupplierForm(null)}
          onSaved={() => {
            setShowSupplierForm(null);
            queryClient.invalidateQueries({ queryKey: ['suppliers'] });
          }}
        />
      )}

      {showPoForm && items.length > 0 && (
        <PurchaseOrderForm
          suppliers={suppliers}
          items={items}
          onClose={() => setShowPoForm(false)}
          onCreated={() => {
            setShowPoForm(false);
            queryClient.invalidateQueries({ queryKey: ['purchase-orders'] });
            setTab('purchase-orders');
          }}
        />
      )}
    </>
  );
}

function InventoryItemForm({ item, onClose, onSaved }: { item: InventoryItem | null; onClose: () => void; onSaved: () => void }) {
  const { success, error: toastError } = useUiStore();
  const [form, setForm] = useState({
    name: item?.name ?? '',
    category: item?.category ?? 'FOOD_INGREDIENT',
    storageArea: item?.storageArea ?? 'KITCHEN',
    unit: item?.unit ?? 'KG',
    reorderLevel: item?.reorderLevel ?? 0,
    unitCost: item?.unitCost ?? 0,
    notes: item?.notes ?? '',
    isActive: item?.isActive ?? true,
  });
  const save = useMutation({
    mutationFn: () => {
      const body = {
        name: form.name.trim(),
        category: form.category,
        storageArea: form.storageArea,
        unit: form.unit,
        reorderLevel: Number(form.reorderLevel),
        unitCost: Number(form.unitCost),
        notes: form.notes.trim() || undefined,
        isActive: form.isActive,
      };
      return item ? apiPut(`/inventory/items/${item.id}`, body) : apiPost('/inventory/items', body);
    },
    onSuccess: () => {
      success(item ? 'Item updated' : 'Item created');
      onSaved();
    },
    onError: (err) => toastError('Save failed', getErrorMessage(err)),
  });

  return (
    <Modal
      open
      onClose={onClose}
      title={item ? `Edit · ${item.name}` : 'New inventory item'}
      size="md"
      footer={
        <>
          <Button variant="ghost" size="sm" onClick={onClose}>Cancel</Button>
          <Button size="sm" loading={save.isPending} disabled={!form.name.trim()} onClick={() => save.mutate()}>
            {item ? 'Save changes' : 'Create item'}
          </Button>
        </>
      }
    >
      <div className="grid gap-3 sm:grid-cols-2">
        <Input label="Name" value={form.name} onChange={(e) => setForm({ ...form, name: e.target.value })} className="sm:col-span-2" />
        <Select label="Category" value={form.category} onChange={(e) => setForm({ ...form, category: e.target.value })}>
          {CATEGORIES.map((c) => <option key={c} value={c}>{smartLabel(c)}</option>)}
        </Select>
        <Select label="Storage area" value={form.storageArea} onChange={(e) => setForm({ ...form, storageArea: e.target.value })}>
          {AREAS.map((a) => <option key={a} value={a}>{smartLabel(a)}</option>)}
        </Select>
        <Select label="Unit" value={form.unit} onChange={(e) => setForm({ ...form, unit: e.target.value })}>
          {UNITS.map((u) => <option key={u} value={u}>{u}</option>)}
        </Select>
        <Input label="Reorder level" type="number" min={0} step="0.001" value={form.reorderLevel} onChange={(e) => setForm({ ...form, reorderLevel: Number(e.target.value) })} />
        <Input label="Unit cost (₹)" type="number" min={0} step="0.01" value={form.unitCost} onChange={(e) => setForm({ ...form, unitCost: Number(e.target.value) })} />
        <Textarea label="Notes" value={form.notes} onChange={(e) => setForm({ ...form, notes: e.target.value })} className="sm:col-span-2" />
      </div>
    </Modal>
  );
}

function AdjustModal({
  item,
  busy,
  onClose,
  onAdjust,
}: {
  item: InventoryItem;
  busy: boolean;
  onClose: () => void;
  onAdjust: (type: string, quantity: number, reason: string) => void;
}) {
  const [type, setType] = useState('ADJUST_OUT');
  const [quantity, setQuantity] = useState(1);
  const [reason, setReason] = useState('');

  const types = [
    { id: 'WASTAGE', label: 'Wastage' },
    { id: 'ADJUST_IN', label: 'Stock in (+)' },
    { id: 'ADJUST_OUT', label: 'Stock out (−)' },
  ];

  return (
    <Modal
      open
      onClose={onClose}
      title={`Adjust stock · ${item.name}`}
      size="sm"
      footer={
        <>
          <Button variant="ghost" size="sm" onClick={onClose}>Cancel</Button>
          <Button size="sm" loading={busy} disabled={quantity <= 0 || !reason.trim()} onClick={() => onAdjust(type, quantity, reason.trim())}>
            Record adjustment
          </Button>
        </>
      }
    >
      <div className="space-y-3">
        <p className="text-xs text-b9-muted">
          On hand: <span className="font-semibold text-b9-ivory">{Number(item.currentStock).toFixed(2)} {item.unit.toLowerCase()}</span>
        </p>
        <div className="grid grid-cols-2 gap-2">
          {types.map((t) => (
            <button
              key={t.id}
              onClick={() => setType(t.id)}
              className={clsx(
                'rounded-lg border px-3 py-2 text-xs font-medium transition',
                type === t.id ? 'border-b9-gold bg-b9-gold/10 text-b9-gold' : 'border-b9-border text-b9-muted hover:text-b9-ivory',
              )}
            >
              {t.label}
            </button>
          ))}
        </div>
        <Input label={`Quantity (${item.unit.toLowerCase()})`} type="number" min={0} step="0.001" value={quantity} onChange={(e) => setQuantity(Number(e.target.value))} />
        <Textarea label="Reason" placeholder="Required for audit" value={reason} onChange={(e) => setReason(e.target.value)} />
      </div>
    </Modal>
  );
}

function SupplierForm({ supplier, onClose, onSaved }: { supplier: Supplier | null; onClose: () => void; onSaved: () => void }) {
  const { success, error: toastError } = useUiStore();
  const [form, setForm] = useState({
    name: supplier?.name ?? '',
    contactPerson: supplier?.contactPerson ?? '',
    phone: supplier?.phone ?? '',
    email: supplier?.email ?? '',
    category: supplier?.category ?? '',
    address: supplier?.address ?? '',
    gstin: supplier?.gstin ?? '',
    notes: supplier?.notes ?? '',
    isActive: supplier?.isActive ?? true,
  });
  const save = useMutation({
    mutationFn: () => {
      const body = {
        name: form.name.trim(),
        contactPerson: form.contactPerson.trim() || undefined,
        phone: form.phone.trim() || undefined,
        email: form.email.trim() || undefined,
        category: form.category.trim() || undefined,
        address: form.address.trim() || undefined,
        gstin: form.gstin.trim() || undefined,
        notes: form.notes.trim() || undefined,
        isActive: form.isActive,
      };
      return supplier ? apiPut(`/suppliers/${supplier.id}`, body) : apiPost('/suppliers', body);
    },
    onSuccess: () => {
      success(supplier ? 'Supplier updated' : 'Supplier created');
      onSaved();
    },
    onError: (err) => toastError('Save failed', getErrorMessage(err)),
  });

  return (
    <Modal
      open
      onClose={onClose}
      title={supplier ? `Edit · ${supplier.name}` : 'New supplier'}
      size="md"
      footer={
        <>
          <Button variant="ghost" size="sm" onClick={onClose}>Cancel</Button>
          <Button size="sm" loading={save.isPending} disabled={!form.name.trim()} onClick={() => save.mutate()}>
            {supplier ? 'Save changes' : 'Create supplier'}
          </Button>
        </>
      }
    >
      <div className="grid gap-3 sm:grid-cols-2">
        <Input label="Name" value={form.name} onChange={(e) => setForm({ ...form, name: e.target.value })} className="sm:col-span-2" />
        <Input label="Contact person" value={form.contactPerson} onChange={(e) => setForm({ ...form, contactPerson: e.target.value })} />
        <Input label="Phone" value={form.phone} onChange={(e) => setForm({ ...form, phone: e.target.value })} />
        <Input label="Email" type="email" value={form.email} onChange={(e) => setForm({ ...form, email: e.target.value })} />
        <Input label="Category" value={form.category} onChange={(e) => setForm({ ...form, category: e.target.value })} />
        <Input label="GSTIN" value={form.gstin} onChange={(e) => setForm({ ...form, gstin: e.target.value })} />
        <Textarea label="Address" value={form.address} onChange={(e) => setForm({ ...form, address: e.target.value })} />
        <Textarea label="Notes" value={form.notes} onChange={(e) => setForm({ ...form, notes: e.target.value })} className="sm:col-span-2" />
      </div>
    </Modal>
  );
}

function PurchaseOrderForm({
  suppliers,
  items,
  onClose,
  onCreated,
}: {
  suppliers: Supplier[];
  items: InventoryItem[];
  onClose: () => void;
  onCreated: () => void;
}) {
  const { success, error: toastError } = useUiStore();
  const [supplierId, setSupplierId] = useState<number>(suppliers[0]?.id ?? 0);
  const [expectedDate, setExpectedDate] = useState('');
  const [notes, setNotes] = useState('');
  const [lines, setLines] = useState<{ inventoryItemId: number; quantity: number; unit: string; unitPrice: number }[]>([
    { inventoryItemId: items[0]?.id ?? 0, quantity: 1, unit: items[0]?.unit ?? 'KG', unitPrice: Number(items[0]?.unitCost ?? 0) },
  ]);

  const total = useMemo(() => lines.reduce((s, l) => s + Number(l.quantity) * Number(l.unitPrice), 0), [lines]);

  const create = useMutation({
    mutationFn: () =>
      apiPost('/purchase-orders', {
        supplierId: Number(supplierId),
        expectedDate: expectedDate || undefined,
        notes: notes.trim() || undefined,
        items: lines
          .filter((l) => l.inventoryItemId && l.quantity > 0)
          .map((l) => ({ inventoryItemId: Number(l.inventoryItemId), quantity: Number(l.quantity), unit: l.unit, unitPrice: Number(l.unitPrice) })),
      }),
    onSuccess: () => {
      success('Purchase order created');
      onCreated();
    },
    onError: (err) => toastError('PO failed', getErrorMessage(err)),
  });

  return (
    <Modal
      open
      onClose={onClose}
      title="New purchase order"
      size="lg"
      footer={
        <>
          <Button variant="ghost" size="sm" onClick={onClose}>Cancel</Button>
          <Button size="sm" loading={create.isPending} disabled={!supplierId || lines.length === 0} onClick={() => create.mutate()}>
            Create PO · {money(total)}
          </Button>
        </>
      }
    >
      <div className="space-y-4">
        <div className="grid gap-3 sm:grid-cols-2">
          <Select label="Supplier" value={supplierId} onChange={(e) => setSupplierId(Number(e.target.value))}>
            {suppliers.map((s) => <option key={s.id} value={s.id}>{s.name}</option>)}
          </Select>
          <Input label="Expected delivery (optional)" type="date" value={expectedDate} onChange={(e) => setExpectedDate(e.target.value)} />
        </div>

        <div>
          <div className="mb-2 flex items-center justify-between">
            <label className="b9-label mb-0">Line items</label>
            <Button
              variant="ghost"
              size="sm"
              icon={<Plus className="h-3 w-3" />}
              onClick={() => setLines([...lines, { inventoryItemId: items[0]?.id ?? 0, quantity: 1, unit: items[0]?.unit ?? 'KG', unitPrice: Number(items[0]?.unitCost ?? 0) }])}
            >
              Add line
            </Button>
          </div>
          <div className="space-y-2">
            {lines.map((l, idx) => (
              <div key={idx} className="grid grid-cols-12 items-center gap-2">
                <div className="col-span-6">
                  <select
                    className="b9-input"
                    value={l.inventoryItemId}
                    onChange={(e) => {
                      const it = items.find((i) => i.id === Number(e.target.value));
                      setLines(lines.map((x, i) => (i === idx ? { ...x, inventoryItemId: Number(e.target.value), unit: it?.unit ?? x.unit, unitPrice: Number(it?.unitCost ?? x.unitPrice) } : x)));
                    }}
                  >
                    {items.map((it) => <option key={it.id} value={it.id}>{it.name} ({it.unit})</option>)}
                  </select>
                </div>
                <input className="b9-input col-span-2" type="number" min={0.001} step="0.001" value={l.quantity} onChange={(e) => setLines(lines.map((x, i) => (i === idx ? { ...x, quantity: Number(e.target.value) } : x)))} />
                <input className="b9-input col-span-2" type="number" min={0} step="0.01" value={l.unitPrice} onChange={(e) => setLines(lines.map((x, i) => (i === idx ? { ...x, unitPrice: Number(e.target.value) } : x)))} />
                <div className="col-span-1 text-[10px] text-b9-muted">{l.unit}</div>
                <button className="col-span-1 text-b9-error" onClick={() => setLines(lines.filter((_, i) => i !== idx))}>
                  ✕
                </button>
              </div>
            ))}
          </div>
        </div>

        <Textarea label="Notes" value={notes} onChange={(e) => setNotes(e.target.value)} />
      </div>
    </Modal>
  );
}
