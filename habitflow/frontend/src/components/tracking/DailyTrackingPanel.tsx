import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { CalendarDays, Check, RotateCcw } from 'lucide-react';
import { useState, type ReactNode } from 'react';
import { HABIT_ICON_COMPONENTS } from '@/components/habits/habitIcons';
import { Badge } from '@/components/ui/Badge';
import { Button } from '@/components/ui/Button';
import { Card } from '@/components/ui/Card';
import { Input } from '@/components/ui/Input';
import { ProgressBar } from '@/components/ui/ProgressBar';
import { Skeleton } from '@/components/ui/Skeleton';
import { useAuth } from '@/context/AuthContext';
import { trackingService } from '@/services/trackingService';
import type { DailyProgress, TrackedHabit } from '@/types';
import { invalidateHabitData } from '@/utils/cache';
import { dateKeyInTimeZone } from '@/utils/date';
import { describeApiError } from '@/utils/errors';
import { formatCompletionTimestamp } from '@/utils/habitPresentation';
import { useToast } from '@/context/ToastContext';

interface TrackingAction {
  habitId: string;
  completed: boolean;
}

interface DailyTrackingPanelProps {
  className?: string;
}

/** Shared completion UI for the Dashboard and Habits pages. */
export function DailyTrackingPanel({ className }: DailyTrackingPanelProps) {
  const queryClient = useQueryClient();
  const { showToast } = useToast();
  const { user } = useAuth();
  const [selectedDate, setSelectedDate] = useState('');
  const [actionError, setActionError] = useState<string | null>(null);

  const userId = user?.id ?? 'anonymous';
  const timezoneKey = user?.timezone ?? 'UTC';
  const todayQuery = useQuery({
    queryKey: ['tracking', userId, 'today', timezoneKey],
    queryFn: trackingService.getTodayProgress,
  });
  const progressQuery = useQuery<DailyProgress>({
    queryKey: ['tracking', userId, selectedDate || 'today', timezoneKey],
    queryFn: () =>
      selectedDate ? trackingService.getDateProgress(selectedDate) : trackingService.getTodayProgress(),
  });

  const maxDate = todayQuery.data?.date ?? dateKeyInTimeZone(timezoneKey);
  const progress = progressQuery.data;
  const dateValue = selectedDate || progress?.date || maxDate;
  const actionDate = selectedDate || progress?.date;
  const viewingToday = !selectedDate || selectedDate === maxDate;

  const mutation = useMutation({
    mutationFn: ({ habitId, completed }: TrackingAction) =>
      completed
        ? trackingService.undoCompletion(habitId, actionDate)
        : trackingService.completeHabit(habitId, actionDate),
    onSuccess: (_log, variables) => {
      setActionError(null);
      invalidateHabitData(queryClient);
      showToast(
        variables.completed ? 'Completion undone.' : 'Habit completed.',
        'success',
      );
    },
    onError: (cause: unknown) => {
      const described = describeApiError(cause, 'Unable to update this completion.');
      setActionError(described.message);
      showToast(described.message, 'error');
    },
  });

  const completedHabits = progress?.habits.filter((entry) => entry.completed) ?? [];
  const pendingHabits = progress?.habits.filter((entry) => !entry.completed) ?? [];

  const retry = (): void => {
    void progressQuery.refetch();
    void todayQuery.refetch();
  };

  const renderHabit = (entry: TrackedHabit): ReactNode => {
    const Icon = HABIT_ICON_COMPONENTS[entry.habit.icon];
    const isBusy = mutation.isPending && mutation.variables?.habitId === entry.habit.id;
    return (
      <li
        key={entry.habit.id}
        className="flex items-center gap-3 rounded-xl border border-border bg-surface p-3"
      >
        <div
          className="flex h-9 w-9 shrink-0 items-center justify-center rounded-lg border"
          style={{
            backgroundColor: `${entry.habit.color}22`,
            borderColor: `${entry.habit.color}55`,
            color: entry.habit.color,
          }}
        >
          <Icon size={17} />
        </div>
        <div className="min-w-0 flex-1">
          <p className="truncate font-medium text-text">{entry.habit.name}</p>
          <p className="truncate text-xs text-text-secondary">
            {entry.completed && entry.log
              ? `Completed ${formatCompletionTimestamp(entry.log.completedAt)}`
              : entry.habit.scheduleSummary}
          </p>
        </div>
        <Button
          size="sm"
          variant={entry.completed ? 'secondary' : 'primary'}
          icon={entry.completed ? RotateCcw : Check}
          disabled={!progress || mutation.isPending}
          loading={isBusy}
          aria-label={`${entry.completed ? 'Undo' : 'Complete'} ${entry.habit.name}`}
          onClick={() =>
            mutation.mutate({ habitId: entry.habit.id, completed: entry.completed })
          }
        >
          {entry.completed ? 'Undo' : 'Complete'}
        </Button>
      </li>
    );
  };

  return (
    <Card className={className}>
      <div className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <div className="flex flex-wrap items-center gap-2">
            <h2 className="text-lg font-semibold text-text">
              {viewingToday ? "Today's progress" : 'Daily progress'}
            </h2>
            <Badge variant="neutral">{dateValue}</Badge>
          </div>
          <p className="mt-1 text-sm text-text-secondary">
            Only active habits scheduled for this day are counted.
          </p>
        </div>
        <div className="flex flex-wrap items-end gap-2">
          <Input
            type="date"
            label="Tracking date"
            value={dateValue}
            max={maxDate}
            disabled={todayQuery.isLoading}
            onChange={(event) => {
              setSelectedDate(event.target.value);
              setActionError(null);
            }}
          />
          <Button
            variant="secondary"
            icon={CalendarDays}
            disabled={!selectedDate}
            onClick={() => {
              setSelectedDate('');
              setActionError(null);
            }}
          >
            Today
          </Button>
        </div>
      </div>

      {todayQuery.isLoading || progressQuery.isLoading ? (
        <div className="mt-5 space-y-3">
          <Skeleton className="h-10 w-full rounded-xl" />
          <div className="grid gap-4 md:grid-cols-2">
            <Skeleton className="h-32 w-full rounded-xl" />
            <Skeleton className="h-32 w-full rounded-xl" />
          </div>
        </div>
      ) : todayQuery.isError || progressQuery.isError || !progress ? (
        <div className="mt-5 flex flex-wrap items-center justify-between gap-3">
          <p role="alert" className="text-sm font-medium text-destructive">
            {describeApiError(
              progressQuery.error ?? todayQuery.error,
              'Unable to load tracking progress.',
            ).message}
          </p>
          <Button variant="secondary" onClick={retry}>
            Retry
          </Button>
        </div>
      ) : (
        <>
          <div className="mt-5 flex flex-wrap items-center gap-4 rounded-xl border border-border bg-surface p-4">
            <div>
              <div className="text-3xl font-bold text-text">
                {progress.completed}
                <span className="text-lg text-muted">/{progress.totalScheduled}</span>
              </div>
              <p className="text-xs text-muted">Scheduled habits completed</p>
            </div>
            <ProgressBar
              value={progress.percentage}
              className="min-w-[180px] flex-1"
              label={`${Math.round(progress.percentage)}%`}
            />
            <div className="flex gap-2">
              <Badge variant="success">{progress.completed} completed</Badge>
              <Badge variant="neutral">{progress.pending} pending</Badge>
              <Badge variant="muted">{progress.timezone}</Badge>
            </div>
          </div>

          {actionError && (
            <p role="alert" className="mt-4 text-sm font-medium text-destructive">
              {actionError}
            </p>
          )}

          <div className="mt-4 grid gap-4 md:grid-cols-2">
            <section>
              <h3 className="mb-2 text-sm font-semibold text-text-secondary">
                Completed ({completedHabits.length})
              </h3>
              {completedHabits.length === 0 ? (
                <p className="rounded-xl border border-dashed border-border bg-surface p-4 text-sm text-muted">
                  Nothing completed for this date yet.
                </p>
              ) : (
                <ul className="space-y-2">{completedHabits.map(renderHabit)}</ul>
              )}
            </section>

            <section>
              <h3 className="mb-2 text-sm font-semibold text-text-secondary">
                Pending ({pendingHabits.length})
              </h3>
              {pendingHabits.length === 0 ? (
                <p className="rounded-xl border border-dashed border-border bg-surface p-4 text-sm text-muted">
                  All scheduled habits are complete. Nice work!
                </p>
              ) : (
                <ul className="space-y-2">{pendingHabits.map(renderHabit)}</ul>
              )}
            </section>
          </div>
        </>
      )}
    </Card>
  );
}
