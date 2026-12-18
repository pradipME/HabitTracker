import { useQuery } from '@tanstack/react-query';
import {
  Archive,
  Award,
  BarChart2,
  CalendarDays,
  CheckCircle,
  Clock3,
  Flame,
  ListChecks,
  PlusCircle,
  Settings2,
  Sparkles,
  Target,
  Trophy,
} from 'lucide-react';
import { useNavigate } from 'react-router-dom';
import { HABIT_ICON_COMPONENTS } from '@/components/habits/habitIcons';
import { DailyTrackingPanel } from '@/components/tracking/DailyTrackingPanel';
import { Badge } from '@/components/ui/Badge';
import { Button } from '@/components/ui/Button';
import { Card } from '@/components/ui/Card';
import { EmptyState } from '@/components/ui/EmptyState';
import { ProgressBar } from '@/components/ui/ProgressBar';
import { Skeleton } from '@/components/ui/Skeleton';
import { useAuth } from '@/context/AuthContext';
import { categoryLabel } from '@/data/habitOptions';
import { achievementService } from '@/services/achievementService';
import { goalService } from '@/services/goalService';
import { habitService } from '@/services/habitService';
import { streakService } from '@/services/streakService';
import type { GoalResponse } from '@/types';
import { formatTimestamp } from '@/utils/date';
import { describeApiError } from '@/utils/errors';
import { describeSchedule, formatHabitDate } from '@/utils/habitPresentation';

export default function DashboardPage() {
  const navigate = useNavigate();
  const { user } = useAuth();

  const activeQuery = useQuery({
    queryKey: ['habits', 'dashboard', 'active'],
    queryFn: () =>
      habitService.listHabits({
        page: 0,
        size: 5,
        status: 'ACTIVE',
        sortBy: 'createdAt',
        direction: 'desc',
      }),
  });

  const archivedQuery = useQuery({
    queryKey: ['habits', 'dashboard', 'archived'],
    queryFn: () => habitService.listHabits({ page: 0, size: 1, status: 'ARCHIVED' }),
  });

  const streakQuery = useQuery({
    queryKey: ['streaks', 'summary'],
    queryFn: streakService.getSummary,
  });

  const goalSummaryQuery = useQuery({
    queryKey: ['goals', 'summary'],
    queryFn: goalService.getSummary,
  });

  const gamificationQuery = useQuery({
    queryKey: ['gamification', 'profile'],
    queryFn: achievementService.getProfile,
  });

  const activeCount = activeQuery.data?.totalElements ?? 0;
  const archivedCount = archivedQuery.data?.totalElements ?? 0;
  const habitCountsUnavailable = activeQuery.isError || archivedQuery.isError;
  const activeHabits = activeQuery.data?.content ?? [];
  const streakSummary = streakQuery.data;
  const goalSummary = goalSummaryQuery.data;
  const gamification = gamificationQuery.data;

  const renderGoalRow = (goal: GoalResponse, context: 'active' | 'deadline' | 'completed') => (
    <li key={goal.id} className="rounded-xl border border-border bg-surface p-3">
      <div className="flex flex-wrap items-start justify-between gap-2">
        <div className="min-w-0">
          <p className="truncate font-medium text-text">{goal.title}</p>
          <p className="mt-1 truncate text-xs text-text-secondary">
            {context === 'completed'
              ? `Reached ${formatTimestamp(goal.updatedAt, user?.timezone ?? 'UTC', { day: 'numeric', month: 'short', year: 'numeric' })}`
              : `Started ${formatHabitDate(goal.startDate)} · ${
                  goal.deadline ? `Due ${formatHabitDate(goal.deadline)}` : 'No deadline'
                }`}
          </p>
        </div>
        <div className="flex flex-wrap items-center gap-2">
          <Badge variant="neutral">{goal.goalType.toLowerCase()}</Badge>
          {context === 'deadline' && goal.daysRemaining !== null && (
            <Badge variant={goal.daysRemaining <= 3 ? 'warning' : 'muted'}>
              <Clock3 size={12} /> {goal.daysRemaining} day{goal.daysRemaining === 1 ? '' : 's'}
            </Badge>
          )}
          {context === 'completed' && <Badge variant="success">completed</Badge>}
        </div>
      </div>
      <div className="mt-3 flex items-center gap-3">
        <ProgressBar
          value={goal.progressPercentage}
          size="sm"
          showLabel={false}
          className="flex-1"
          barClassName={context === 'completed' ? 'bg-accent' : undefined}
        />
        <span className="shrink-0 text-xs font-medium text-text-secondary">
          {goal.currentProgress}/{goal.targetValue}
        </span>
      </div>
    </li>
  );

  return (
    <div className="space-y-8 fade-in-up">
      <header>
        <h1 className="text-3xl font-bold text-text">
          Welcome back, {user?.fullName ?? 'there'}!
        </h1>
        <p className="mt-1 text-sm text-text-secondary">
          Build better habits. One day at a time.
        </p>
      </header>

      <DailyTrackingPanel />

      {gamificationQuery.isLoading ? (
        <Card>
          <Skeleton className="h-6 w-40" />
          <Skeleton className="mt-5 h-3 w-full rounded-full" />
          <Skeleton className="mt-6 h-16 w-full rounded-xl" />
        </Card>
      ) : gamificationQuery.isError || !gamification ? (
        <Card className="flex flex-wrap items-center justify-between gap-3">
          <p role="alert" className="text-sm font-medium text-destructive">
            {describeApiError(gamificationQuery.error, 'Unable to load your level.').message}
          </p>
          <Button variant="secondary" onClick={() => void gamificationQuery.refetch()}>
            Retry
          </Button>
        </Card>
      ) : (
        <Card>
          <div className="flex flex-wrap items-start justify-between gap-4">
            <div>
              <div className="flex flex-wrap items-center gap-2">
                <Badge variant="primary">
                  <Trophy size={12} /> Level {gamification.level}
                </Badge>
                <Badge variant="success">
                  <Sparkles size={12} /> {gamification.totalXp} XP
                </Badge>
              </div>
              <h2 className="mt-2 text-lg font-semibold text-text">Your level progress</h2>
              <p className="mt-1 text-sm text-text-secondary">
                {gamification.xpToNextLevel} XP until level {gamification.level + 1}
              </p>
            </div>
            <Button variant="secondary" icon={Award} onClick={() => navigate('/achievements')}>
              View achievements
            </Button>
          </div>

          <div className="mt-5">
            <div className="flex flex-wrap items-center justify-between gap-2 text-xs text-text-secondary">
              <span className="font-medium">
                {gamification.currentLevelXp} / {gamification.nextLevelXp} XP
              </span>
              <span>
                {gamification.unlockedAchievements}/{gamification.totalAchievements} achievements
              </span>
            </div>
            <ProgressBar
              value={gamification.progressToNextLevelPercentage}
              showLabel={false}
              className="mt-2"
              barClassName="bg-primary"
            />
          </div>

          <div className="mt-5 border-t border-border pt-4">
            <h3 className="text-sm font-semibold text-text-secondary">Recent achievements</h3>
            {gamification.recentUnlocks.length === 0 ? (
              <p className="mt-3 rounded-xl border border-dashed border-border bg-surface p-4 text-sm text-muted">
                No achievements yet. Your first unlock will appear here.
              </p>
            ) : (
              <ul className="mt-3 grid gap-2 sm:grid-cols-3">
                {gamification.recentUnlocks.slice(0, 3).map((unlock) => (
                  <li
                    key={unlock.id}
                    className="flex items-center gap-2 rounded-xl border border-border bg-surface p-2.5"
                  >
                    <Award className="h-4 w-4 shrink-0 text-accent" />
                    <div className="min-w-0">
                      <p className="truncate text-xs font-medium text-text">{unlock.name}</p>
                      <p className="text-[11px] text-muted">
                        {formatTimestamp(unlock.unlockedAt, user?.timezone ?? 'UTC', {
                          day: 'numeric',
                          month: 'short',
                          year: 'numeric',
                        })}
                      </p>
                    </div>
                  </li>
                ))}
              </ul>
            )}
          </div>
        </Card>
      )}

      {goalSummaryQuery.isLoading ? (
        <div className="space-y-4">
          <div className="grid grid-cols-1 gap-4 xl:grid-cols-3">
            <Card>
              <Skeleton className="h-6 w-32" />
              <Skeleton className="mt-6 h-10 w-24" />
              <Skeleton className="mt-4 h-2 w-full rounded-full" />
              <Skeleton className="mt-6 h-4 w-40" />
            </Card>
            <Card className="xl:col-span-2">
              <Skeleton className="h-6 w-40" />
              <div className="mt-5 space-y-3">
                {Array.from({ length: 3 }, (_, index) => (
                  <Skeleton key={index} className="h-16 w-full rounded-xl" />
                ))}
              </div>
            </Card>
          </div>
          <div className="grid grid-cols-1 gap-4 lg:grid-cols-2">
            {Array.from({ length: 2 }, (_, index) => (
              <Card key={index}>
                <Skeleton className="h-6 w-36" />
                <div className="mt-5 space-y-3">
                  <Skeleton className="h-14 w-full rounded-xl" />
                  <Skeleton className="h-14 w-full rounded-xl" />
                </div>
              </Card>
            ))}
          </div>
        </div>
      ) : goalSummaryQuery.isError || !goalSummary ? (
        <Card className="flex flex-wrap items-center justify-between gap-3">
          <p role="alert" className="text-sm font-medium text-destructive">
            {describeApiError(goalSummaryQuery.error, 'Unable to load your goals.').message}
          </p>
          <Button variant="secondary" onClick={() => void goalSummaryQuery.refetch()}>
            Retry
          </Button>
        </Card>
      ) : (
        <>
          <section className="grid grid-cols-1 gap-4 xl:grid-cols-3">
            <Card>
              <div className="flex items-start justify-between gap-4">
                <div>
                  <h2 className="text-lg font-semibold text-text">Goal progress</h2>
                  <p className="mt-1 text-xs text-text-secondary">
                    Measured from real habit completions.
                  </p>
                </div>
                <div className="rounded-xl bg-primary/10 p-3 text-primary">
                  <Target className="h-5 w-5" />
                </div>
              </div>

              <div className="mt-6">
                <div className="flex items-end justify-between gap-3">
                  <p className="text-4xl font-bold text-text">
                    {Math.round(goalSummary.overallProgressPercentage)}%
                  </p>
                  <p className="pb-1 text-xs text-text-secondary">overall</p>
                </div>
                <ProgressBar
                  value={goalSummary.overallProgressPercentage}
                  showLabel={false}
                  className="mt-3"
                />
              </div>

              <div className="mt-6 grid grid-cols-3 gap-2 text-center">
                <div className="rounded-lg bg-surface p-2">
                  <p className="text-lg font-semibold text-text">{goalSummary.activeGoals}</p>
                  <p className="text-[11px] text-text-secondary">Active</p>
                </div>
                <div className="rounded-lg bg-surface p-2">
                  <p className="text-lg font-semibold text-text">{goalSummary.completedGoals}</p>
                  <p className="text-[11px] text-text-secondary">Completed</p>
                </div>
                <div className="rounded-lg bg-surface p-2">
                  <p className="text-lg font-semibold text-text">{goalSummary.failedGoals}</p>
                  <p className="text-[11px] text-text-secondary">Missed</p>
                </div>
              </div>
              <p className="mt-4 text-xs text-muted">
                {goalSummary.totalGoals} total goal{goalSummary.totalGoals === 1 ? '' : 's'} ·{' '}
                {goalSummary.timezone}
              </p>
            </Card>

            <Card className="xl:col-span-2">
              <div className="flex flex-wrap items-center justify-between gap-3">
                <div>
                  <h2 className="text-lg font-semibold text-text">Goals in progress</h2>
                  <p className="mt-1 text-sm text-text-secondary">
                    Your nearest active targets and their live progress.
                  </p>
                </div>
                <Button variant="secondary" icon={Target} onClick={() => navigate('/goals')}>
                  Manage goals
                </Button>
              </div>
              <div className="mt-5">
                {goalSummary.activeGoalsPreview.length === 0 ? (
                  <EmptyState
                    icon={Target}
                    title="No active goals"
                    description="Link a habit to a target and progress will appear here automatically."
                    action={{ label: 'Set a goal', onClick: () => navigate('/goals?create=1') }}
                  />
                ) : (
                  <ul className="space-y-3">
                    {goalSummary.activeGoalsPreview.map((goal) => renderGoalRow(goal, 'active'))}
                  </ul>
                )}
              </div>
            </Card>
          </section>

          <section className="grid grid-cols-1 gap-4 lg:grid-cols-2">
            <Card>
              <div className="flex items-start justify-between gap-4">
                <div>
                  <h2 className="text-lg font-semibold text-text">Upcoming deadlines</h2>
                  <p className="mt-1 text-sm text-text-secondary">
                    Active goals with a target date ahead.
                  </p>
                </div>
                <div className="rounded-xl bg-warning/15 p-3 text-warning">
                  <Clock3 className="h-5 w-5" />
                </div>
              </div>
              <div className="mt-5">
                {goalSummary.upcomingDeadlines.length === 0 ? (
                  <p className="rounded-xl border border-dashed border-border bg-surface p-4 text-sm text-muted">
                    Nothing due yet. Add a deadline to an active goal to see it here.
                  </p>
                ) : (
                  <ul className="space-y-3">
                    {goalSummary.upcomingDeadlines.map((goal) => renderGoalRow(goal, 'deadline'))}
                  </ul>
                )}
              </div>
            </Card>

            <Card>
              <div className="flex items-start justify-between gap-4">
                <div>
                  <h2 className="text-lg font-semibold text-text">Recently completed</h2>
                  <p className="mt-1 text-sm text-text-secondary">
                    Targets reached through tracked habit history.
                  </p>
                </div>
                <div className="rounded-xl bg-accent/15 p-3 text-accent">
                  <CheckCircle className="h-5 w-5" />
                </div>
              </div>
              <div className="mt-5">
                {goalSummary.recentlyCompleted.length === 0 ? (
                  <p className="rounded-xl border border-dashed border-border bg-surface p-4 text-sm text-muted">
                    No goals completed yet. Your finished targets will show up here.
                  </p>
                ) : (
                  <ul className="space-y-3">
                    {goalSummary.recentlyCompleted.map((goal) => renderGoalRow(goal, 'completed'))}
                  </ul>
                )}
              </div>
            </Card>
          </section>
        </>
      )}

      <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-4">
        <Card>
          <div className="flex items-start justify-between gap-4">
            <div>
              <div className="text-3xl font-bold text-text">
                {activeQuery.isLoading || activeQuery.isError ? '—' : activeCount}
              </div>
              <div className="mt-1 text-sm font-medium text-text-secondary">Active habits</div>
              <div className="mt-1 text-xs text-muted">Routines currently in progress</div>
            </div>
            <div className="rounded-xl bg-primary/10 p-3 text-primary">
              <ListChecks className="h-5 w-5" />
            </div>
          </div>
        </Card>
        <Card>
          <div className="flex items-start justify-between gap-4">
            <div>
              <div className="text-3xl font-bold text-text">
                {archivedQuery.isLoading || archivedQuery.isError ? '—' : archivedCount}
              </div>
              <div className="mt-1 text-sm font-medium text-text-secondary">Archived habits</div>
              <div className="mt-1 text-xs text-muted">Kept for reference, not scheduled</div>
            </div>
            <div className="rounded-xl bg-surface p-3 text-text-secondary">
              <Archive className="h-5 w-5" />
            </div>
          </div>
        </Card>
        <Card>
          <div className="flex items-start justify-between gap-4">
            <div>
              <div className="text-3xl font-bold text-text">
                {streakQuery.isLoading || streakQuery.isError
                  ? '—'
                  : streakSummary?.totalCurrentStreakDays ?? 0}
              </div>
              <div className="mt-1 text-sm font-medium text-text-secondary">Current streak days</div>
              <div className="mt-1 text-xs text-muted">
                {streakQuery.isError
                  ? 'Unavailable'
                  : `${streakSummary?.habitsWithActiveStreak ?? 0} habit${(streakSummary?.habitsWithActiveStreak ?? 0) === 1 ? '' : 's'} on a streak`}
              </div>
            </div>
            <div className="rounded-xl bg-warning/15 p-3 text-warning">
              <Flame className="h-5 w-5" />
            </div>
          </div>
        </Card>
        <Card>
          <div className="flex items-start justify-between gap-4">
            <div>
              <div className="text-3xl font-bold text-text">
                {streakQuery.isLoading || streakQuery.isError
                  ? '—'
                  : `${Math.round(streakSummary?.averageConsistencyPercentage ?? 0)}%`}
              </div>
              <div className="mt-1 text-sm font-medium text-text-secondary">Avg consistency</div>
              <div className="mt-1 text-xs text-muted">
                {streakQuery.isError
                  ? 'Unavailable'
                  : `Longest streak: ${streakSummary?.longestStreak ?? 0} day${(streakSummary?.longestStreak ?? 0) === 1 ? '' : 's'}`}
              </div>
            </div>
            <div className="rounded-xl bg-accent/15 p-3 text-accent">
              <Trophy className="h-5 w-5" />
            </div>
          </div>
        </Card>
      </div>

      {habitCountsUnavailable && (
        <Card className="flex flex-wrap items-center justify-between gap-3">
          <div className="space-y-1">
            {activeQuery.isError && (
              <p role="alert" className="text-sm font-medium text-destructive">
                {describeApiError(activeQuery.error, 'Unable to load active habit counts.').message}
              </p>
            )}
            {archivedQuery.isError && (
              <p role="alert" className="text-sm font-medium text-destructive">
                {describeApiError(archivedQuery.error, 'Unable to load archived habit counts.').message}
              </p>
            )}
          </div>
          <div className="flex gap-2">
            {activeQuery.isError && (
              <Button variant="secondary" onClick={() => void activeQuery.refetch()}>
                Retry active
              </Button>
            )}
            {archivedQuery.isError && (
              <Button variant="secondary" onClick={() => void archivedQuery.refetch()}>
                Retry archived
              </Button>
            )}
          </div>
        </Card>
      )}

      {streakQuery.isError && (
        <Card className="flex flex-wrap items-center justify-between gap-3">
          <p role="alert" className="text-sm font-medium text-destructive">
            {describeApiError(streakQuery.error, 'Unable to load streak statistics.').message}
          </p>
          <Button variant="secondary" onClick={() => void streakQuery.refetch()}>
            Retry
          </Button>
        </Card>
      )}

      <Card>
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div>
            <h2 className="text-lg font-semibold text-text">Your active habits</h2>
            <p className="mt-1 text-sm text-text-secondary">
              A quick look at the routines you are building.
            </p>
          </div>
          <Button variant="secondary" icon={PlusCircle} onClick={() => navigate('/habits')}>
            Manage habits
          </Button>
        </div>

        <div className="mt-5">
          {activeQuery.isLoading ? (
            <div className="space-y-3">
              {Array.from({ length: 3 }, (_, index) => (
                <div key={index} className="flex items-center gap-3 rounded-xl border border-border p-3">
                  <Skeleton className="h-10 w-10 rounded-xl" />
                  <div className="flex-1 space-y-2">
                    <Skeleton className="h-4 w-1/3" />
                    <Skeleton className="h-3 w-1/2" />
                  </div>
                </div>
              ))}
            </div>
          ) : activeQuery.isError ? (
            <div className="flex flex-wrap items-center justify-between gap-3">
              <p role="alert" className="text-sm font-medium text-destructive">
                {describeApiError(activeQuery.error, 'Unable to load your habits.').message}
              </p>
              <Button variant="secondary" onClick={() => void activeQuery.refetch()}>
                Retry
              </Button>
            </div>
          ) : activeHabits.length === 0 ? (
            <EmptyState
              icon={CheckCircle}
              title="No active habits yet"
              description="Create your first habit to see it here."
              action={{
                label: 'Create a habit',
                onClick: () => navigate('/habits?create=1'),
              }}
            />
          ) : (
            <ul className="space-y-3">
              {activeHabits.map((habit) => {
                const Icon = HABIT_ICON_COMPONENTS[habit.icon];
                return (
                  <li
                    key={habit.id}
                    className="flex flex-col gap-3 rounded-xl border border-border p-3 sm:flex-row sm:items-center sm:justify-between"
                  >
                    <div className="flex min-w-0 items-center gap-3">
                      <div
                        className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl border"
                        style={{
                          backgroundColor: `${habit.color}22`,
                          borderColor: `${habit.color}55`,
                          color: habit.color,
                        }}
                      >
                        <Icon size={18} />
                      </div>
                      <div className="min-w-0">
                        <p className="truncate font-medium text-text">{habit.name}</p>
                        <p className="truncate text-xs text-text-secondary">
                          {habit.categoryName || categoryLabel(habit.category)}
                        </p>
                      </div>
                    </div>
                    <div className="flex flex-wrap items-center gap-2">
                      {(() => {
                        const streak = streakSummary?.habits.find((s) => s.habitId === habit.id);
                        if (!streak) return null;
                        return (
                          <Badge variant="warning">
                            <Flame size={12} /> {streak.currentStreak} day{streak.currentStreak === 1 ? '' : 's'}
                          </Badge>
                        );
                      })()}
                      <Badge variant="neutral">
                        {habit.scheduleSummary ||
                          describeSchedule(habit.frequency, habit.weekdays)}
                      </Badge>
                      <Badge variant="muted">Active</Badge>
                    </div>
                  </li>
                );
              })}
            </ul>
          )}
        </div>
      </Card>

      <Card>
        <h2 className="mb-4 text-lg font-semibold text-text">Quick actions</h2>
        <div className="flex flex-wrap gap-3">
          <Button href="/habits?create=1" icon={PlusCircle}>
            Add Habit
          </Button>
          <Button href="/calendar" icon={CalendarDays} variant="secondary">
            Open Calendar
          </Button>
          <Button href="/analytics" icon={BarChart2} variant="secondary">
            View Analytics
          </Button>
          <Button href="/goals?create=1" icon={Target} variant="secondary">
            Set Goals
          </Button>
          <Button href="/achievements" icon={Trophy} variant="secondary">
            Achievements
          </Button>
          <Button href="/settings" icon={Settings2} variant="secondary">
            Settings
          </Button>
        </div>
      </Card>
    </div>
  );
}
