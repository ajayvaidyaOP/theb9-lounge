import { useMemo, useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { clsx } from 'clsx';
import { Plus, Search, RefreshCw, UtensilsCrossed, Pencil, Trash2, Flame, Wine, Clock } from 'lucide-react';
import { apiDelete, apiGet, apiPatch, apiPost, apiPut, getErrorMessage } from '@/lib/api';
import { useAuthStore } from '@/stores/authStore';
import { useUiStore } from '@/stores/uiStore';
import type { MenuAddon, MenuCategory, MenuItem } from '@/types';
import { PageHeader } from '@/components/AppLayout';
import { Badge, Button, Card, EmptyState, Input, LoadErrorCard, Modal, PageLoader, Select, Toggle, Textarea } from '@/components/ui';
import { money, smartLabel } from '@/lib/format';

export function MenuPage() {
  const queryClient = useQueryClient();
  const { hasPermission } = useAuthStore();
  const { success, error: toastError } = useUiStore();
  const canManage = hasPermission('MENU_MANAGE');
  const [categoryId, setCategoryId] = useState<number | 'all'>('all');
  const [q, setQ] = useState('');
  const [editing, setEditing] = useState<MenuItem | 'new' | null>(null);
  const [editingCategory, setEditingCategory] = useState<MenuCategory | 'new' | null>(null);
  const [showAddons, setShowAddons] = useState(false);

  const { data: categories = [], isLoading: catLoading, refetch: refetchCats, isFetching: fetchingCats, isError: catsError } = useQuery<MenuCategory[]>({
    queryKey: ['menu-categories'],
    queryFn: () => apiGet('/menu/categories', {}),
    refetchInterval: (q) => (q.state.status === 'error' ? 4000 : false),
  });
  const { data: itemsResp, isLoading, refetch: refetchItems, isFetching: fetchingItems, isError: itemsError } = useQuery<{ items: MenuItem[]; total: number }>({
    queryKey: ['menu-items'],
    queryFn: () => apiGet('/menu/items', {}),
    refetchInterval: (q) => (q.state.status === 'error' ? 4000 : false),
  });
  const { data: addons = [] } = useQuery<MenuAddon[]>({
    queryKey: ['menu-addons'],
    queryFn: () => apiGet<MenuAddon[]>('/menu/addons').catch(() => [] as MenuAddon[]),
  });

  const items = useMemo(() => {
    let list = itemsResp?.items ?? [];
    if (categoryId !== 'all') list = list.filter((i) => i.categoryId === categoryId);
    if (q.trim()) {
      const term = q.trim().toLowerCase();
      list = list.filter((i) => i.name.toLowerCase().includes(term));
    }
    return list;
  }, [itemsResp, categoryId, q]);

  const toggleAvailability = useMutation({
    mutationFn: ({ id, isAvailable }: { id: number; isAvailable: boolean }) =>
      apiPatch(`/menu/items/${id}/availability`, { isAvailable }),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['menu-items'] });
    },
    onError: (err) => toastError('Could not update availability', getErrorMessage(err)),
  });

  const deactivate = useMutation({
    mutationFn: (id: number) => apiDelete(`/menu/items/${id}`),
    onSuccess: () => {
      success('Item marked unavailable');
      queryClient.invalidateQueries({ queryKey: ['menu-items'] });
    },
    onError: (err) => toastError('Could not deactivate item', getErrorMessage(err)),
  });

  if (isLoading || catLoading) return <PageLoader />;

  // Nothing loaded at all (API down at first paint): show a recoverable error instead
  // of an empty menu. Polling above heals the screen automatically once the API is back.
  if (!itemsResp && !categories.length && (itemsError || catsError)) {
    return (
      <>
        <PageHeader eyebrow="Kitchen & bar" title="Menu Management" subtitle="Categories, dishes, variants, add-ons and live availability" />
        <LoadErrorCard
          title="Menu is taking a moment to load"
          message={getErrorMessage(itemsError || catsError)}
          retrying={fetchingItems || fetchingCats}
          onRetry={() => { refetchItems(); refetchCats(); }}
        />
      </>
    );
  }

  return (
    <>
      <PageHeader
        eyebrow="Kitchen & bar"
        title="Menu Management"
        subtitle="Categories, dishes, variants, add-ons and live availability"
        actions={
          <>
            <Button variant="ghost" size="sm" icon={<RefreshCw className="h-4 w-4" />} onClick={() => queryClient.invalidateQueries({ queryKey: ['menu-items'] })}>
              Refresh
            </Button>
            {canManage && (
              <>
                <Button variant="secondary" size="sm" onClick={() => setEditingCategory('new')}>New category</Button>
                <Button variant="secondary" size="sm" onClick={() => setShowAddons(true)}>Add-ons</Button>
                <Button size="sm" icon={<Plus className="h-4 w-4" />} onClick={() => setEditing('new')}>New item</Button>
              </>
            )}
          </>
        }
      />

      <div className="grid gap-4 lg:grid-cols-[240px_1fr]">
        {/* Category rail */}
        <Card className="h-fit">
          <div className="border-b border-b9-border px-4 py-3">
            <p className="text-sm font-semibold text-b9-ivory">Categories</p>
          </div>
          <div className="p-2">
            <button
              onClick={() => setCategoryId('all')}
              className={clsx(
                'flex w-full items-center justify-between rounded-lg px-3 py-2 text-xs font-medium transition',
                categoryId === 'all' ? 'bg-b9-gold/10 text-b9-gold' : 'text-b9-muted hover:bg-b9-surface2 hover:text-b9-ivory',
              )}
            >
              All items <span className="text-[10px]">{itemsResp?.total ?? 0}</span>
            </button>
            {categories.map((c) => {
              const count = (itemsResp?.items ?? []).filter((i) => i.categoryId === c.id).length;
              return (
                <div key={c.id} className="group flex items-center">
                  <button
                    onClick={() => setCategoryId(c.id)}
                    className={clsx(
                      'flex flex-1 items-center justify-between rounded-lg px-3 py-2 text-left text-xs font-medium transition',
                      categoryId === c.id ? 'bg-b9-gold/10 text-b9-gold' : 'text-b9-muted hover:bg-b9-surface2 hover:text-b9-ivory',
                    )}
                  >
                    <span className="truncate">{c.name}</span>
                    <span className="ml-2 shrink-0 text-[10px]">{count}</span>
                  </button>
                  {canManage && (
                    <button className="opacity-0 group-hover:opacity-100" onClick={() => setEditingCategory(c)} title="Edit category">
                      <Pencil className="h-3 w-3 text-b9-muted transition hover:text-b9-gold" />
                    </button>
                  )}
                </div>
              );
            })}
          </div>
        </Card>

        {/* Items */}
        <div>
          <div className="relative mb-4">
            <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-b9-muted" />
            <input className="b9-input pl-9" placeholder="Search menu items…" value={q} onChange={(e) => setQ(e.target.value)} />
          </div>

          {items.length === 0 ? (
            <Card>
              <EmptyState title="No menu items in this view" hint="Add an item or switch categories." icon={<UtensilsCrossed className="h-6 w-6" />} />
            </Card>
          ) : (
            <div className="grid gap-3 sm:grid-cols-2 xl:grid-cols-3">
              {items.map((item) => (
                <div key={item.id} className={clsx('b9-card p-4', !item.isAvailable && 'opacity-60')}>
                  <div className="flex items-start justify-between gap-2">
                    <div className="min-w-0">
                      <div className="flex items-center gap-1.5">
                        <span
                          className={clsx(
                            'inline-block h-2.5 w-2.5 rounded-sm border',
                            item.foodType === 'NON_VEG' ? 'border-b9-error bg-b9-error' : item.foodType === 'EGG' ? 'border-b9-warning bg-b9-warning' : 'border-b9-success bg-b9-success',
                          )}
                        />
                        <p className="truncate text-sm font-semibold text-b9-ivory">{item.name}</p>
                      </div>
                      <p className="mt-0.5 truncate text-[11px] text-b9-muted">{categories.find((c) => c.id === item.categoryId)?.name ?? '—'}</p>
                    </div>
                    <p className="shrink-0 text-sm font-semibold text-b9-gold">{money(item.price)}</p>
                  </div>

                  <div className="mt-2 flex flex-wrap items-center gap-1.5">
                    {item.isBestseller && <span className="rounded-full bg-b9-gold/15 px-2 py-0.5 text-[9px] font-bold uppercase text-b9-gold">Bestseller</span>}
                    {item.isAlcoholic && (
                      <span className="flex items-center gap-1 rounded-full bg-b9-burgundy/40 px-2 py-0.5 text-[9px] font-bold uppercase text-b9-ivory">
                        <Wine className="h-2.5 w-2.5" /> Bar
                      </span>
                    )}
                    <span className="flex items-center gap-1 text-[10px] text-b9-muted">
                      <Clock className="h-3 w-3" /> {item.prepTimeMinutes} min
                    </span>
                    {item.variants && item.variants.length > 0 && <span className="text-[10px] text-b9-muted">{item.variants.length} sizes</span>}
                  </div>

                  {canManage && (
                    <div className="mt-3 flex items-center justify-between border-t border-b9-border pt-3">
                      <label className="flex cursor-pointer items-center gap-2 text-[11px] text-b9-muted">
                        <Toggle checked={item.isAvailable} onChange={() => toggleAvailability.mutate({ id: item.id, isAvailable: !item.isAvailable })} />
                        {item.isAvailable ? 'Available' : 'Sold out'}
                      </label>
                      <div className="flex gap-1">
                        <button onClick={() => setEditing(item)} className="rounded-lg p-1.5 text-b9-muted hover:bg-b9-surface2 hover:text-b9-gold">
                          <Pencil className="h-3.5 w-3.5" />
                        </button>
                        <button onClick={() => deactivate.mutate(item.id)} className="rounded-lg p-1.5 text-b9-muted hover:bg-b9-error/10 hover:text-b9-error">
                          <Trash2 className="h-3.5 w-3.5" />
                        </button>
                      </div>
                    </div>
                  )}
                </div>
              ))}
            </div>
          )}
        </div>
      </div>

      {editing && (
        <MenuItemForm
          item={editing === 'new' ? null : editing}
          categories={categories}
          addons={addons}
          onClose={() => setEditing(null)}
          onSaved={() => {
            setEditing(null);
            queryClient.invalidateQueries({ queryKey: ['menu-items'] });
          }}
        />
      )}

      {editingCategory && (
        <CategoryForm
          category={editingCategory === 'new' ? null : editingCategory}
          onClose={() => setEditingCategory(null)}
          onSaved={() => {
            setEditingCategory(null);
            queryClient.invalidateQueries({ queryKey: ['menu-categories'] });
          }}
        />
      )}

      {showAddons && (
        <AddonsModal
          addons={addons}
          canManage={canManage}
          onClose={() => setShowAddons(false)}
          onChanged={() => queryClient.invalidateQueries({ queryKey: ['menu-addons'] })}
        />
      )}
    </>
  );
}

function MenuItemForm({
  item,
  categories,
  addons,
  onClose,
  onSaved,
}: {
  item: MenuItem | null;
  categories: MenuCategory[];
  addons: MenuAddon[];
  onClose: () => void;
  onSaved: () => void;
}) {
  const { success, error: toastError } = useUiStore();
  const [form, setForm] = useState({
    categoryId: item?.categoryId ?? categories[0]?.id ?? 0,
    name: item?.name ?? '',
    description: item?.description ?? '',
    price: item?.price ?? 0,
    foodType: item?.foodType ?? 'VEG',
    prepStation: item?.prepStation ?? 'KITCHEN',
    prepTimeMinutes: item?.prepTimeMinutes ?? 15,
    isAlcoholic: item?.isAlcoholic ?? false,
    alcoholPercent: item?.alcoholPercent ?? '',
    minAgeRequired: item?.minAgeRequired ?? 0,
    isBestseller: item?.isBestseller ?? false,
    isRecommended: item?.isRecommended ?? false,
    isAvailable: item?.isAvailable ?? true,
    allergens: item?.allergens ?? '',
    variants: (item?.variants ?? []).map((v) => ({ name: v.name, price: v.price, isDefault: v.isDefault })),
    addonIds: (item?.addons ?? []).map((a) => a.id),
  });

  const save = useMutation({
    mutationFn: () => {
      const body = {
        categoryId: Number(form.categoryId),
        name: form.name.trim(),
        description: form.description.trim() || undefined,
        price: Number(form.price),
        foodType: form.foodType,
        prepStation: form.prepStation,
        prepTimeMinutes: Number(form.prepTimeMinutes),
        isAlcoholic: form.isAlcoholic,
        alcoholPercent: form.isAlcoholic && form.alcoholPercent !== '' ? Number(form.alcoholPercent) : undefined,
        minAgeRequired: Number(form.minAgeRequired),
        isBestseller: form.isBestseller,
        isRecommended: form.isRecommended,
        isAvailable: form.isAvailable,
        allergens: form.allergens.trim() || undefined,
        variants: form.variants.length > 0 ? form.variants.map((v) => ({ name: v.name, price: Number(v.price), isDefault: v.isDefault, isActive: true })) : undefined,
        addonIds: form.addonIds,
      };
      return item ? apiPut(`/menu/items/${item.id}`, body) : apiPost('/menu/items', body);
    },
    onSuccess: () => {
      success(item ? 'Menu item updated' : 'Menu item created');
      onSaved();
    },
    onError: (err) => toastError('Save failed', getErrorMessage(err)),
  });

  return (
    <Modal
      open
      onClose={onClose}
      title={item ? `Edit · ${item.name}` : 'New menu item'}
      size="lg"
      footer={
        <>
          <Button variant="ghost" size="sm" onClick={onClose}>Cancel</Button>
          <Button size="sm" loading={save.isPending} disabled={!form.name.trim() || Number(form.price) < 0 || !form.categoryId} onClick={() => save.mutate()}>
            {item ? 'Save changes' : 'Create item'}
          </Button>
        </>
      }
    >
      <div className="grid gap-3 sm:grid-cols-2">
        <Select label="Category" value={form.categoryId} onChange={(e) => setForm({ ...form, categoryId: Number(e.target.value) })}>
          {categories.map((c) => (
            <option key={c.id} value={c.id}>{c.name}</option>
          ))}
        </Select>
        <Input label="Name" value={form.name} onChange={(e) => setForm({ ...form, name: e.target.value })} />
        <Input label="Price (₹)" type="number" min={0} step="0.01" value={form.price} onChange={(e) => setForm({ ...form, price: Number(e.target.value) })} />
        <Select label="Food type" value={form.foodType} onChange={(e) => setForm({ ...form, foodType: e.target.value })}>
          {['VEG', 'NON_VEG', 'EGG', 'VEGAN'].map((t) => (
            <option key={t} value={t}>{smartLabel(t)}</option>
          ))}
        </Select>
        <Select label="Prep station" value={form.prepStation} onChange={(e) => setForm({ ...form, prepStation: e.target.value, isAlcoholic: e.target.value === 'BAR' ? true : form.isAlcoholic })}>
          {['KITCHEN', 'BAR'].map((t) => (
            <option key={t} value={t}>{smartLabel(t)}</option>
          ))}
        </Select>
        <Input label="Prep time (minutes)" type="number" min={1} max={240} value={form.prepTimeMinutes} onChange={(e) => setForm({ ...form, prepTimeMinutes: Number(e.target.value) })} />
        <div className="sm:col-span-2">
          <Textarea label="Description" value={form.description} onChange={(e) => setForm({ ...form, description: e.target.value })} />
        </div>

        <div className="sm:col-span-2 flex flex-wrap gap-4 rounded-xl border border-b9-border bg-b9-bg/40 p-3">
          <label className="flex cursor-pointer items-center gap-2 text-xs text-b9-ivory">
            <Toggle checked={form.isAlcoholic} onChange={() => setForm({ ...form, isAlcoholic: !form.isAlcoholic })} /> Alcoholic
          </label>
          <label className="flex cursor-pointer items-center gap-2 text-xs text-b9-ivory">
            <Toggle checked={form.isBestseller} onChange={() => setForm({ ...form, isBestseller: !form.isBestseller })} /> Bestseller
          </label>
          <label className="flex cursor-pointer items-center gap-2 text-xs text-b9-ivory">
            <Toggle checked={form.isRecommended} onChange={() => setForm({ ...form, isRecommended: !form.isRecommended })} /> Chef's pick
          </label>
          <label className="flex cursor-pointer items-center gap-2 text-xs text-b9-ivory">
            <Toggle checked={form.isAvailable} onChange={() => setForm({ ...form, isAvailable: !form.isAvailable })} /> Available
          </label>
        </div>

        {form.isAlcoholic && (
          <>
            <Input label="Alcohol %" type="number" min={0} max={100} value={form.alcoholPercent} onChange={(e) => setForm({ ...form, alcoholPercent: e.target.value })} />
            <Input label="Minimum age" type="number" min={0} max={30} value={form.minAgeRequired} onChange={(e) => setForm({ ...form, minAgeRequired: Number(e.target.value) })} />
          </>
        )}

        <Input label="Allergens (optional)" value={form.allergens} onChange={(e) => setForm({ ...form, allergens: e.target.value })} className="sm:col-span-2" />

        {/* Variants */}
        <div className="sm:col-span-2">
          <div className="mb-2 flex items-center justify-between">
            <label className="b9-label mb-0">Variants / sizes</label>
            <Button variant="ghost" size="sm" icon={<Plus className="h-3 w-3" />} onClick={() => setForm({ ...form, variants: [...form.variants, { name: '', price: 0, isDefault: form.variants.length === 0 }] })}>
              Add variant
            </Button>
          </div>
          {form.variants.length === 0 ? (
            <p className="text-[11px] text-b9-muted">No variants — the base price applies.</p>
          ) : (
            <div className="space-y-2">
              {form.variants.map((v, idx) => (
                <div key={idx} className="flex items-center gap-2">
                  <input className="b9-input flex-1" placeholder="e.g. Large" value={v.name} onChange={(e) => setForm({ ...form, variants: form.variants.map((x, i) => (i === idx ? { ...x, name: e.target.value } : x)) })} />
                  <input className="b9-input w-28" type="number" min={0} step="0.01" value={v.price} onChange={(e) => setForm({ ...form, variants: form.variants.map((x, i) => (i === idx ? { ...x, price: Number(e.target.value) } : x)) })} />
                  <label className="flex items-center gap-1 text-[10px] text-b9-muted">
                    <input type="radio" name="defaultVariant" className="accent-b9-gold" checked={v.isDefault} onChange={() => setForm({ ...form, variants: form.variants.map((x, i) => ({ ...x, isDefault: i === idx })) })} />
                    Default
                  </label>
                  <button onClick={() => setForm({ ...form, variants: form.variants.filter((_, i) => i !== idx) })} className="text-b9-error">
                    <Trash2 className="h-3.5 w-3.5" />
                  </button>
                </div>
              ))}
            </div>
          )}
        </div>

        {/* Add-ons */}
        {addons.length > 0 && (
          <div className="sm:col-span-2">
            <label className="b9-label">Linked add-ons</label>
            <div className="flex flex-wrap gap-2">
              {addons.filter((a) => a.isActive).map((a) => {
                const on = form.addonIds.includes(a.id);
                return (
                  <button
                    key={a.id}
                    onClick={() => setForm({ ...form, addonIds: on ? form.addonIds.filter((x) => x !== a.id) : [...form.addonIds, a.id] })}
                    className={clsx(
                      'rounded-lg border px-2.5 py-1 text-[11px] transition',
                      on ? 'border-b9-gold bg-b9-gold/10 text-b9-gold' : 'border-b9-border text-b9-muted',
                    )}
                  >
                    {a.name} · +{money(a.price)}
                  </button>
                );
              })}
            </div>
          </div>
        )}
      </div>
    </Modal>
  );
}

function CategoryForm({ category, onClose, onSaved }: { category: MenuCategory | null; onClose: () => void; onSaved: () => void }) {
  const { success, error: toastError } = useUiStore();
  const [form, setForm] = useState({
    name: category?.name ?? '',
    description: category?.description ?? '',
    categoryType: category?.categoryType ?? 'FOOD',
    station: category?.station ?? 'KITCHEN',
    displayOrder: category?.displayOrder ?? 0,
    isActive: category?.isActive ?? true,
    isAlcoholic: category?.isAlcoholic ?? false,
  });

  const save = useMutation({
    mutationFn: () => {
      const body = {
        name: form.name.trim(),
        description: form.description.trim() || undefined,
        categoryType: form.categoryType,
        station: form.station,
        displayOrder: Number(form.displayOrder),
        isActive: form.isActive,
        isAlcoholic: form.isAlcoholic,
      };
      return category ? apiPut(`/menu/categories/${category.id}`, body) : apiPost('/menu/categories', body);
    },
    onSuccess: () => {
      success(category ? 'Category updated' : 'Category created');
      onSaved();
    },
    onError: (err) => toastError('Save failed', getErrorMessage(err)),
  });

  return (
    <Modal
      open
      onClose={onClose}
      title={category ? 'Edit category' : 'New category'}
      size="md"
      footer={
        <>
          <Button variant="ghost" size="sm" onClick={onClose}>Cancel</Button>
          <Button size="sm" loading={save.isPending} disabled={!form.name.trim()} onClick={() => save.mutate()}>
            {category ? 'Save changes' : 'Create category'}
          </Button>
        </>
      }
    >
      <div className="grid gap-3 sm:grid-cols-2">
        <Input label="Name" value={form.name} onChange={(e) => setForm({ ...form, name: e.target.value })} className="sm:col-span-2" />
        <Select label="Type" value={form.categoryType} onChange={(e) => setForm({ ...form, categoryType: e.target.value, station: e.target.value === 'BEVERAGE' ? 'BAR' : form.station })}>
          {['FOOD', 'BEVERAGE', 'DESSERT'].map((t) => (
            <option key={t} value={t}>{t}</option>
          ))}
        </Select>
        <Select label="Station" value={form.station} onChange={(e) => setForm({ ...form, station: e.target.value })}>
          {['KITCHEN', 'BAR'].map((t) => (
            <option key={t} value={t}>{t}</option>
          ))}
        </Select>
        <Input label="Display order" type="number" value={form.displayOrder} onChange={(e) => setForm({ ...form, displayOrder: Number(e.target.value) })} />
        <div className="flex items-end gap-4 pb-2">
          <label className="flex cursor-pointer items-center gap-2 text-xs text-b9-ivory">
            <Toggle checked={form.isActive} onChange={() => setForm({ ...form, isActive: !form.isActive })} /> Active
          </label>
          <label className="flex cursor-pointer items-center gap-2 text-xs text-b9-ivory">
            <Toggle checked={form.isAlcoholic} onChange={() => setForm({ ...form, isAlcoholic: !form.isAlcoholic })} /> Alcoholic
          </label>
        </div>
        <Textarea label="Description" value={form.description} onChange={(e) => setForm({ ...form, description: e.target.value })} className="sm:col-span-2" />
      </div>
    </Modal>
  );
}

function AddonsModal({
  addons,
  canManage,
  onClose,
  onChanged,
}: {
  addons: MenuAddon[];
  canManage: boolean;
  onClose: () => void;
  onChanged: () => void;
}) {
  const { success, error: toastError } = useUiStore();
  const [newAddon, setNewAddon] = useState({ name: '', price: 0 });

  const create = useMutation({
    mutationFn: () => apiPost('/menu/addons', { name: newAddon.name.trim(), price: Number(newAddon.price), isActive: true }),
    onSuccess: () => {
      success('Add-on created');
      setNewAddon({ name: '', price: 0 });
      onChanged();
    },
    onError: (err) => toastError('Could not create add-on', getErrorMessage(err)),
  });

  return (
    <Modal open onClose={onClose} title="Menu add-ons" size="md">
      <div className="space-y-3">
        {addons.length === 0 ? (
          <p className="text-sm text-b9-muted">No add-ons yet.</p>
        ) : (
          <div className="space-y-1.5">
            {addons.map((a) => (
              <div key={a.id} className="flex items-center justify-between rounded-lg border border-b9-border bg-b9-bg/50 px-3 py-2 text-sm">
                <span className="text-b9-ivory">{a.name}</span>
                <span className="text-b9-gold">{money(a.price)}</span>
              </div>
            ))}
          </div>
        )}
        {canManage && (
          <div className="flex flex-wrap items-end gap-2 border-t border-b9-border pt-3">
            <Input label="New add-on" placeholder="e.g. Extra cheese" value={newAddon.name} onChange={(e) => setNewAddon({ ...newAddon, name: e.target.value })} className="flex-1" />
            <Input label="Price" type="number" min={0} step="0.01" value={newAddon.price} onChange={(e) => setNewAddon({ ...newAddon, price: Number(e.target.value) })} className="w-24" />
            <Button size="sm" loading={create.isPending} disabled={!newAddon.name.trim()} onClick={() => create.mutate()}>Add</Button>
          </div>
        )}
      </div>
    </Modal>
  );
}
