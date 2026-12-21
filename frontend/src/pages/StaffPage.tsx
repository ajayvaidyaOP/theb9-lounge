import { useMemo, useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { clsx } from 'clsx';
import {
  Users, Plus, RefreshCw, Shield, KeyRound, Lock, Unlock, CalendarClock, UserCheck, Clock, Trash2, Search,
} from 'lucide-react';
import { apiGet, apiPost, apiPut, getErrorMessage } from '@/lib/api';
import { useAuthStore } from '@/stores/authStore';
import { useUiStore } from '@/stores/uiStore';
import type { Shift, StaffMember, UserSummary } from '@/types';
import { PageHeader } from '@/components/AppLayout';
import { Badge, Button, Card, EmptyState, Input, Modal, PageLoader, Select, StatCard, Tabs, Textarea, Toggle } from '@/components/ui';
import { fmtDate, fmtDateTime, fmtTime, money, smartLabel, todayISO } from '@/lib/format';

type Tab = 'users' | 'roles' | 'shifts' | 'attendance';

interface RoleRecord {
  id: number;
  code: string;
  name: string;
  description?: string;
  isSystem: boolean;
  permissions: string[];
}
interface PermissionRecord {
  id: number;
  code: string;
  name: string;
  module: string;
}
interface AttendanceRow {
  id: number;
  userId?: number;
  workDate?: string;
  checkInAt?: string;
  checkOutAt?: string;
  status?: string;
  workedMinutes?: number;
}

export function StaffPage() {
  const queryClient = useQueryClient();
  const { hasPermission } = useAuthStore();
  const { success, error: toastError } = useUiStore();
  const [tab, setTab] = useState<Tab>('users');
  const [q, setQ] = useState('');
  const [showUserForm, setShowUserForm] = useState<UserSummary | 'new' | null>(null);
  const [resetFor, setResetFor] = useState<UserSummary | null>(null);
  const [roleEdit, setRoleEdit] = useState<RoleRecord | null>(null);
  const [showShiftForm, setShowShiftForm] = useState(false);

  const canManageUsers = hasPermission('USER_MANAGE');
  const canManageRoles = hasPermission('ROLE_MANAGE');
  const canManageShifts = hasPermission('SHIFT_MANAGE');

  const canViewRoles = canManageRoles || canManageUsers;
  const { data: roles = [] } = useQuery<RoleRecord[]>({
    queryKey: ['roles'],
    queryFn: () => apiGet<RoleRecord[]>('/roles').catch(() => [] as RoleRecord[]),
    // /roles is restricted to ROLE_MANAGE or USER_MANAGE — skip it for other roles
    // so the screen does not fire a request that comes back 403.
    enabled: canViewRoles,
  });
  const { data: rawUsers = [], isLoading: usersLoading } = useQuery<UserSummary[]>({
    queryKey: ['users'],
    queryFn: () => apiGet('/users'),
  });
  const users = useMemo(
    () =>
      rawUsers.map((u) => ({
        ...u,
        roleCode: u.roleCode ?? (roles.find((r) => r.id === u.roleId)?.code ?? ''),
        roleName: u.roleName ?? (roles.find((r) => r.id === u.roleId)?.name ?? ''),
        isAccountLocked: u.isAccountLocked,
        active: u.isActive ?? u.active,
      })),
    [rawUsers, roles],
  );
  const { data: permissions = [] } = useQuery<PermissionRecord[]>({
    queryKey: ['permissions'],
    queryFn: () => apiGet<PermissionRecord[]>('/permissions').catch(() => [] as PermissionRecord[]),
    enabled: !!roleEdit,
  });
  const { data: staff = [] } = useQuery<StaffMember[]>({
    queryKey: ['staff'],
    queryFn: () => apiGet<StaffMember[]>('/staff').catch(() => [] as StaffMember[]),
  });
  const { data: shifts = [] } = useQuery<Shift[]>({
    queryKey: ['shifts'],
    queryFn: () => apiGet('/shifts'),
    enabled: tab === 'shifts',
  });
  const { data: attendance = [] } = useQuery<AttendanceRow[]>({
    queryKey: ['attendance'],
    queryFn: () => apiGet<AttendanceRow[]>('/attendance').catch(() => [] as AttendanceRow[]),
    enabled: tab === 'attendance',
  });

  const filteredUsers = useMemo(() => {
    const term = q.trim().toLowerCase();
    if (!term) return users;
    return users.filter((u) =>
      [u.username, u.fullName, u.email].some((v) => String(v ?? '').toLowerCase().includes(term)),
    );
  }, [users, q]);

  const activeStaff = useMemo(() => users.filter((u) => u.isActive).length, [users]);

  const toggleLock = useMutation({
    mutationFn: (id: number) => apiPost(`/users/${id}/unlock`),
    onSuccess: () => {
      success('User unlocked');
      queryClient.invalidateQueries({ queryKey: ['users'] });
    },
    onError: (err) => toastError('Unlock failed', getErrorMessage(err)),
  });

  const shiftCheckIn = useMutation({
    mutationFn: ({ id, userId }: { id: number; userId: number }) =>
      apiPost(`/shifts/${id}/check-in?userId=${userId}`),
    onSuccess: () => {
      success('Checked in');
      queryClient.invalidateQueries({ queryKey: ['shifts'] });
      queryClient.invalidateQueries({ queryKey: ['attendance'] });
    },
    onError: (err) => toastError('Check-in failed', getErrorMessage(err)),
  });

  const shiftCheckOut = useMutation({
    mutationFn: ({ id, userId }: { id: number; userId: number }) =>
      apiPost(`/shifts/${id}/check-out?userId=${userId}`),
    onSuccess: () => {
      success('Checked out');
      queryClient.invalidateQueries({ queryKey: ['shifts'] });
      queryClient.invalidateQueries({ queryKey: ['attendance'] });
    },
    onError: (err) => toastError('Check-out failed', getErrorMessage(err)),
  });

  return (
    <>
      <PageHeader
        eyebrow="Team"
        title="Staff, Roles & Shifts"
        subtitle="User accounts, permission matrix, duty rosters and attendance"
        actions={
          <>
            <Button variant="ghost" size="sm" icon={<RefreshCw className="h-4 w-4" />} onClick={() => queryClient.invalidateQueries({ queryKey: ['users'] })}>
              Refresh
            </Button>
            {tab === 'users' && canManageUsers && (
              <Button size="sm" icon={<Plus className="h-4 w-4" />} onClick={() => setShowUserForm('new')}>Add staff</Button>
            )}
            {tab === 'shifts' && canManageShifts && (
              <Button size="sm" icon={<Plus className="h-4 w-4" />} onClick={() => setShowShiftForm(true)}>Create shift</Button>
            )}
          </>
        }
      />

      {tab === 'users' && (
        <div className="mb-4 grid gap-3 sm:grid-cols-3">
          <StatCard label="Total accounts" value={users.length} icon={<Users className="h-5 w-5" />} />
          <StatCard label="Active staff" value={activeStaff} icon={<UserCheck className="h-5 w-5" />} accent="green" />
          <StatCard label="Roles defined" value={roles.length} icon={<Shield className="h-5 w-5" />} accent="gold" />
        </div>
      )}

      <Tabs
        tabs={[
          { id: 'users', label: 'Users', count: users.length },
          { id: 'roles', label: 'Roles & Permissions', count: roles.length },
          { id: 'shifts', label: 'Shifts' },
          { id: 'attendance', label: 'Attendance' },
        ]}
        value={tab}
        onChange={setTab}
      />

      <div className="mt-4">
        {tab === 'users' && (
          <>
            <div className="relative mb-4">
              <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-b9-muted" />
              <input className="b9-input pl-9" placeholder="Search staff by name, username or email…" value={q} onChange={(e) => setQ(e.target.value)} />
            </div>
            {usersLoading ? (
              <PageLoader />
            ) : (
              <Card>
                <div className="overflow-x-auto">
                  <table className="b9-table">
                    <thead>
                      <tr>
                        <th>Staff</th>
                        <th>Username</th>
                        <th>Role</th>
                        <th>Contact</th>
                        <th>Status</th>
                        <th>Last login</th>
                        <th />
                      </tr>
                    </thead>
                    <tbody>
                      {filteredUsers.map((u) => {
                        return (
                          <tr key={u.id}>
                            <td>
                              <div className="flex items-center gap-2">
                                <div className="flex h-8 w-8 items-center justify-center rounded-full bg-b9-gold/15 text-[10px] font-semibold text-b9-gold">
                                  {String(u.fullName ?? '').split(' ').map((p) => p[0]).slice(0, 2).join('').toUpperCase()}
                                </div>
                                <p className="font-medium text-b9-ivory">{u.fullName}</p>
                              </div>
                            </td>
                            <td className="text-xs text-b9-muted">{u.username}</td>
                            <td>
                              <span className="rounded-md bg-b9-surface2 px-2 py-0.5 text-[11px] text-b9-ivory">
                                {u.roleName ?? smartLabel(u.roleCode)}
                              </span>
                            </td>
                            <td className="text-xs text-b9-muted">{u.email}</td>
                            <td>
                              <div className="flex gap-1">
                                <Badge status={u.isActive ? 'ACTIVE' : 'DISABLED'} />
                                {u.isAccountLocked && <Badge status="LOCKED" />}
                              </div>
                            </td>
                            <td className="text-xs text-b9-muted">{u.lastLoginAt ? fmtDateTime(u.lastLoginAt) : '—'}</td>
                            <td>
                              {canManageUsers && (
                                <div className="flex gap-1">
                                  <Button size="sm" variant="ghost" onClick={() => setShowUserForm(u)}>Edit</Button>
                                  {u.isAccountLocked && (
                                    <Button size="sm" variant="secondary" icon={<Unlock className="h-3 w-3" />} loading={toggleLock.isPending} onClick={() => toggleLock.mutate(u.id)}>
                                      Unlock
                                    </Button>
                                  )}
                                  <Button size="sm" variant="ghost" icon={<KeyRound className="h-3 w-3" />} onClick={() => setResetFor(u)}>
                                    Reset
                                  </Button>
                                </div>
                              )}
                            </td>
                          </tr>
                        );
                      })}
                    </tbody>
                  </table>
                </div>
              </Card>
            )}
          </>
        )}

        {tab === 'roles' && (
          <div className="grid gap-3 sm:grid-cols-2 xl:grid-cols-3">
            {roles.map((r) => (
              <Card key={r.id} className="p-4">
                <div className="flex items-start justify-between">
                  <div>
                    <p className="text-sm font-semibold text-b9-ivory">{r.name}</p>
                    <p className="text-[11px] text-b9-muted">{r.code}{r.isSystem ? ' · system role' : ''}</p>
                  </div>
                  {r.isSystem && <Lock className="h-3.5 w-3.5 text-b9-muted" />}
                </div>
                <p className="mt-2 text-[11px] leading-relaxed text-b9-muted">{r.description ?? 'Custom role'}</p>
                <div className="mt-3 flex items-center justify-between border-t border-b9-border pt-3">
                  <span className="text-[11px] text-b9-muted">{r.permissions.length} permissions</span>
                  {canManageRoles && (
                    <Button size="sm" variant="secondary" onClick={() => setRoleEdit(r)}>Edit permissions</Button>
                  )}
                </div>
              </Card>
            ))}
          </div>
        )}

        {tab === 'shifts' && (
          <div className="space-y-3">
            {shifts.length === 0 ? (
              <Card>
                <EmptyState title="No shifts scheduled" hint="Create a shift to build the duty roster." icon={<CalendarClock className="h-6 w-6" />} />
              </Card>
            ) : (
              shifts.map((s) => (
                <Card key={s.id} className="p-4">
                  <div className="flex flex-wrap items-start justify-between gap-3">
                    <div>
                      <div className="flex items-center gap-2">
                        <p className="text-sm font-semibold text-b9-ivory">{s.shiftName}</p>
                        <Badge status={s.status} />
                      </div>
                      <p className="mt-1 text-[11px] text-b9-muted">
                        {fmtDate(s.shiftDate, 'EEE, dd MMM')} · {fmtTime(s.startTime)} – {fmtTime(s.endTime)}
                      </p>
                    </div>
                    <div className="flex flex-wrap gap-1.5">
                      {s.assignments.map((a) => (
                        <span
                          key={a.id}
                          className={clsx(
                            'flex items-center gap-1.5 rounded-full border px-2.5 py-1 text-[11px]',
                            a.isCheckedIn
                              ? 'border-b9-success/40 bg-b9-success/10 text-b9-success'
                              : 'border-b9-border text-b9-muted',
                          )}
                        >
                          {a.isCheckedIn ? <UserCheck className="h-3 w-3" /> : <Clock className="h-3 w-3" />}
                          {a.staffName}
                          <span className="text-[9px] opacity-70">{a.assignedRole}</span>
                        </span>
                      ))}
                      {s.assignments.length === 0 && <span className="text-[11px] text-b9-muted">No one assigned</span>}
                    </div>
                  </div>
                  {canManageShifts && (
                    <div className="mt-3 flex flex-wrap gap-2 border-t border-b9-border pt-3">
                      {s.assignments.map((a) => (
                        <div key={`c-${a.id}`} className="flex items-center gap-2 rounded-lg border border-b9-border px-2.5 py-1.5 text-[11px]">
                          <span className="text-b9-ivory">{a.staffName}</span>
                          {!a.isCheckedIn ? (
                            <button
                              onClick={() => shiftCheckIn.mutate({ id: s.id, userId: a.userId })}
                              className="rounded border border-b9-success/50 px-2 py-0.5 text-b9-success hover:bg-b9-success/10"
                            >
                              Check in
                            </button>
                          ) : (
                            <button
                              onClick={() => shiftCheckOut.mutate({ id: s.id, userId: a.userId })}
                              className="rounded border border-b9-warning/50 px-2 py-0.5 text-b9-warning hover:bg-b9-warning/10"
                            >
                              Check out
                            </button>
                          )}
                        </div>
                      ))}
                    </div>
                  )}
                </Card>
              ))
            )}
          </div>
        )}

        {tab === 'attendance' && (
          <Card>
            {attendance.length === 0 ? (
              <EmptyState title="No attendance records" icon={<Clock className="h-6 w-6" />} />
            ) : (
              <div className="overflow-x-auto">
                <table className="b9-table">
                  <thead>
                    <tr>
                      <th>Work date</th>
                      <th>User</th>
                      <th>Check-in</th>
                      <th>Check-out</th>
                      <th>Hours</th>
                      <th>Status</th>
                    </tr>
                  </thead>
                  <tbody>
                    {attendance.map((a) => (
                      <tr key={a.id}>
                        <td className="text-xs text-b9-ivory">{a.workDate}</td>
                        <td className="text-xs text-b9-muted">#{a.userId}</td>
                        <td className="text-xs text-b9-muted">{a.checkInAt ? fmtDateTime(a.checkInAt) : '—'}</td>
                        <td className="text-xs text-b9-muted">{a.checkOutAt ? fmtDateTime(a.checkOutAt) : '—'}</td>
                        <td className="text-xs">{a.workedMinutes ? `${(a.workedMinutes / 60).toFixed(1)}h` : '—'}</td>
                        <td><Badge status={a.status ?? '—'} /></td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </Card>
        )}
      </div>

      {showUserForm && (
        <UserForm
          user={showUserForm === 'new' ? null : showUserForm}
          roles={roles}
          onClose={() => setShowUserForm(null)}
          onSaved={() => {
            setShowUserForm(null);
            queryClient.invalidateQueries({ queryKey: ['users'] });
          }}
        />
      )}

      {resetFor && (
        <ResetPasswordModal
          user={resetFor}
          onClose={() => setResetFor(null)}
          onDone={() => {
            setResetFor(null);
            queryClient.invalidateQueries({ queryKey: ['users'] });
          }}
        />
      )}

      {roleEdit && (
        <RolePermissionsModal
          role={roleEdit}
          permissions={permissions}
          onClose={() => setRoleEdit(null)}
          onSaved={() => {
            setRoleEdit(null);
            queryClient.invalidateQueries({ queryKey: ['roles'] });
          }}
        />
      )}

      {showShiftForm && (
        <ShiftForm
          users={users}
          onClose={() => setShowShiftForm(false)}
          onCreated={() => {
            setShowShiftForm(false);
            queryClient.invalidateQueries({ queryKey: ['shifts'] });
          }}
        />
      )}

      {staff.length > 0 && tab === 'attendance' && (
        <p className="mt-3 text-[11px] text-b9-muted">
          {staff.length} staff profiles loaded · salary data is managed under Staff profiles.
        </p>
      )}
    </>
  );
}

function UserForm({ user, roles, onClose, onSaved }: { user: UserSummary | null; roles: RoleRecord[]; onClose: () => void; onSaved: () => void }) {
  const { success, error: toastError } = useUiStore();
  const [form, setForm] = useState({
    username: user?.username ?? '',
    email: user?.email ?? '',
    fullName: user?.fullName ?? '',
    phone: user?.phone ?? '',
    roleId: user?.roleId ?? roles[0]?.id ?? 0,
    password: '',
    isActive: user?.isActive ?? true,
    isAccountLocked: user?.isAccountLocked ?? false,
  });

  const save = useMutation({
    mutationFn: () => {
      if (user) {
        return apiPut(`/users/${user.id}`, {
          username: form.username.trim(),
          email: form.email.trim(),
          fullName: form.fullName.trim(),
          phone: form.phone.trim() || undefined,
          roleId: Number(form.roleId),
          password: form.password || undefined,
          isActive: form.isActive,
        });
      }
      return apiPost('/users', {
        username: form.username.trim(),
        email: form.email.trim(),
        fullName: form.fullName.trim(),
        phone: form.phone.trim() || undefined,
        roleId: Number(form.roleId),
        password: form.password,
        isActive: form.isActive,
      });
    },
    onSuccess: () => {
      success(user ? 'Staff updated' : 'Staff created');
      onSaved();
    },
    onError: (err) => toastError('Save failed', getErrorMessage(err)),
  });

  return (
    <Modal
      open
      onClose={onClose}
      title={user ? `Edit · ${user.fullName}` : 'Add staff member'}
      size="md"
      footer={
        <>
          <Button variant="ghost" size="sm" onClick={onClose}>Cancel</Button>
          <Button
            size="sm"
            loading={save.isPending}
            disabled={!form.username.trim() || !form.email.trim() || !form.fullName.trim() || !form.roleId || (!user && form.password.length < 8)}
            onClick={() => save.mutate()}
          >
            {user ? 'Save changes' : 'Create account'}
          </Button>
        </>
      }
    >
      <div className="grid gap-3 sm:grid-cols-2">
        <Input label="Full name" value={form.fullName} onChange={(e) => setForm({ ...form, fullName: e.target.value })} className="sm:col-span-2" />
        <Input label="Username" value={form.username} onChange={(e) => setForm({ ...form, username: e.target.value.replace(/[^A-Za-z0-9_.]/g, '') })} />
        <Input label="Email" type="email" value={form.email} onChange={(e) => setForm({ ...form, email: e.target.value })} />
        <Select label="Role" value={form.roleId} onChange={(e) => setForm({ ...form, roleId: Number(e.target.value) })}>
          {roles.map((r) => <option key={r.id} value={r.id}>{r.name}</option>)}
        </Select>
        <Input label="Phone" value={form.phone} onChange={(e) => setForm({ ...form, phone: e.target.value })} />
        <Input label={user ? 'New password (leave blank to keep)' : 'Password (min 8 chars)'} type="password" value={form.password} onChange={(e) => setForm({ ...form, password: e.target.value })} className="sm:col-span-2" />
        <label className="flex cursor-pointer items-center gap-2 text-xs text-b9-ivory">
          <Toggle checked={form.isActive} onChange={() => setForm({ ...form, isActive: !form.isActive })} /> Account active
        </label>
      </div>
    </Modal>
  );
}

function ResetPasswordModal({ user, onClose, onDone }: { user: UserSummary; onClose: () => void; onDone: () => void }) {
  const { success, error: toastError } = useUiStore();
  const [password, setPassword] = useState('');
  const reset = useMutation({
    mutationFn: () => apiPost(`/users/${user.id}/reset-password`, { newPassword: password }),
    onSuccess: () => {
      success('Password reset', `New password set for ${user.username}.`);
      onDone();
    },
    onError: (err) => toastError('Reset failed', getErrorMessage(err)),
  });
  return (
    <Modal
      open
      onClose={onClose}
      title={`Reset password · ${user.username}`}
      size="sm"
      footer={
        <>
          <Button variant="ghost" size="sm" onClick={onClose}>Cancel</Button>
          <Button size="sm" loading={reset.isPending} disabled={password.length < 8} onClick={() => reset.mutate()}>Reset password</Button>
        </>
      }
    >
      <Input label="New password (min 8 characters)" type="password" value={password} onChange={(e) => setPassword(e.target.value)} />
      <p className="mt-2 text-[11px] text-b9-muted">The user will sign in with this password on next login.</p>
    </Modal>
  );
}

function RolePermissionsModal({
  role,
  permissions,
  onClose,
  onSaved,
}: {
  role: RoleRecord;
  permissions: PermissionRecord[];
  onClose: () => void;
  onSaved: () => void;
}) {
  const { success, error: toastError } = useUiStore();
  const [selected, setSelected] = useState<string[]>(role.permissions);

  const grouped = useMemo(() => {
    const m = new Map<string, PermissionRecord[]>();
    for (const p of permissions) {
      const mod = p.module ?? 'OTHER';
      if (!m.has(mod)) m.set(mod, []);
      m.get(mod)!.push(p);
    }
    return Array.from(m.entries()).sort((a, b) => a[0].localeCompare(b[0]));
  }, [permissions]);

  const save = useMutation({
    mutationFn: () => apiPut(`/roles/${role.id}/permissions`, { permissionCodes: selected }),
    onSuccess: () => {
      success('Permissions updated');
      onSaved();
    },
    onError: (err) => toastError('Update failed', getErrorMessage(err)),
  });

  return (
    <Modal
      open
      onClose={onClose}
      title={`Permissions · ${role.name}`}
      size="lg"
      footer={
        <>
          <Button variant="ghost" size="sm" onClick={onClose}>Cancel</Button>
          <Button size="sm" loading={save.isPending} onClick={() => save.mutate()}>Save permissions</Button>
        </>
      }
    >
      <div className="space-y-4">
        {grouped.map(([module, perms]) => (
          <div key={module}>
            <p className="b9-eyebrow mb-2">{module}</p>
            <div className="flex flex-wrap gap-2">
              {perms.map((p) => {
                const on = selected.includes(p.code);
                return (
                  <button
                    key={p.code}
                    onClick={() => setSelected((prev) => (on ? prev.filter((c) => c !== p.code) : [...prev, p.code]))}
                    className={clsx(
                      'rounded-lg border px-2.5 py-1 text-[11px] transition',
                      on ? 'border-b9-gold bg-b9-gold/10 text-b9-gold' : 'border-b9-border text-b9-muted hover:text-b9-ivory',
                    )}
                  >
                    {p.name}
                  </button>
                );
              })}
            </div>
          </div>
        ))}
      </div>
    </Modal>
  );
}

function ShiftForm({ users, onClose, onCreated }: { users: UserSummary[]; onClose: () => void; onCreated: () => void }) {
  const { success, error: toastError } = useUiStore();
  const [form, setForm] = useState({
    shiftDate: todayISO(),
    shiftName: 'EVENING',
    startTime: '17:00',
    endTime: '01:00',
    notes: '',
    userIds: [] as number[],
  });
  const create = useMutation({
    mutationFn: () =>
      apiPost('/shifts', {
        shiftDate: form.shiftDate,
        shiftName: form.shiftName,
        startTime: form.startTime,
        endTime: form.endTime,
        notes: form.notes.trim() || undefined,
        userIds: form.userIds,
      }),
    onSuccess: () => {
      success('Shift created');
      onCreated();
    },
    onError: (err) => toastError('Shift creation failed', getErrorMessage(err)),
  });

  return (
    <Modal
      open
      onClose={onClose}
      title="Create shift"
      size="md"
      footer={
        <>
          <Button variant="ghost" size="sm" onClick={onClose}>Cancel</Button>
          <Button size="sm" loading={create.isPending} onClick={() => create.mutate()}>Create shift</Button>
        </>
      }
    >
      <div className="grid gap-3 sm:grid-cols-2">
        <Input label="Date" type="date" value={form.shiftDate} onChange={(e) => setForm({ ...form, shiftDate: e.target.value })} />
        <Select label="Shift" value={form.shiftName} onChange={(e) => setForm({ ...form, shiftName: e.target.value })}>
          {['MORNING', 'AFTERNOON', 'EVENING', 'NIGHT'].map((s) => <option key={s} value={s}>{smartLabel(s)}</option>)}
        </Select>
        <Input label="Start time" type="time" value={form.startTime} onChange={(e) => setForm({ ...form, startTime: e.target.value })} />
        <Input label="End time" type="time" value={form.endTime} onChange={(e) => setForm({ ...form, endTime: e.target.value })} />
        <div className="sm:col-span-2">
          <label className="b9-label">Assign staff</label>
          <div className="flex flex-wrap gap-2">
            {users.map((u) => {
              const on = form.userIds.includes(u.id);
              return (
                <button
                  key={u.id}
                  onClick={() => setForm({ ...form, userIds: on ? form.userIds.filter((x) => x !== u.id) : [...form.userIds, u.id] })}
                  className={clsx(
                    'rounded-lg border px-2.5 py-1 text-[11px] transition',
                    on ? 'border-b9-gold bg-b9-gold/10 text-b9-gold' : 'border-b9-border text-b9-muted',
                  )}
                >
                  {u.fullName}
                </button>
              );
            })}
          </div>
        </div>
        <Textarea label="Notes" value={form.notes} onChange={(e) => setForm({ ...form, notes: e.target.value })} className="sm:col-span-2" />
      </div>
    </Modal>
  );
}
