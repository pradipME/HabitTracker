import { lazy, Suspense, useMemo, useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import {
  Activity,
  Award,
  BarChart3,
  CalendarDays,
  CheckCircle2,
  Flame,
  RefreshCw,
  Target,
  TrendingDown,
  TrendingUp,
  XCircle,
} from 'lucide-react';
import type { ComponentType } from 'react';
import { Badge } from '@/components/ui/Badge';
import { Button } from '@/components/ui/Button';
import { Card } from '@/components/ui/Card';
import { EmptyState } from '@/components/ui/EmptyState';
import { Input } from '@/components/ui/Input';
import { ProgressBar } from '@/components/ui/ProgressBar';
import { Select } from '@/components/ui/Select';
import { Skeleton } from '@/components/ui/Skeleton';
import { useAuth } from '@/context/AuthContext';
import { analyticsService } from '@/services/analyticsService';
import type { AnalyticsPeriod, HabitPerformance } from '@/types';
import { cn } from '@/utils/cn';
import { describeApiError } from '@/utils/errors';
import { formatHabitDate } from '@/utils/habitPresentation';

interface StatCardProps {
  icon: ComponentType<{ className?: string; size?: number }>;
  label: string;
  value: string | number;
  hint: string;
  tone?: 'primary' | 'accent' | 'warning' | 'destructive';
}

const TONE_STYLES: Record<NonNullable<StatCardProps['tone']>, string> = {
  primary: 'bg-primary/10 text-primary',
  accent: 'bg-accent/15 text-accent',
  warning: 'bg-warning/15 text-warning',
  destructive: 'bg-destructive/15 text-destructive',
};

function StatCard({ icon: Icon, label, value, hint, tone = 'primary' }: StatCardProps) {
  return (
    <Card>
      <div className="flex items-start justify-between gap-3">
        <div className="min-w-0">
          <div className="truncate text-sm font-medium text-text-secondary">{label}</div>
          <div className="mt-1 text-3xl font-bold text-text">{value}</div>
          <div className="mt-1 truncate text-xs text-muted">{hint}</div>
        </div>
        <div className={cn('rounded-xl p-3', TONE_STYLES[tone])}>
          <Icon className="h-5 w-5" />
        </div>
      </div>
    </Card>
  );
}

function HabitRankList({
  habits,
  icon: Icon,
  emptyText,
  tone,
}: {
  habits: HabitPerformance[];
  icon: ComponentType<{ className?: string; size?: number }>;
  emptyText: string;
  tone: 'accent' | 'destructive';
}) {
  if (habits.length === 0) {
    return <p className="py-6 text-center text-sm text-muted">{emptyText}</p>;
  }
  return (
    <ul className="divide-y divide-border">
      {habits.map((habit) => (
        <li key={habit.habitId} className="flex items-center gap-3 py-3 first:pt-0 last:pb-0">
          <span
            className={cn(
              'flex h-8 w-8 shrink-0 items-center justify-center rounded-lg',
              tone === 'accent' ? 'bg-accent/15 text-accent' : 'bg-destructive/15 text-destructive',
            )}
          >
            <Icon className="h-4 w-4" />
          </span>
          <div className="min-w-0 flex-1">
            <div className="flex items-center gap-2">
              <p className="truncate text-sm font-medium text-text">{habit.habitName}</p>
              {habit.status === 'ARCHIVED' && <Badge variant="muted">Archived</Badge>}
            </div>
            <p className="truncate text-xs text-muted">
              {habit.categoryName} · {habit.completed}/{habit.scheduled} scheduled
              {habit.currentStreak > 0 ? ` · ${habit.currentStreak} day streak` : ''}
            </p>
          </div>
          <div className="shrink-0 text-right">
            <div className="text-sm font-semibold text-text">
              {Math.round(habit.completionPercentage)}%
            </div>
            <div className="text-[11px] text-muted">consistency {Math.round(habit.consistencyPercentage)}%</div>
          </div>
        </li>
      ))}
    </ul>
  );
}

const PERIOD_LABELS: Record<AnalyticsPeriod, string> = {
  DAY: 'Last 30 days',
  WEEK: 'Last 12 weeks',
  MONTH: 'Last 12 months',
  YEAR: 'Last 5 years',
};

// Recharts lives in its own chunk, loaded only when a chart is actually shown.
const loadCharts = () => import('@/components/charts/AnalyticsCharts');
const DailyActivityChart = lazy(() => loadCharts().then((m) => ({ default: m.DailyActivityChart })));
const WeeklyCompletionChart = lazy(() => loadCharts().then((m) => ({ default: m.WeeklyCompletionChart })));
const MonthlyProgressChart = lazy(() => loadCharts().then((m) => ({ default: m.MonthlyProgressChart })));
const HabitPerformanceChart = lazy(() => loadCharts().then((m) => ({ default: m.HabitPerformanceChart })));

export default function AnalyticsPage() {
  const { user } = useAuth();
  const userId = user?.id ?? 'anonymous';
  const timezone = user?.timezone ?? 'UTC';

  const [period, setPeriod] = useState<AnalyticsPeriod>('DAY');
  const [from, setFrom] = useState('');
  const [to, setTo] = useState('');

  const filters = useMemo(
    () => ({ from: from || undefined, to: to || undefined, period }),
    [from, to, period],
  );
  const rangeInvalid = Boolean(from && to && from > to);

  const summaryQuery = useQuery({
    queryKey: ['analytics', 'summary', userId, timezone, filters.from ?? '', filters.to ?? '', filters.period],
    queryFn: () => analyticsService.getSummary(filters),
    enabled: !rangeInvalid,
  });

  const summary = summaryQuery.data;
  const hasData = (summary?.overview.totalScheduledHabits ?? 0) > 0;

  const applyQuickRange = (value: AnalyticsPeriod) => {
    setPeriod(value);
    setFrom('');
    setTo('');
  };

  return (
    <div className="space-y-6 fade-in-up">
      <header className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <h1 className="text-3xl font-bold text-text">Analytics</h1>
          <p className="mt-1 text-sm text-text-secondary">
            Progress reporting calculated from your real tracking history.
          </p>
        </div>
        <Badge variant="muted">{timezone}</Badge>
      </header>

      <Card>
        <div className="flex flex-wrap items-end gap-4">
          <div className="w-full min-w-[180px] sm:w-auto">
            <Select
              label="Quick range"
              value={period}
              onChange={(event) => applyQuickRange(event.target.value as AnalyticsPeriod)}
            >
              {(Object.keys(PERIOD_LABELS) as AnalyticsPeriod[]).map((key) => (
                <option key={key} value={key}>
                  {PERIOD_LABELS[key]}
                </option>
              ))}
            </Select>
          </div>
          <div className="w-full sm:w-auto">
            <Input
              label="From"
              type="date"
              value={from}
              max={to || undefined}
              onChange={(event) => setFrom(event.target.value)}
            />
          </div>
          <div className="w-full sm:w-auto">
            <Input
              label="To"
              type="date"
              value={to}
              min={from || undefined}
              onChange={(event) => setTo(event.target.value)}
            />
          </div>
          {(from || to) && (
            <Button
              variant="ghost"
              onClick={() => {
                setFrom('');
                setTo('');
              }}
            >
              Clear dates
            </Button>
          )}
          {!rangeInvalid && summary && (
            <p className="ml-auto text-xs text-muted">
              {formatHabitDate(summary.from)} – {formatHabitDate(summary.to)}
            </p>
          )}
        </div>
        {rangeInvalid && (
          <p role="alert" className="mt-3 text-xs font-medium text-destructive">
            The start date must be on or before the end date.
          </p>
        )}
      </Card>

      {!rangeInvalid && summaryQuery.isError && (
        <Card className="flex flex-wrap items-center justify-between gap-3">
          <p role="alert" className="text-sm font-medium text-destructive">
            {describeApiError(summaryQuery.error, 'Unable to load analytics.').message}
          </p>
          <Button variant="secondary" icon={RefreshCw} onClick={() => void summaryQuery.refetch()}>
            Retry
          </Button>
        </Card>
      )}

      {!rangeInvalid && summaryQuery.isLoading ? (
        <div className="space-y-6">
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-4">
            {Array.from({ length: 8 }, (_, index) => (
              <Skeleton key={index} className="h-28 w-full rounded-xl" />
            ))}
          </div>
          <div className="grid grid-cols-1 gap-6 xl:grid-cols-2">
            {Array.from({ length: 4 }, (_, index) => (
              <Skeleton key={index} className="h-80 w-full rounded-xl" />
            ))}
          </div>
        </div>
      ) : !rangeInvalid && summary && !hasData ? (
        <EmptyState
          icon={BarChart3}
          title="No analytics yet"
          description="Complete habits or widen the date range to see progress reporting. Unscheduled days are never counted as missed."
          action={{
            label: 'Reset date range',
            onClick: () => applyQuickRange('DAY'),
            variant: 'secondary',
          }}
        />
      ) : !rangeInvalid && summary ? (
        <>
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-4">
            <StatCard
              icon={CalendarDays}
              label="Overall completion"
              value={`${Math.round(summary.overview.overallCompletionPercentage)}%`}
              hint={`${summary.overview.totalCompletedHabits} of ${summary.overview.totalScheduledHabits} scheduled habits`}
              tone="primary"
            />
            <StatCard
              icon={CheckCircle2}
              label="Completed habits"
              value={summary.overview.totalCompletedHabits}
              hint={`${summary.overview.totalCompletionCount} total completions`}
              tone="accent"
            />
            <StatCard
              icon={XCircle}
              label="Missed habits"
              value={summary.overview.totalMissedHabits}
              hint="Scheduled but not completed"
              tone="destructive"
            />
            <StatCard
              icon={Target}
              label="Total scheduled"
              value={summary.overview.totalScheduledHabits}
              hint={`${summary.overview.activeHabits} active · ${summary.overview.archivedHabits} archived habits`}
              tone="warning"
            />
          </div>

          <Card>
            <div className="flex flex-wrap items-center justify-between gap-4">
              <div>
                <h2 className="text-lg font-semibold text-text">Consistency overview</h2>
                <p className="mt-1 text-xs text-muted">
                  Average completion rate across all habits in the selected range.
                </p>
              </div>
              <div className="w-full max-w-md">
                <ProgressBar
                  value={summary.overview.averageConsistencyPercentage}
                  size="lg"
                  label={`${Math.round(summary.overview.averageConsistencyPercentage)}% average consistency`}
                />
              </div>
            </div>
          </Card>

          <Suspense
            fallback={
              <div className="grid grid-cols-1 gap-6 xl:grid-cols-2">
                {Array.from({ length: 4 }, (_, index) => (
                  <Skeleton key={index} className="h-80 w-full rounded-xl" />
                ))}
              </div>
            }
          >
          <div className="grid grid-cols-1 gap-6 xl:grid-cols-2">
            <Card>
              <div className="mb-4 flex items-center gap-2">
                <Activity className="h-5 w-5 text-primary" />
                <h2 className="text-lg font-semibold text-text">Daily activity</h2>
              </div>
              {summary.dailyTrend.length === 0 ? (
                <EmptyState icon={Activity} title="No daily data" description="No habits were scheduled in this range." />
              ) : (
                <DailyActivityChart data={summary.dailyTrend} />
              )}
            </Card>

            <Card>
              <div className="mb-4 flex items-center gap-2">
                <TrendingUp className="h-5 w-5 text-primary" />
                <h2 className="text-lg font-semibold text-text">Weekly completion</h2>
              </div>
              {summary.weeklyTrend.length === 0 ? (
                <EmptyState icon={TrendingUp} title="No weekly data" description="No habits were scheduled in this range." />
              ) : (
                <WeeklyCompletionChart data={summary.weeklyTrend} />
              )}
            </Card>

            <Card>
              <div className="mb-4 flex items-center gap-2">
                <BarChart3 className="h-5 w-5 text-primary" />
                <h2 className="text-lg font-semibold text-text">Monthly progress</h2>
              </div>
              {summary.monthlyTrend.length === 0 ? (
                <EmptyState icon={BarChart3} title="No monthly data" description="No habits were scheduled in this range." />
              ) : (
                <MonthlyProgressChart data={summary.monthlyTrend} />
              )}
            </Card>

            <Card>
              <div className="mb-4 flex items-center gap-2">
                <Award className="h-5 w-5 text-primary" />
                <h2 className="text-lg font-semibold text-text">Habit performance</h2>
              </div>
              {summary.bestPerforming.length === 0 &&
              summary.leastConsistent.length === 0 ? (
                <EmptyState icon={Award} title="No habit data" description="No habits were scheduled in this range." />
              ) : (
                <HabitPerformanceChart
                  habits={[
                    ...new Map(
                      [...summary.bestPerforming, ...summary.leastConsistent].map((habit) => [
                        habit.habitId,
                        habit,
                      ]),
                    ).values(),
                  ]}
                />
              )}
            </Card>
          </div>
          </Suspense>

          <div className="grid grid-cols-1 gap-6 xl:grid-cols-2">
            <Card>
              <div className="mb-2 flex items-center gap-2">
                <Flame className="h-5 w-5 text-accent" />
                <h2 className="text-lg font-semibold text-text">Best performing habits</h2>
              </div>
              <HabitRankList
                habits={summary.bestPerforming}
                icon={TrendingUp}
                emptyText="No habits with scheduled days in this range."
                tone="accent"
              />
            </Card>

            <Card>
              <div className="mb-2 flex items-center gap-2">
                <TrendingDown className="h-5 w-5 text-destructive" />
                <h2 className="text-lg font-semibold text-text">Least consistent habits</h2>
              </div>
              <HabitRankList
                habits={summary.leastConsistent}
                icon={TrendingDown}
                emptyText="No habits with scheduled days in this range."
                tone="destructive"
              />
            </Card>
          </div>
        </>
      ) : null}
    </div>
  );
}
