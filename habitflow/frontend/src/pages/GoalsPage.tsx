import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  AlertCircle,
  CalendarDays,
  CheckCircle2,
  Pencil,
  Plus,
  Target,
  Trash2,
  X,
} from 'lucide-react';
import { useEffect, useMemo, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { Badge, type BadgeVariant } from '@/components/ui/Badge';
import { Button } from '@/components/ui/Button';
import { Card } from '@/components/ui/Card';
import { EmptyState } from '@/components/ui/EmptyState';
import { Input } from '@/components/ui/Input';
import { Modal } from '@/components/ui/Modal';
import { ProgressBar } from '@/components/ui/ProgressBar';
import { Select } from '@/components/ui/Select';
import { Skeleton } from '@/components/ui/Skeleton';
import { Textarea } from '@/components/ui/Textarea';
import { useAuth } from '@/context/AuthContext';
import { useToast } from '@/context/ToastContext';
import { goalService } from '@/services/goalService';
import { habitService } from '@/services/habitService';
import type {
  GoalRequest,
  GoalResponse,
  GoalStatus,
  GoalStatusFilter,
  GoalType,
} from '@/types';
import { dateKeyInTimeZone } from '@/utils/date';
import { describeApiError } from '@/utils/errors';
import { formatHabitDate } from '@/utils/habitPresentation';

interface GoalFormState {
  title: string;
  description: string;
  goalType: GoalType;
  targetValue: string;
  startDate: string;
  deadline: string;
  habitIds: string[];
}

interface SaveVariables {
  id: string | null;
  payload: GoalRequest;
}

const FILTERS: { value: GoalStatusFilter; label: string }[] = [
  { value: 'ALL', label: 'All' },
  { value: 'ACTIVE', label: 'Active' },
  { value: 'COMPLETED', label: 'Completed' },
  { value: 'FAILED', label: 'Failed' },
  { value: 'CANCELLED', label: 'Cancelled' },
];

const STATUS_VARIANTS: Record<GoalStatus, BadgeVariant> = {
  ACTIVE: 'primary',
  COMPLETED: 'success',
  FAILED: 'danger',
  CANCELLED: 'muted',
};

function emptyForm(timeZone: string): GoalFormState {
  return {
    title: '',
    description: '',
    goalType: 'DAILY',
    targetValue: '1',
    startDate: dateKeyInTimeZone(timeZone),
    deadline: '',
    habitIds: [],
  };
}

function formFromGoal(goal: GoalResponse): GoalFormState {
  return {
    title: goal.title,
    description: goal.description ?? '',
    goalType: goal.goalType,
    targetValue: String(goal.targetValue),
    startDate: goal.startDate,
    deadline: goal.deadline ?? '',
    habitIds: goal.habits.map((habit) => habit.habitId),
  };
}

export default function GoalsPage() {
  const queryClient = useQueryClient();
  const { user } = useAuth();
  const timezone = user?.timezone ?? 'UTC';
  const { showToast } = useToast();
  const [searchParams, setSearchParams] = useSearchParams();
  const [filter, setFilter] = useState<GoalStatusFilter>('ALL');
  const [modalOpen, setModalOpen] = useState(false);
  const [editingId, setEditingId] = useState<string | null>(null);
  const [form, setForm] = useState<GoalFormState>(() => emptyForm(timezone));
  const [formError, setFormError] = useState<string | null>(null);
  const [deleteTarget, setDeleteTarget] = useState<GoalResponse | null>(null);

  // Dashboard "Set a goal" links here with ?create=1 so the action opens the form directly.
  useEffect(() => {
    if (searchParams.get('create') !== '1') return;
    setEditingId(null);
    setForm(emptyForm(timezone));
    setFormError(null);
    setModalOpen(true);
    const next = new URLSearchParams(searchParams);
    next.delete('create');
    setSearchParams(next, { replace: true });
  }, [searchParams, setSearchParams, timezone]);

  const goalsQuery = useQuery({
    queryKey: ['goals', filter],
    queryFn: () => goalService.listGoals(filter),
  });
  const summaryQuery = useQuery({
    queryKey: ['goals', 'summary'],
    queryFn: goalService.getSummary,
  });
  const habitsQuery = useQuery({
    queryKey: ['habits', 'goal-options'],
    queryFn: () => habitService.listHabits({ page: 0, size: 100 }),
  });

  const invalidateGoals = () => {
    void queryClient.invalidateQueries({ queryKey: ['goals'] });
    void queryClient.invalidateQueries({ queryKey: ['achievements'] });
    void queryClient.invalidateQueries({ queryKey: ['gamification'] });
    void queryClient.invalidateQueries({ queryKey: ['notifications'] });
  };

  const saveMutation = useMutation({
    mutationFn: ({ id, payload }: SaveVariables) =>
      id ? goalService.updateGoal(id, payload) : goalService.createGoal(payload),
    onSuccess: (_goal, variables) => {
      invalidateGoals();
      closeModal();
      showToast(variables.id ? 'Goal updated.' : 'Goal created.', 'success');
    },
    onError: (cause: unknown) => {
      setFormError(describeApiError(cause, 'Unable to save this goal.').message);
    },
  });

  const cancelMutation = useMutation({
    mutationFn: (goal: GoalResponse) => goalService.cancelGoal(goal.id),
    onSuccess: () => {
      invalidateGoals();
      showToast('Goal cancelled.', 'success');
    },
    onError: (cause: unknown) => {
      showToast(describeApiError(cause, 'Unable to cancel this goal.').message, 'error');
    },
  });

  const deleteMutation = useMutation({
    mutationFn: (goal: GoalResponse) => goalService.deleteGoal(goal.id),
    onSuccess: () => {
      invalidateGoals();
      setDeleteTarget(null);
      showToast('Goal deleted.', 'success');
    },
    onError: (cause: unknown) => {
      showToast(describeApiError(cause, 'Unable to delete this goal.').message, 'error');
    },
  });

  const habits = useMemo(() => habitsQuery.data?.content ?? [], [habitsQuery.data]);
  const goals = goalsQuery.data ?? [];
  const summary = summaryQuery.data;

  const openCreate = () => {
    setEditingId(null);
    setForm(emptyForm(timezone));
    setFormError(null);
    setModalOpen(true);
  };

  const openEdit = (goal: GoalResponse) => {
    setEditingId(goal.id);
    setForm(formFromGoal(goal));
    setFormError(null);
    setModalOpen(true);
  };

  const closeModal = () => {
    setModalOpen(false);
    setEditingId(null);
    setForm(emptyForm(timezone));
    setFormError(null);
  };

  const toggleHabit = (habitId: string) => {
    setForm((current) => ({
      ...current,
      habitIds: current.habitIds.includes(habitId)
        ? current.habitIds.filter((id) => id !== habitId)
        : [...current.habitIds, habitId],
    }));
  };

  const submit = () => {
    const title = form.title.trim();
    const targetValue = Number(form.targetValue);
    if (!title) {
      setFormError('Goal title is required.');
      return;
    }
    if (!Number.isInteger(targetValue) || targetValue < 1) {
      setFormError('Target must be a whole number of at least 1.');
      return;
    }
    if (!form.startDate) {
      setFormError('Start date is required.');
      return;
    }
    if (form.goalType === 'CUSTOM' && !form.deadline) {
      setFormError('Custom goals require a deadline.');
      return;
    }
    if (form.deadline && form.deadline < form.startDate) {
      setFormError('Deadline must be on or after the start date.');
      return;
    }
    if (form.habitIds.length === 0) {
      setFormError('Link at least one habit so progress can be calculated.');
      return;
    }

    const payload: GoalRequest = {
      title,
      description: form.description.trim() || null,
      goalType: form.goalType,
      targetValue,
      startDate: form.startDate,
      deadline: form.deadline || null,
      habitIds: form.habitIds,
    };
    setFormError(null);
    saveMutation.mutate({ id: editingId, payload });
  };

  return (
    <div className="space-y-8 fade-in-up">
      <header className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <h1 className="text-3xl font-bold text-text">Goals</h1>
          <p className="mt-1 text-sm text-text-secondary">
            Set real targets and measure them against your tracked habit completions.
          </p>
        </div>
        <Button icon={Plus} onClick={openCreate}>
          Add Goal
        </Button>
      </header>

      <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-4">
        {summaryQuery.isLoading ? (
          Array.from({ length: 4 }, (_, index) => (
            <Card key={index}>
              <Skeleton className="h-8 w-16" />
              <Skeleton className="mt-3 h-4 w-28" />
            </Card>
          ))
        ) : summaryQuery.isError ? (
          <Card className="sm:col-span-2 xl:col-span-4">
            <div className="flex flex-wrap items-center justify-between gap-3">
              <p role="alert" className="text-sm font-medium text-destructive">
                {describeApiError(summaryQuery.error, 'Unable to load goal statistics.').message}
              </p>
              <Button variant="secondary" onClick={() => void summaryQuery.refetch()}>
                Retry
              </Button>
            </div>
          </Card>
        ) : (
          <>
            <Card>
              <p className="text-3xl font-bold text-text">{summary?.totalGoals ?? 0}</p>
              <p className="mt-1 text-sm text-text-secondary">Total goals</p>
            </Card>
            <Card>
              <p className="text-3xl font-bold text-text">{summary?.activeGoals ?? 0}</p>
              <p className="mt-1 text-sm text-text-secondary">Active goals</p>
            </Card>
            <Card>
              <p className="text-3xl font-bold text-text">{summary?.completedGoals ?? 0}</p>
              <p className="mt-1 text-sm text-text-secondary">Completed goals</p>
            </Card>
            <Card>
              <p className="text-3xl font-bold text-text">
                {Math.round(summary?.overallProgressPercentage ?? 0)}%
              </p>
              <p className="mt-1 text-sm text-text-secondary">Overall progress</p>
              <ProgressBar
                value={summary?.overallProgressPercentage ?? 0}
                showLabel={false}
                size="sm"
                className="mt-3"
              />
            </Card>
          </>
        )}
      </div>

      <Card>
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div>
            <h2 className="text-lg font-semibold text-text">Your goals</h2>
            <p className="mt-1 text-sm text-text-secondary">
              Filter by status to focus on what needs attention.
            </p>
          </div>
          <div className="flex flex-wrap gap-2" role="group" aria-label="Filter goals by status">
            {FILTERS.map((option) => (
              <button
                key={option.value}
                type="button"
                onClick={() => setFilter(option.value)}
                className={
                  filter === option.value
                    ? 'rounded-full bg-primary px-3 py-1.5 text-xs font-semibold text-white'
                    : 'rounded-full border border-border px-3 py-1.5 text-xs font-medium text-text-secondary transition-colors hover:bg-surface'
                }
              >
                {option.label}
              </button>
            ))}
          </div>
        </div>

        <div className="mt-5">
          {goalsQuery.isLoading ? (
            <div className="grid grid-cols-1 gap-4 lg:grid-cols-2">
              {Array.from({ length: 4 }, (_, index) => (
                <div key={index} className="space-y-3 rounded-2xl border border-border p-4">
                  <Skeleton className="h-5 w-2/5" />
                  <Skeleton className="h-3 w-1/3" />
                  <Skeleton className="h-2 w-full" />
                  <Skeleton className="h-3 w-1/2" />
                </div>
              ))}
            </div>
          ) : goalsQuery.isError ? (
            <div className="flex flex-wrap items-center justify-between gap-3">
              <p role="alert" className="text-sm font-medium text-destructive">
                {describeApiError(goalsQuery.error, 'Unable to load your goals.').message}
              </p>
              <Button variant="secondary" onClick={() => void goalsQuery.refetch()}>
                Retry
              </Button>
            </div>
          ) : goals.length === 0 ? (
            <EmptyState
              icon={Target}
              title={filter === 'ALL' ? 'No goals yet' : `No ${filter.toLowerCase()} goals`}
              description="Create a goal linked to your habits to see automatic progress here."
              action={{ label: 'Add Goal', onClick: openCreate }}
            />
          ) : (
            <ul className="grid grid-cols-1 gap-4 lg:grid-cols-2">
              {goals.map((goal) => (
                <li
                  key={goal.id}
                  className="flex flex-col gap-3 rounded-2xl border border-border bg-surface p-4"
                >
                  <div className="flex flex-wrap items-start justify-between gap-2">
                    <div className="min-w-0">
                      <p className="truncate font-semibold text-text">{goal.title}</p>
                      {goal.description && (
                        <p className="mt-1 line-clamp-2 text-xs text-text-secondary">
                          {goal.description}
                        </p>
                      )}
                    </div>
                    <div className="flex flex-wrap items-center gap-2">
                      <Badge variant={STATUS_VARIANTS[goal.status]}>{goal.status.toLowerCase()}</Badge>
                      <Badge variant="neutral">{goal.goalType.toLowerCase()}</Badge>
                    </div>
                  </div>

                  <div>
                    <div className="mb-2 flex items-center justify-between gap-3 text-sm">
                      <span className="font-medium text-text">
                        {goal.currentProgress} / {goal.targetValue}
                      </span>
                      <span className="text-text-secondary">{goal.progressPercentage.toFixed(0)}%</span>
                    </div>
                    <ProgressBar
                      value={goal.progressPercentage}
                      showLabel={false}
                      barClassName={
                        goal.status === 'COMPLETED'
                          ? 'bg-accent'
                          : goal.status === 'FAILED'
                            ? 'bg-destructive'
                            : undefined
                      }
                    />
                  </div>

                  <div className="flex flex-wrap items-center gap-x-4 gap-y-1 text-xs text-text-secondary">
                    <span className="inline-flex items-center gap-1">
                      <CalendarDays size={13} /> Started {formatHabitDate(goal.startDate)}
                    </span>
                    <span>
                      Deadline:{' '}
                      <span className={goal.overdue ? 'font-semibold text-destructive' : ''}>
                        {goal.deadline ? formatHabitDate(goal.deadline) : 'Open-ended'}
                      </span>
                    </span>
                    {goal.daysRemaining !== null && !goal.overdue && (
                      <span>{goal.daysRemaining} day{goal.daysRemaining === 1 ? '' : 's'} left</span>
                    )}
                  </div>

                  {goal.habits.length > 0 && (
                    <div className="flex flex-wrap gap-1.5">
                      {goal.habits.map((habit) => (
                        <span
                          key={habit.habitId}
                          className="rounded-full border border-border px-2 py-0.5 text-[11px] text-text-secondary"
                        >
                          {habit.habitName}
                        </span>
                      ))}
                    </div>
                  )}

                  {goal.overdue && (
                    <p className="flex items-center gap-1.5 text-xs font-medium text-destructive">
                      <AlertCircle size={13} /> Deadline passed before the target was reached.
                    </p>
                  )}

                  <div className="mt-auto flex flex-wrap gap-2 pt-1">
                    <Button
                      size="sm"
                      variant="secondary"
                      icon={Pencil}
                      onClick={() => openEdit(goal)}
                    >
                      Edit
                    </Button>
                    {goal.status === 'ACTIVE' && (
                      <Button
                        size="sm"
                        variant="ghost"
                        icon={X}
                        loading={cancelMutation.isPending && cancelMutation.variables?.id === goal.id}
                        onClick={() => cancelMutation.mutate(goal)}
                      >
                        Cancel
                      </Button>
                    )}
                    <Button
                      size="sm"
                      variant="ghost"
                      icon={Trash2}
                      className="text-destructive"
                      onClick={() => setDeleteTarget(goal)}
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
        title={editingId ? 'Edit goal' : 'New goal'}
        description="Targets are measured from real habit completions."
        maxWidth="max-w-2xl"
        footer={
          <>
            <Button variant="secondary" onClick={closeModal}>
              Cancel
            </Button>
            <Button onClick={submit} loading={saveMutation.isPending}>
              {editingId ? 'Save changes' : 'Create goal'}
            </Button>
          </>
        }
      >
        <div className="space-y-4">
          {formError && (
            <p role="alert" className="rounded-lg bg-destructive/10 px-3 py-2 text-sm text-destructive">
              {formError}
            </p>
          )}

          <Input
            label="Goal title"
            placeholder="e.g. Work out 3 times this week"
            value={form.title}
            onChange={(event) => setForm({ ...form, title: event.target.value })}
            maxLength={120}
          />

          <Textarea
            label="Description (optional)"
            placeholder="Add a little context for this target."
            value={form.description}
            onChange={(event) => setForm({ ...form, description: event.target.value })}
            maxLength={500}
          />

          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
            <Select
              label="Target type"
              value={form.goalType}
              onChange={(event) => setForm({ ...form, goalType: event.target.value as GoalType })}
            >
              <option value="DAILY">Daily</option>
              <option value="WEEKLY">Weekly</option>
              <option value="MONTHLY">Monthly</option>
              <option value="CUSTOM">Custom range</option>
            </Select>
            <Input
              label="Target value"
              type="number"
              min={1}
              max={1000000}
              value={form.targetValue}
              onChange={(event) => setForm({ ...form, targetValue: event.target.value })}
              help="Number of scheduled completions in the target window."
            />
            <Input
              label="Start date"
              type="date"
              value={form.startDate}
              onChange={(event) => setForm({ ...form, startDate: event.target.value })}
            />
            <Input
              label={form.goalType === 'CUSTOM' ? 'Deadline (required)' : 'Deadline (optional)'}
              type="date"
              value={form.deadline}
              onChange={(event) => setForm({ ...form, deadline: event.target.value })}
              help={form.goalType === 'CUSTOM' ? 'Custom targets need an end date.' : undefined}
            />
          </div>

          <div>
            <p className="mb-2 text-sm font-medium text-text-secondary">Linked habits</p>
            {habitsQuery.isLoading ? (
              <div className="space-y-2">
                <Skeleton className="h-9 w-full" />
                <Skeleton className="h-9 w-full" />
              </div>
            ) : habitsQuery.isError ? (
              <div className="rounded-lg border border-destructive/30 bg-destructive/5 p-4">
                <p role="alert" className="text-sm font-medium text-destructive">
                  {describeApiError(habitsQuery.error, 'Unable to load your habits.').message}
                </p>
                <Button
                  type="button"
                  size="sm"
                  variant="secondary"
                  className="mt-2"
                  onClick={() => void habitsQuery.refetch()}
                >
                  Retry
                </Button>
              </div>
            ) : habits.length === 0 ? (
              <p className="rounded-lg border border-dashed border-border p-4 text-sm text-text-secondary">
                You need at least one habit before creating a goal.
              </p>
            ) : (
              <div className="max-h-52 space-y-2 overflow-y-auto rounded-lg border border-border p-2">
                {habits.map((habit) => {
                  const checked = form.habitIds.includes(habit.id);
                  return (
                    <label
                      key={habit.id}
                      className={`flex cursor-pointer items-center gap-3 rounded-lg px-2 py-2 transition-colors ${
                        checked ? 'bg-primary/10' : 'hover:bg-surface'
                      }`}
                    >
                      <input
                        type="checkbox"
                        checked={checked}
                        onChange={() => toggleHabit(habit.id)}
                        className="h-4 w-4 accent-[var(--color-primary)]"
                      />
                      <span className="min-w-0 flex-1">
                        <span className="block truncate text-sm font-medium text-text">
                          {habit.name}
                        </span>
                        <span className="block truncate text-xs text-text-secondary">
                          {habit.categoryName} · {habit.scheduleSummary}
                        </span>
                      </span>
                      {habit.status === 'ARCHIVED' && <Badge variant="muted">archived</Badge>}
                    </label>
                  );
                })}
              </div>
            )}
          </div>
        </div>
      </Modal>

      <Modal
        open={deleteTarget !== null}
        onClose={() => setDeleteTarget(null)}
        title="Delete goal?"
        description={`“${deleteTarget?.title ?? ''}” will be permanently removed. Completed habit history is not affected.`}
        footer={
          <>
            <Button variant="secondary" onClick={() => setDeleteTarget(null)}>
              Keep goal
            </Button>
            <Button
              variant="danger"
              icon={Trash2}
              loading={deleteMutation.isPending}
              onClick={() => deleteTarget && deleteMutation.mutate(deleteTarget)}
            >
              Delete
            </Button>
          </>
        }
      >
        <p className="flex items-center gap-2 text-sm text-text-secondary">
          <CheckCircle2 size={16} /> Your habit logs and streaks stay intact.
        </p>
      </Modal>
    </div>
  );
}
