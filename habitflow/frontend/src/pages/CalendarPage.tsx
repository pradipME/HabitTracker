import { useMemo, useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import {
  CalendarDays,
  ChevronLeft,
  ChevronRight,
  ExternalLink,
  Flame,
  History,
  RotateCcw,
} from 'lucide-react';
import { Link } from 'react-router-dom';
import { Badge } from '@/components/ui/Badge';
import { Button } from '@/components/ui/Button';
import { Card } from '@/components/ui/Card';
import { EmptyState } from '@/components/ui/EmptyState';
import { ProgressBar } from '@/components/ui/ProgressBar';
import { Select } from '@/components/ui/Select';
import { Skeleton } from '@/components/ui/Skeleton';
import { useAuth } from '@/context/AuthContext';
import { habitService } from '@/services/habitService';
import { streakService } from '@/services/streakService';
import { trackingService } from '@/services/trackingService';
import type { DailyHistoryEntry, HabitLog, HabitResponse, HabitStreak } from '@/types';
import { describeApiError } from '@/utils/errors';
import { formatCompletionTimestamp, formatHabitDate } from '@/utils/habitPresentation';
import { cn } from '@/utils/cn';

const WEEKDAY_HEADERS = ['Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat', 'Sun'];

type DayState = 'none' | 'completed' | 'partial' | 'missed' | 'unscheduled';

interface CalendarCell {
  date: string;
  label: number;
  inMonth: boolean;
  isToday: boolean;
}

function pad(n: number): string {
  return String(n).padStart(2, '0');
}

function dateKey(year: number, monthIndex: number, day: number): string {
  return `${year}-${pad(monthIndex + 1)}-${pad(day)}`;
}

function parseDateKey(key: string): Date {
  const [y, m, d] = key.split('-').map(Number);
  return new Date(y, (m ?? 1) - 1, d ?? 1);
}

function addDays(key: string, days: number): string {
  const date = parseDateKey(key);
  date.setDate(date.getDate() + days);
  return dateKey(date.getFullYear(), date.getMonth(), date.getDate());
}

function monthGrid(year: number, monthIndex: number, todayKey: string): CalendarCell[] {
  const first = new Date(year, monthIndex, 1);
  const firstMondayOffset = first.getDay() === 0 ? 6 : first.getDay() - 1;
  const daysInMonth = new Date(year, monthIndex + 1, 0).getDate();
  const totalCells = Math.ceil((daysInMonth + firstMondayOffset) / 7) * 7;
  const cells: CalendarCell[] = [];
  for (let i = 0; i < totalCells; i++) {
    const date = new Date(year, monthIndex, 1 - firstMondayOffset + i);
    const key = dateKey(date.getFullYear(), date.getMonth(), date.getDate());
    cells.push({
      date: key,
      label: date.getDate(),
      inMonth: date.getMonth() === monthIndex,
      isToday: key === todayKey,
    });
  }
  return cells;
}

function formatMonthYear(year: number, monthIndex: number): string {
  return new Date(year, monthIndex, 1).toLocaleDateString('en-US', {
    month: 'long',
    year: 'numeric',
  });
}

function dayState(entry: DailyHistoryEntry | undefined, isFuture: boolean): DayState {
  if (isFuture || !entry || entry.totalScheduled === 0) return 'unscheduled';
  if (entry.completed === 0) return 'missed';
  if (entry.completed >= entry.totalScheduled) return 'completed';
  return 'partial';
}

function stateStyles(state: DayState, selected: boolean, isToday: boolean): string {
  const base = 'relative flex min-h-[72px] flex-col rounded-xl border p-2 text-left transition-all sm:min-h-[84px]';
  const ring = selected ? 'ring-2 ring-ring ring-offset-1 ring-offset-bg' : '';
  const today = isToday ? 'border-primary' : 'border-border';
  switch (state) {
    case 'completed':
      return cn(base, ring, today, 'bg-accent/10 hover:bg-accent/15');
    case 'partial':
      return cn(base, ring, today, 'bg-warning/10 hover:bg-warning/15');
    case 'missed':
      return cn(base, ring, today, 'bg-destructive/10 hover:bg-destructive/15');
    default:
      return cn(base, ring, today, 'bg-surface hover:bg-card-hover');
  }
}

function indicatorClass(state: DayState): string {
  switch (state) {
    case 'completed':
      return 'bg-accent';
    case 'partial':
      return 'bg-warning';
    case 'missed':
      return 'bg-destructive';
    default:
      return 'bg-transparent';
  }
}

function isScheduledOnDate(habit: HabitResponse, date: string): boolean {
  if (date < habit.startDate) return false;
  if (habit.endDate && date > habit.endDate) return false;
  if (habit.frequency === 'DAILY') return true;
  const weekday = parseDateKey(date)
    .toLocaleDateString('en-US', { weekday: 'long' })
    .toUpperCase();
  return habit.weekdays.includes(weekday as HabitResponse['weekdays'][number]);
}

export default function CalendarPage() {
  const { user } = useAuth();
  const userId = user?.id ?? 'anonymous';
  const timezone = user?.timezone ?? 'UTC';

  const todayQuery = useQuery({
    queryKey: ['tracking', userId, 'today', timezone],
    queryFn: trackingService.getTodayProgress,
  });
  // Wait for the server's date instead of assuming the browser's local date.
  const serverToday = todayQuery.data?.date;
  const todayKeyValue = serverToday ?? '';

  const [monthCursor, setMonthCursor] = useState<{ year: number; month: number } | null>(null);
  const [selectedDate, setSelectedDate] = useState<string | null>(null);
  const [habitFilter, setHabitFilter] = useState<string>('');

  const cursor = monthCursor ?? (() => {
    const [y, m] = todayKeyValue.split('-').map(Number);
    return { year: y ?? 0, month: (m ?? 1) - 1 };
  })();
  const activeSelectedDate = selectedDate ?? todayKeyValue;

  const grid = useMemo(
    () => monthGrid(cursor.year, cursor.month, todayKeyValue),
    [cursor.year, cursor.month, todayKeyValue],
  );
  const rangeFrom = grid[0]?.date ?? todayKeyValue;
  const lastGridDate = grid[grid.length - 1]?.date ?? todayKeyValue;
  // The rendered grid often ends after today; the API rejects future history dates.
  const rangeTo = todayKeyValue && lastGridDate > todayKeyValue ? todayKeyValue : lastGridDate;
  const monthLabel = formatMonthYear(cursor.year, cursor.month);
  const todayCursor = {
    year: Number(todayKeyValue.slice(0, 4)),
    month: Number(todayKeyValue.slice(5, 7)) - 1,
  };
  const showingCurrentOrFutureMonth =
    cursor.year > todayCursor.year ||
    (cursor.year === todayCursor.year && cursor.month >= todayCursor.month);

  const historyQuery = useQuery({
    queryKey: ['tracking', userId, 'history', rangeFrom, rangeTo, timezone],
    queryFn: () => trackingService.getHistory(rangeFrom, rangeTo),
    enabled: Boolean(serverToday && rangeFrom && rangeTo),
  });

  const selectedDateQuery = useQuery({
    queryKey: ['tracking', userId, 'date', activeSelectedDate, timezone],
    queryFn: () => trackingService.getDateProgress(activeSelectedDate),
    enabled: Boolean(serverToday && activeSelectedDate),
  });

  const streaksQuery = useQuery({
    queryKey: ['streaks', 'all'],
    queryFn: streakService.getAllStreaks,
  });

  const habitsQuery = useQuery({
    queryKey: ['habits', 'calendar', 'all'],
    queryFn: async () => {
      const all: HabitResponse[] = [];
      let page = 0;
      let totalPages = 1;
      while (page < totalPages) {
        const res = await habitService.listHabits({ page, size: 100, status: 'ALL', sortBy: 'name', direction: 'asc' });
        all.push(...res.content);
        totalPages = res.totalPages;
        page += 1;
        if (page > 20) break;
      }
      return all;
    },
  });

  const habitLogsQuery = useQuery({
    queryKey: ['tracking', userId, 'habit-logs', habitFilter],
    queryFn: () => trackingService.listHabitLogs(habitFilter),
    enabled: Boolean(habitFilter),
  });

  const habitStreakQuery = useQuery({
    queryKey: ['streaks', 'habit', habitFilter],
    queryFn: () => streakService.getHabitStreak(habitFilter),
    enabled: Boolean(habitFilter),
  });

  const historyByDate = useMemo(() => {
    const map = new Map<string, DailyHistoryEntry>();
    for (const day of historyQuery.data?.days ?? []) map.set(day.date, day);
    return map;
  }, [historyQuery.data?.days]);

  const streakByHabit = useMemo(() => {
    const map = new Map<string, HabitStreak>();
    for (const streak of streaksQuery.data ?? []) map.set(streak.habitId, streak);
    return map;
  }, [streaksQuery.data]);

  const selectedHabit = habitsQuery.data?.find((h) => h.id === habitFilter) ?? null;
  const habitLogByDate = useMemo(() => {
    const map = new Map<string, HabitLog>();
    for (const log of habitLogsQuery.data ?? []) map.set(log.completionDate, log);
    return map;
  }, [habitLogsQuery.data]);

  const habitHistoryRows = useMemo(() => {
    if (!selectedHabit) return [];
    const start = selectedHabit.startDate;
    const endLimit = selectedHabit.endDate && selectedHabit.endDate < todayKeyValue ? selectedHabit.endDate : todayKeyValue;
    if (endLimit < start) return [];
    const rows: Array<{ date: string; status: 'completed' | 'missed'; log: HabitLog | null }> = [];
    for (let d = start; d <= endLimit; d = addDays(d, 1)) {
      if (!isScheduledOnDate(selectedHabit, d)) continue; // unscheduled days are not missed
      const log = habitLogByDate.get(d) ?? null;
      rows.push({ date: d, status: log ? 'completed' : 'missed', log });
    }
    rows.sort((a, b) => (a.date < b.date ? 1 : -1));
    return rows;
  }, [selectedHabit, habitLogByDate, todayKeyValue]);

  const goPrevMonth = () => {
    setMonthCursor((prev) => {
      const base = prev ?? cursor;
      const date = new Date(base.year, base.month - 1, 1);
      return { year: date.getFullYear(), month: date.getMonth() };
    });
  };
  const goNextMonth = () => {
    if (showingCurrentOrFutureMonth) return;
    setMonthCursor((prev) => {
      const base = prev ?? cursor;
      const date = new Date(base.year, base.month + 1, 1);
      return { year: date.getFullYear(), month: date.getMonth() };
    });
  };
  const goToday = () => {
    const [y, m] = todayKeyValue.split('-').map(Number);
    setMonthCursor({ year: y, month: (m ?? 1) - 1 });
    setSelectedDate(todayKeyValue);
  };

  const selectedDayDetails = selectedDateQuery.data;

  if (!serverToday) {
    return (
      <div className="space-y-6 fade-in-up">
        <header>
          <h1 className="text-3xl font-bold text-text">Calendar</h1>
          <p className="mt-1 text-sm text-text-secondary">
            Review your real tracking history by day and by habit.
          </p>
        </header>
        <Card>
          {todayQuery.isError ? (
            <div className="flex flex-wrap items-center justify-between gap-3">
              <p role="alert" className="text-sm font-medium text-destructive">
                {describeApiError(todayQuery.error, "Unable to load today's date.").message}
              </p>
              <Button variant="secondary" icon={RotateCcw} onClick={() => void todayQuery.refetch()}>
                Retry
              </Button>
            </div>
          ) : (
            <div className="grid grid-cols-7 gap-2">
              {Array.from({ length: 35 }, (_, index) => (
                <Skeleton key={index} className="h-[72px] w-full rounded-xl sm:h-[84px]" />
              ))}
            </div>
          )}
        </Card>
      </div>
    );
  }

  return (
    <div className="space-y-6 fade-in-up">
      <header className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <h1 className="text-3xl font-bold text-text">Calendar</h1>
          <p className="mt-1 text-sm text-text-secondary">
            Review your real tracking history by day and by habit.
          </p>
        </div>
        <Badge variant="muted">{historyQuery.data?.timezone ?? timezone}</Badge>
      </header>

      <div className="grid gap-6 xl:grid-cols-[minmax(0,1.7fr)_minmax(0,1fr)]">
        <Card>
          <div className="flex flex-wrap items-center justify-between gap-3">
            <div className="flex items-center gap-2">
              <CalendarDays className="h-5 w-5 text-primary" />
              <h2 className="text-lg font-semibold text-text">{monthLabel}</h2>
            </div>
            <div className="flex flex-wrap gap-2">
              <Button variant="secondary" size="sm" onClick={goPrevMonth} aria-label="Previous month">
                <ChevronLeft size={16} />
              </Button>
              <Button variant="secondary" size="sm" onClick={goToday}>
                Today
              </Button>
              <Button
                variant="secondary"
                size="sm"
                onClick={goNextMonth}
                aria-label="Next month"
                disabled={showingCurrentOrFutureMonth}
              >
                <ChevronRight size={16} />
              </Button>
            </div>
          </div>

          <div className="mt-4 flex flex-wrap gap-3 text-xs text-text-secondary" aria-label="Calendar legend">
            <span className="inline-flex items-center gap-1.5"><span className="h-2.5 w-2.5 rounded-full bg-accent" /> Completed</span>
            <span className="inline-flex items-center gap-1.5"><span className="h-2.5 w-2.5 rounded-full bg-warning" /> Partial</span>
            <span className="inline-flex items-center gap-1.5"><span className="h-2.5 w-2.5 rounded-full bg-destructive" /> Missed</span>
            <span className="inline-flex items-center gap-1.5"><span className="h-2.5 w-2.5 rounded-full border border-border bg-surface" /> Unscheduled / no habits</span>
            <span className="inline-flex items-center gap-1.5"><span className="h-2.5 w-2.5 rounded-full border-2 border-primary" /> Today</span>
          </div>

          {historyQuery.isLoading ? (
            <div className="mt-4 grid grid-cols-7 gap-2">
              {Array.from({ length: 35 }, (_, i) => <Skeleton key={i} className="h-[72px] w-full rounded-xl sm:h-[84px]" />)}
            </div>
          ) : historyQuery.isError ? (
            <div className="mt-4 flex flex-wrap items-center justify-between gap-3 rounded-xl border border-destructive/30 bg-destructive/5 p-4">
              <p role="alert" className="text-sm font-medium text-destructive">
                {describeApiError(historyQuery.error, 'Unable to load calendar history.').message}
              </p>
              <Button variant="secondary" icon={RotateCcw} onClick={() => void historyQuery.refetch()}>
                Retry
              </Button>
            </div>
          ) : (
            <div className="mt-4">
              <div className="grid grid-cols-7 gap-2" aria-hidden="true">
                {WEEKDAY_HEADERS.map((day) => (
                  <div key={day} className="pb-1 text-center text-xs font-semibold uppercase tracking-wide text-muted">
                    {day}
                  </div>
                ))}
              </div>
              <div className="grid grid-cols-7 gap-2" role="group" aria-label={`Calendar for ${monthLabel}`}>
                {grid.map((cell) => {
                  const entry = historyByDate.get(cell.date);
                  const isFuture = cell.date > todayKeyValue;
                  const state = dayState(entry, isFuture);
                  const selected = cell.date === activeSelectedDate;
                  return (
                    <button
                      key={cell.date}
                      type="button"
                      aria-pressed={selected}
                      aria-label={`${cell.date}${entry ? `, ${entry.completed} of ${entry.totalScheduled} completed` : ''}`}
                      disabled={isFuture}
                      onClick={() => setSelectedDate(cell.date)}
                      className={cn(
                        stateStyles(state, selected, cell.isToday),
                        !cell.inMonth && 'opacity-45',
                        'disabled:cursor-not-allowed',
                      )}
                    >
                      <span className={cn('text-sm font-semibold', cell.isToday ? 'text-primary' : 'text-text')}>
                        {cell.label}
                      </span>
                      <span className={cn('mt-auto h-1.5 w-full rounded-full', indicatorClass(state))} />
                      {entry && entry.totalScheduled > 0 && !isFuture && (
                        <span className="mt-1 text-[11px] text-text-secondary">
                          {entry.completed}/{entry.totalScheduled}
                        </span>
                      )}
                    </button>
                  );
                })}
              </div>
            </div>
          )}
        </Card>

        <Card>
          <div className="flex items-center justify-between gap-3">
            <div>
              <h2 className="text-lg font-semibold text-text">Daily details</h2>
              <p className="text-sm text-text-secondary">{formatHabitDate(activeSelectedDate)}</p>
            </div>
            <Badge variant="neutral">{activeSelectedDate}</Badge>
          </div>

          {selectedDateQuery.isLoading ? (
            <div className="mt-4 space-y-3">
              <Skeleton className="h-20 w-full rounded-xl" />
              <Skeleton className="h-24 w-full rounded-xl" />
              <Skeleton className="h-24 w-full rounded-xl" />
            </div>
          ) : selectedDateQuery.isError || !selectedDayDetails ? (
            <div className="mt-4 space-y-3">
              <p role="alert" className="text-sm font-medium text-destructive">
                {describeApiError(selectedDateQuery.error, 'Unable to load daily details.').message}
              </p>
              <Button variant="secondary" onClick={() => void selectedDateQuery.refetch()}>Retry</Button>
            </div>
          ) : (
            <div className="mt-4 space-y-4">
              <div className="rounded-xl border border-border bg-surface p-4">
                <div className="flex flex-wrap items-center gap-3">
                  <div>
                    <div className="text-2xl font-bold text-text">
                      {selectedDayDetails.completed}
                      <span className="text-base text-muted">/{selectedDayDetails.totalScheduled}</span>
                    </div>
                    <p className="text-xs text-muted">Scheduled habits completed</p>
                  </div>
                  <ProgressBar value={selectedDayDetails.percentage} className="min-w-[140px] flex-1" label={`${Math.round(selectedDayDetails.percentage)}%`} />
                </div>
                <div className="mt-3 flex flex-wrap gap-2">
                  <Badge variant="success">{selectedDayDetails.completed} completed</Badge>
                  <Badge variant="neutral">{selectedDayDetails.pending} pending</Badge>
                </div>
              </div>

              {selectedDayDetails.totalScheduled === 0 ? (
                <EmptyState
                  icon={CalendarDays}
                  title="No scheduled habits"
                  description="There were no active habits scheduled for this date."
                />
              ) : (
                <div className="space-y-3">
                  {selectedDayDetails.habits.map((entry) => {
                    const streak = streakByHabit.get(entry.habit.id);
                    return (
                      <div key={entry.habit.id} className="rounded-xl border border-border bg-surface p-3">
                        <div className="flex flex-wrap items-start justify-between gap-2">
                          <div className="min-w-0">
                            <div className="flex items-center gap-2">
                              <p className="truncate font-medium text-text">{entry.habit.name}</p>
                              <Badge variant={entry.completed ? 'success' : 'muted'}>
                                {entry.completed ? 'Completed' : 'Pending'}
                              </Badge>
                            </div>
                            <p className="text-xs text-text-secondary">
                              {entry.habit.categoryName}{entry.log ? ` · ${formatCompletionTimestamp(entry.log.completedAt)}` : ''}
                            </p>
                          </div>
                          <Link
                            to="/habits"
                            className="inline-flex items-center gap-1 text-xs font-medium text-primary hover:underline"
                          >
                            Open <ExternalLink size={12} />
                          </Link>
                        </div>
                        <div className="mt-2 flex flex-wrap gap-2 text-xs text-text-secondary">
                          <span className="inline-flex items-center gap-1"><Flame size={12} className="text-warning" /> {streak?.currentStreak ?? 0} current</span>
                          <span>Longest: {streak?.longestStreak ?? 0}</span>
                          <span>{Math.round(streak?.consistencyPercentage ?? 0)}% consistency</span>
                        </div>
                      </div>
                    );
                  })}
                </div>
              )}
            </div>
          )}
        </Card>
      </div>

      <Card>
        <div className="flex flex-wrap items-end justify-between gap-4">
          <div>
            <div className="flex items-center gap-2">
              <History className="h-5 w-5 text-primary" />
              <h2 className="text-lg font-semibold text-text">Habit history</h2>
            </div>
            <p className="mt-1 text-sm text-text-secondary">
              Inspect completed and missed scheduled days for a specific habit. Unscheduled days are excluded.
            </p>
          </div>
          <div className="w-full max-w-xs">
            <Select
              label="Habit"
              value={habitFilter}
              onChange={(e) => setHabitFilter(e.target.value)}
              disabled={habitsQuery.isLoading}
            >
              <option value="">Select a habit</option>
              {(habitsQuery.data ?? []).map((habit) => (
                <option key={habit.id} value={habit.id}>
                  {habit.name}{habit.status === 'ARCHIVED' ? ' (Archived)' : ''}
                </option>
              ))}
            </Select>
          </div>
        </div>

        {habitsQuery.isError && (
          <div className="mt-4 flex flex-wrap items-center justify-between gap-3">
            <p role="alert" className="text-sm font-medium text-destructive">
              {describeApiError(habitsQuery.error, 'Unable to load habits.').message}
            </p>
            <Button variant="secondary" onClick={() => void habitsQuery.refetch()}>Retry</Button>
          </div>
        )}

        {!habitFilter ? (
          <div className="mt-4">
            <EmptyState icon={History} title="Select a habit" description="Choose a habit to see its scheduled completion history and streak stats." />
          </div>
        ) : habitLogsQuery.isLoading || habitStreakQuery.isLoading ? (
          <div className="mt-4 space-y-3">
            <Skeleton className="h-20 w-full rounded-xl" />
            <Skeleton className="h-40 w-full rounded-xl" />
          </div>
        ) : habitLogsQuery.isError || habitStreakQuery.isError ? (
          <div className="mt-4 flex flex-wrap items-center justify-between gap-3">
            <p role="alert" className="text-sm font-medium text-destructive">
              {describeApiError(habitLogsQuery.error ?? habitStreakQuery.error, 'Unable to load habit history.').message}
            </p>
            <Button variant="secondary" onClick={() => { void habitLogsQuery.refetch(); void habitStreakQuery.refetch(); }}>Retry</Button>
          </div>
        ) : selectedHabit && habitStreakQuery.data ? (
          <div className="mt-4 space-y-4">
            <div className="grid gap-3 sm:grid-cols-3">
              <div className="rounded-xl border border-border bg-surface p-4">
                <div className="text-xs text-muted">Current streak</div>
                <div className="mt-1 flex items-center gap-1 text-xl font-bold text-text"><Flame size={18} className="text-warning" /> {habitStreakQuery.data.currentStreak}</div>
              </div>
              <div className="rounded-xl border border-border bg-surface p-4">
                <div className="text-xs text-muted">Longest streak</div>
                <div className="mt-1 text-xl font-bold text-text">{habitStreakQuery.data.longestStreak}</div>
              </div>
              <div className="rounded-xl border border-border bg-surface p-4">
                <div className="text-xs text-muted">Consistency</div>
                <div className="mt-1 text-xl font-bold text-text">{Math.round(habitStreakQuery.data.consistencyPercentage)}%</div>
                <div className="text-xs text-muted">{habitStreakQuery.data.totalCompletions} completed days</div>
              </div>
            </div>

            {habitHistoryRows.length === 0 ? (
              <EmptyState icon={CalendarDays} title="No scheduled history yet" description="This habit has no scheduled days in its tracked range." />
            ) : (
              <div className="max-h-[360px] overflow-auto rounded-xl border border-border">
                <table className="w-full text-sm">
                  <thead className="sticky top-0 bg-card text-left text-xs uppercase tracking-wide text-muted">
                    <tr>
                      <th className="px-4 py-3">Date</th>
                      <th className="px-4 py-3">Status</th>
                      <th className="px-4 py-3">Completed at</th>
                    </tr>
                  </thead>
                  <tbody>
                    {habitHistoryRows.map((row) => (
                      <tr key={row.date} className="border-t border-border">
                        <td className="px-4 py-3 text-text">{formatHabitDate(row.date)}</td>
                        <td className="px-4 py-3">
                          <Badge variant={row.status === 'completed' ? 'success' : 'danger'}>
                            {row.status === 'completed' ? 'Completed' : 'Missed'}
                          </Badge>
                        </td>
                        <td className="px-4 py-3 text-text-secondary">
                          {row.log ? formatCompletionTimestamp(row.log.completedAt) : '—'}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
            {selectedHabit.status === 'ARCHIVED' && (
              <p className="text-xs text-muted">Archived habit — history is retained for reference.</p>
            )}
          </div>
        ) : null}
      </Card>
    </div>
  );
}
