import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { AlarmClock, CheckCircle2, Clock3, Pencil, Plus, Server, Trash2, X } from 'lucide-react';
import { useState } from 'react';
import type { FormEvent } from 'react';
import { useNavigate } from 'react-router-dom';
import { Badge, type BadgeVariant } from '@/components/ui/Badge';
import { Button } from '@/components/ui/Button';
import { Card } from '@/components/ui/Card';
import { EmptyState } from '@/components/ui/EmptyState';
import { Input } from '@/components/ui/Input';
import { Modal } from '@/components/ui/Modal';
import { Select } from '@/components/ui/Select';
import { Skeleton } from '@/components/ui/Skeleton';
import { useUserSettings } from '@/context/SettingsContext';
import { useToast } from '@/context/ToastContext';
import { WEEKDAYS } from '@/data/habitOptions';
import { habitService } from '@/services/habitService';
import { reminderService } from '@/services/notificationService';
import type { ReminderRequest, ReminderResponse, Weekday } from '@/types';
import { cn } from '@/utils/cn';
import { describeApiError } from '@/utils/errors';

interface ReminderFormState {
  habitId: string;
  reminderTime: string;
  weekdays: Weekday[];
  enabled: boolean;
  timezone: string;
}

interface SaveVariables {
  id: string | null;
  payload: ReminderRequest;
}

interface ToggleVariables {
  reminder: ReminderResponse;
  enabled: boolean;
}

const STATUS_VARIANTS: Record<'ACTIVE' | 'ARCHIVED', BadgeVariant> = {
  ACTIVE: 'success',
  ARCHIVED: 'muted',
};

const TIMEZONE_SUGGESTIONS = [
  'UTC',
  'America/New_York',
  'America/Chicago',
  'America/Denver',
  'America/Los_Angeles',
  'Europe/London',
  'Europe/Berlin',
  'Asia/Kolkata',
  'Asia/Tokyo',
  'Australia/Sydney',
  'Pacific/Kiritimati',
];

function emptyForm(timezone: string): ReminderFormState {
  return {
    habitId: '',
    reminderTime: '09:00',
    weekdays: [],
    enabled: true,
    timezone: timezone || 'UTC',
  };
}

function formFromReminder(reminder: ReminderResponse): ReminderFormState {
  return {
    habitId: reminder.habitId,
    reminderTime: reminder.reminderTime.slice(0, 5),
    weekdays: [...reminder.weekdays],
    enabled: reminder.enabled,
    timezone: reminder.timezone,
  };
}

function sortedWeekdays(weekdays: Weekday[]): Weekday[] {
  const order = new Map(WEEKDAYS.map((day, index) => [day.value, index]));
  return [...weekdays].sort((a, b) => (order.get(a) ?? 0) - (order.get(b) ?? 0));
}

function weekdaySummary(weekdays: Weekday[]): string {
  const ordered = sortedWeekdays(weekdays);
  if (ordered.length === 0 || ordered.length === 7) return 'Every day';
  return ordered.map((day) => WEEKDAYS.find((option) => option.value === day)?.short ?? day).join(', ');
}

/** Database-backed reminder management with real server-side delivery. */
export default function RemindersPage() {
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const { showToast } = useToast();
  const settingsContext = useUserSettings();
  const defaultTimezone = settingsContext?.settings?.timezone || 'UTC';

  const [modalOpen, setModalOpen] = useState(false);
  const [editingId, setEditingId] = useState<string | null>(null);
  const [form, setForm] = useState<ReminderFormState>(() => emptyForm(defaultTimezone));
  const [formError, setFormError] = useState<string | null>(null);
  const [deleteTarget, setDeleteTarget] = useState<ReminderResponse | null>(null);

  const remindersQuery = useQuery({
    queryKey: ['reminders', 'list'],
    queryFn: reminderService.listReminders,
  });
  const habitsQuery = useQuery({
    queryKey: ['habits', 'reminder-options'],
    queryFn: () => habitService.listHabits({ page: 0, size: 100, status: 'ALL' }),
  });

  const invalidate = () => {
    void queryClient.invalidateQueries({ queryKey: ['reminders'] });
    void queryClient.invalidateQueries({ queryKey: ['notifications'] });
  };

  const saveMutation = useMutation({
    mutationFn: ({ id, payload }: SaveVariables) =>
      id ? reminderService.updateReminder(id, payload) : reminderService.createReminder(payload),
    onSuccess: (_saved, variables) => {
      invalidate();
      closeModal();
      showToast(variables.id ? 'Reminder updated.' : 'Reminder created.', 'success');
    },
    onError: (cause: unknown) => {
      setFormError(describeApiError(cause, 'Unable to save this reminder.').message);
    },
  });

  const toggleMutation = useMutation({
    mutationFn: ({ reminder, enabled }: ToggleVariables) =>
      reminderService.toggleReminder(reminder.id, enabled),
    onSuccess: (_saved, variables) => {
      invalidate();
      showToast(variables.enabled ? 'Reminder enabled.' : 'Reminder disabled.', 'success');
    },
    onError: (cause: unknown) => {
      showToast(describeApiError(cause, 'Unable to update this reminder.').message, 'error');
    },
  });

  const deleteMutation = useMutation({
    mutationFn: (reminder: ReminderResponse) => reminderService.deleteReminder(reminder.id),
    onSuccess: () => {
      invalidate();
      setDeleteTarget(null);
      showToast('Reminder deleted.', 'success');
    },
    onError: (cause: unknown) => {
      showToast(describeApiError(cause, 'Unable to delete this reminder.').message, 'error');
    },
  });

  function closeModal() {
    setModalOpen(false);
    setEditingId(null);
    setFormError(null);
  }

  function openCreate() {
    setEditingId(null);
    setForm(emptyForm(defaultTimezone));
    setFormError(null);
    setModalOpen(true);
  }

  function openEdit(reminder: ReminderResponse) {
    setEditingId(reminder.id);
    setForm(formFromReminder(reminder));
    setFormError(null);
    setModalOpen(true);
  }

  function toggleWeekday(day: Weekday) {
    setForm((previous) => ({
      ...previous,
      weekdays: previous.weekdays.includes(day)
        ? previous.weekdays.filter((value) => value !== day)
        : [...previous.weekdays, day],
    }));
  }

  function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!form.habitId) {
      setFormError('Choose a habit.');
      return;
    }
    if (!form.reminderTime) {
      setFormError('Choose a reminder time.');
      return;
    }
    if (!form.timezone.trim()) {
      setFormError('Enter a valid timezone.');
      return;
    }
    setFormError(null);
    saveMutation.mutate({
      id: editingId,
      payload: {
        habitId: form.habitId,
        reminderTime: form.reminderTime.length === 5 ? `${form.reminderTime}:00` : form.reminderTime,
        weekdays: sortedWeekdays(form.weekdays),
        enabled: form.enabled,
        timezone: form.timezone.trim(),
      },
    });
  }

  const reminders = remindersQuery.data ?? [];
  const habits = habitsQuery.data?.content ?? [];
  const activeHabits = habits.filter((habit) => habit.status === 'ACTIVE');
  const preferencesMuted =
    settingsContext?.settings?.notificationsEnabled === false ||
    settingsContext?.settings?.dailyReminder === false;

  if (remindersQuery.isLoading || habitsQuery.isLoading) {
    return (
      <div className="space-y-5 fade-in-up">
        <Skeleton className="h-32 w-full rounded-xl" />
        <Skeleton className="h-72 w-full rounded-xl" />
      </div>
    );
  }

  if (remindersQuery.isError || habitsQuery.isError) {
    return (
      <Card className="flex flex-wrap items-center justify-between gap-3 fade-in-up">
        <p role="alert" className="text-sm font-medium text-destructive">
          {describeApiError(
            remindersQuery.error ?? habitsQuery.error,
            'Unable to load reminders.',
          ).message}
        </p>
        <Button
          variant="secondary"
          onClick={() => {
            void remindersQuery.refetch();
            void habitsQuery.refetch();
          }}
        >
          Retry
        </Button>
      </Card>
    );
  }

  return (
    <div className="space-y-6 fade-in-up">
      <Card>
        <div className="flex flex-wrap items-start justify-between gap-4">
          <div>
            <div className="flex flex-wrap items-center gap-2">
              <Badge variant="primary">
                <Server size={12} /> Server-side delivery
              </Badge>
              {preferencesMuted && <Badge variant="warning">Notifications muted in preferences</Badge>}
            </div>
            <h1 className="mt-3 text-3xl font-bold text-text">Reminders</h1>
            <p className="mt-1 max-w-2xl text-sm text-text-secondary">
              Reminders are stored in the database and delivered by scheduled backend jobs to your
              notification center. They run even when this browser tab is closed.
            </p>
          </div>
          <div className="flex flex-wrap gap-2">
            <Button href="/notifications" variant="secondary" icon={CheckCircle2}>
              Notification center
            </Button>
            <Button icon={Plus} onClick={openCreate} disabled={activeHabits.length === 0}>
              New reminder
            </Button>
          </div>
        </div>
        <p className="mt-4 flex items-center gap-2 text-xs text-muted">
          <Clock3 size={14} /> Times are interpreted in each reminder's timezone. No browser timer is
          used for delivery.
        </p>
      </Card>

      <Card>
        <div className="flex items-center justify-between gap-3">
          <h2 className="text-lg font-semibold text-text">Your reminders ({reminders.length})</h2>
          <Button variant="ghost" size="sm" onClick={() => void remindersQuery.refetch()}>
            Refresh
          </Button>
        </div>

        <div className="mt-5">
          {reminders.length === 0 ? (
            <EmptyState
              icon={AlarmClock}
              title="No reminders yet"
              description={
                activeHabits.length === 0
                  ? 'Create an active habit first, then add a server-side reminder for it.'
                  : 'Add a reminder and the scheduler will notify you when the habit is due.'
              }
              action={
                activeHabits.length === 0
                  ? { label: 'Create a habit', onClick: () => navigate('/habits') }
                  : { label: 'Add a reminder', onClick: openCreate }
              }
            />
          ) : (
            <ul className="space-y-3">
              {reminders.map((reminder) => (
                <li
                  key={reminder.id}
                  className={cn(
                    'flex flex-wrap items-center gap-3 rounded-xl border p-4',
                    reminder.enabled ? 'border-border bg-surface/50' : 'border-border bg-transparent',
                  )}
                >
                  <div
                    className={cn(
                      'flex h-10 w-10 shrink-0 items-center justify-center rounded-lg',
                      reminder.enabled ? 'bg-primary/10 text-primary' : 'bg-surface text-muted',
                    )}
                  >
                    <AlarmClock size={18} />
                  </div>
                  <div className="min-w-0 flex-1">
                    <div className="flex flex-wrap items-center gap-2">
                      <p className="text-sm font-semibold text-text">{reminder.habitName}</p>
                      <Badge variant={STATUS_VARIANTS[reminder.habitStatus]}>
                        {reminder.habitStatus.toLowerCase()}
                      </Badge>
                      <Badge variant={reminder.enabled ? 'success' : 'muted'}>
                        {reminder.enabled ? 'Enabled' : 'Disabled'}
                      </Badge>
                    </div>
                    <p className="mt-1 text-xs text-text-secondary">
                      {reminder.reminderTime.slice(0, 5)} · {weekdaySummary(reminder.weekdays)} ·{' '}
                      {reminder.timezone}
                    </p>
                    {reminder.habitStatus === 'ARCHIVED' && (
                      <p className="mt-1 text-xs text-warning">
                        Archived habits are skipped by the scheduler until restored.
                      </p>
                    )}
                  </div>
                  <div className="flex flex-wrap items-center gap-1">
                    <Button
                      size="sm"
                      variant="secondary"
                      icon={reminder.enabled ? X : CheckCircle2}
                      disabled={toggleMutation.isPending}
                      onClick={() =>
                        toggleMutation.mutate({ reminder, enabled: !reminder.enabled })
                      }
                    >
                      {reminder.enabled ? 'Disable' : 'Enable'}
                    </Button>
                    <Button
                      size="sm"
                      variant="ghost"
                      icon={Pencil}
                      onClick={() => openEdit(reminder)}
                    >
                      Edit
                    </Button>
                    <Button
                      size="sm"
                      variant="ghost"
                      icon={Trash2}
                      onClick={() => setDeleteTarget(reminder)}
                    >
                      Delete
                    </Button>
                  </div>
                </li>
              ))}
            </ul>
          )}
        </div>
      </Card>

      <Modal
        open={modalOpen}
        onClose={closeModal}
        title={editingId ? 'Edit reminder' : 'Create a reminder'}
        description="The backend checks your schedule, timezone and completed habits before delivering."
        maxWidth="max-w-lg"
      >
        <form className="space-y-4" onSubmit={handleSubmit}>
          <Select
            label="Habit"
            value={form.habitId}
            disabled={Boolean(editingId) || saveMutation.isPending}
            onChange={(event) => setForm((previous) => ({ ...previous, habitId: event.target.value }))}
            help={editingId ? 'To change the habit, delete this reminder and create a new one.' : undefined}
          >
            <option value="">Select an active habit</option>
            {activeHabits.map((habit) => (
              <option key={habit.id} value={habit.id}>
                {habit.name}
              </option>
            ))}
            {editingId &&
              !activeHabits.some((habit) => habit.id === form.habitId) && (
                <option value={form.habitId}>
                  {reminders.find((item) => item.id === editingId)?.habitName ?? 'Current habit'}
                  {' (archived)'}
                </option>
              )}
          </Select>

          <div className="grid gap-4 sm:grid-cols-2">
            <Input
              label="Reminder time"
              type="time"
              value={form.reminderTime}
              disabled={saveMutation.isPending}
              onChange={(event) =>
                setForm((previous) => ({ ...previous, reminderTime: event.target.value }))
              }
            />
            <Input
              label="Timezone"
              list="reminder-timezones"
              value={form.timezone}
              disabled={saveMutation.isPending}
              onChange={(event) =>
                setForm((previous) => ({ ...previous, timezone: event.target.value }))
              }
            />
          </div>
          <datalist id="reminder-timezones">
            {TIMEZONE_SUGGESTIONS.map((zone) => (
              <option key={zone} value={zone} />
            ))}
          </datalist>

          <div>
            <p className="text-sm font-medium text-text-secondary">Delivery days</p>
            <p className="mt-0.5 text-xs text-muted">
              Select no days to deliver every day that the habit is scheduled.
            </p>
            <div className="mt-2 flex flex-wrap gap-2">
              {WEEKDAYS.map((day) => {
                const selected = form.weekdays.includes(day.value);
                return (
                  <button
                    key={day.value}
                    type="button"
                    aria-pressed={selected}
                    title={day.label}
                    disabled={saveMutation.isPending}
                    onClick={() => toggleWeekday(day.value)}
                    className={cn(
                      'rounded-lg border px-3 py-1.5 text-xs font-semibold transition-colors',
                      selected
                        ? 'border-primary bg-primary text-primary-foreground'
                        : 'border-border bg-card text-text-secondary hover:bg-card-hover hover:text-text',
                    )}
                  >
                    {day.short}
                  </button>
                );
              })}
            </div>
          </div>

          <label className="flex cursor-pointer items-center gap-3 rounded-lg border border-border bg-card p-3">
            <input
              type="checkbox"
              checked={form.enabled}
              disabled={saveMutation.isPending}
              onChange={(event) =>
                setForm((previous) => ({ ...previous, enabled: event.target.checked }))
              }
              className="h-4 w-4 accent-primary"
            />
            <span>
              <span className="block text-sm font-medium text-text">Enabled</span>
              <span className="block text-xs text-muted">
                Disabled reminders remain saved but are skipped by the scheduler.
              </span>
            </span>
          </label>

          {formError && (
            <p role="alert" className="text-sm font-medium text-destructive">
              {formError}
            </p>
          )}

          <div className="flex justify-end gap-3">
            <Button variant="secondary" onClick={closeModal} disabled={saveMutation.isPending}>
              Cancel
            </Button>
            <Button type="submit" loading={saveMutation.isPending}>
              {editingId ? 'Save changes' : 'Create reminder'}
            </Button>
          </div>
        </form>
      </Modal>

      <Modal
        open={deleteTarget !== null}
        onClose={() => setDeleteTarget(null)}
        title="Delete reminder?"
        description={`The reminder for ${deleteTarget?.habitName ?? 'this habit'} will be removed from the server.`}
        footer={
          <>
            <Button variant="secondary" onClick={() => setDeleteTarget(null)}>
              Cancel
            </Button>
            <Button
              variant="danger"
              loading={deleteMutation.isPending}
              onClick={() => deleteTarget && deleteMutation.mutate(deleteTarget)}
            >
              Delete reminder
            </Button>
          </>
        }
      />
    </div>
  );
}
