import { useQuery } from '@tanstack/react-query';
import {
  Award,
  CheckCircle2,
  Flame,
  Lock,
  Moon,
  Sparkles,
  Target,
  TrendingUp,
  Trophy,
  Zap,
} from 'lucide-react';
import type { ComponentType } from 'react';
import { Badge } from '@/components/ui/Badge';
import { Button } from '@/components/ui/Button';
import { Card } from '@/components/ui/Card';
import { EmptyState } from '@/components/ui/EmptyState';
import { ProgressBar } from '@/components/ui/ProgressBar';
import { Skeleton } from '@/components/ui/Skeleton';
import { useAuth } from '@/context/AuthContext';
import { achievementService } from '@/services/achievementService';
import type {
  AchievementCategory,
  AchievementIconName,
  AchievementResponse,
  UnlockedAchievementResponse,
} from '@/types';
import { cn } from '@/utils/cn';
import { formatTimestamp } from '@/utils/date';
import { describeApiError } from '@/utils/errors';

const ICONS: Record<AchievementIconName, ComponentType<any>> = {
  flame: Flame,
  'check-circle': CheckCircle2,
  award: Award,
  'trending-up': TrendingUp,
  moon: Moon,
  target: Target,
  zap: Zap,
};

const CATEGORY_LABELS: Record<AchievementCategory, string> = {
  FOUNDATION: 'Foundation',
  STREAK: 'Streak',
  MILESTONE: 'Milestone',
  GOAL: 'Goal',
  CONSISTENCY: 'Consistency',
};

function AchievementCard({ achievement }: { achievement: AchievementResponse }) {
  const { user } = useAuth();
  const timezone = user?.timezone ?? 'UTC';
  const Icon = ICONS[achievement.icon] ?? Award;
  const unlocked = achievement.unlocked;

  return (
    <article
      className={cn(
        'flex h-full flex-col rounded-xl border bg-card p-4',
        unlocked ? 'border-accent' : 'border-border',
      )}
    >
      <div className="flex items-start gap-3">
        <div
          className={cn(
            'rounded-xl p-2.5',
            unlocked ? 'bg-accent/15 text-accent' : 'bg-surface text-muted',
          )}
        >
          <Icon className="h-5 w-5" />
        </div>
        <div className="min-w-0 flex-1">
          <div className="flex flex-wrap items-start justify-between gap-2">
            <p className={cn('font-semibold text-text', !unlocked && 'text-text-secondary')}>
              {achievement.name}
            </p>
            <Badge variant={unlocked ? 'success' : 'muted'}>
              {unlocked ? <CheckCircle2 size={12} /> : <Lock size={12} />}
              {unlocked ? 'Unlocked' : 'Locked'}
            </Badge>
          </div>
          <p className="mt-1 text-[11px] font-semibold uppercase tracking-wide text-muted">
            {CATEGORY_LABELS[achievement.category]}
          </p>
        </div>
      </div>

      <p className="mt-3 text-sm text-text-secondary">{achievement.description}</p>
      <p className="mt-1 text-xs text-muted">{achievement.criteriaDescription}</p>

      <div className="mt-4">
        <div className="flex items-center justify-between text-xs text-text-secondary">
          <span className="font-medium">
            {achievement.currentProgress}/{achievement.criteriaTarget}
          </span>
          <span>{Math.round(achievement.progressPercentage)}%</span>
        </div>
        <ProgressBar
          value={achievement.progressPercentage}
          size="sm"
          showLabel={false}
          className="mt-2"
          barClassName={unlocked ? 'bg-accent' : undefined}
        />
      </div>

      <div className="mt-4 flex flex-wrap items-center justify-between gap-2 border-t border-border pt-3">
        <Badge variant="primary">
          <Sparkles size={12} /> {achievement.xpReward} XP
        </Badge>
        <span className="text-[11px] text-muted">
          {unlocked && achievement.unlockedAt
            ? `Unlocked ${formatTimestamp(achievement.unlockedAt, timezone, { day: 'numeric', month: 'short', year: 'numeric' })}`
            : achievement.remaining > 0
              ? `${achievement.remaining} to go`
              : 'Ready to unlock'}
        </span>
      </div>
    </article>
  );
}

function RecentUnlock({ unlock }: { unlock: UnlockedAchievementResponse }) {
  const { user } = useAuth();
  const timezone = user?.timezone ?? 'UTC';
  const Icon = ICONS[unlock.icon] ?? Award;
  return (
    <li className="flex items-center gap-3 rounded-xl border border-border bg-surface p-3">
      <div className="rounded-lg bg-accent/15 p-2 text-accent">
        <Icon size={16} />
      </div>
      <div className="min-w-0 flex-1">
        <p className="truncate text-sm font-medium text-text">{unlock.name}</p>
        <p className="text-xs text-muted">
          {formatTimestamp(unlock.unlockedAt, timezone, { day: 'numeric', month: 'short', year: 'numeric' })}
        </p>
      </div>
      <Badge variant="success">+{unlock.xpReward} XP</Badge>
    </li>
  );
}

export default function AchievementsPage() {
  const progressQuery = useQuery({
    queryKey: ['achievements', 'progress'],
    queryFn: achievementService.getProgress,
  });
  const profileQuery = useQuery({
    queryKey: ['gamification', 'profile'],
    queryFn: achievementService.getProfile,
  });
  const leaderboardQuery = useQuery({
    queryKey: ['gamification', 'leaderboard'],
    queryFn: () => achievementService.getLeaderboard(5),
  });

  const retry = () => {
    void progressQuery.refetch();
    void profileQuery.refetch();
    void leaderboardQuery.refetch();
  };

  if (progressQuery.isLoading || profileQuery.isLoading || leaderboardQuery.isLoading) {
    return (
      <div className="space-y-6 fade-in-up">
        <Skeleton className="h-32 w-full rounded-xl" />
        <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-3">
          {Array.from({ length: 6 }, (_, index) => (
            <Skeleton key={index} className="h-52 w-full rounded-xl" />
          ))}
        </div>
      </div>
    );
  }

  const error = progressQuery.error ?? profileQuery.error ?? leaderboardQuery.error;
  const progress = progressQuery.data;
  const profile = profileQuery.data;
  const leaderboard = leaderboardQuery.data;
  if (error || !progress || !profile || !leaderboard) {
    return (
      <Card className="flex flex-wrap items-center justify-between gap-3">
        <p role="alert" className="text-sm font-medium text-destructive">
          {describeApiError(error, 'Unable to load your achievements.').message}
        </p>
        <Button variant="secondary" onClick={retry}>
          Retry
        </Button>
      </Card>
    );
  }

  const unlocked = progress.achievements.filter((achievement) => achievement.unlocked);
  const inProgress = progress.achievements.filter(
    (achievement) => !achievement.unlocked && achievement.currentProgress > 0,
  );
  const locked = progress.achievements.filter(
    (achievement) => !achievement.unlocked && achievement.currentProgress === 0,
  );

  return (
    <div className="space-y-8 fade-in-up">
      <Card>
        <div className="flex flex-wrap items-start justify-between gap-6">
          <div>
            <div className="flex flex-wrap items-center gap-2">
              <Badge variant="primary">
                <Trophy size={12} /> Level {profile.level}
              </Badge>
              <Badge variant="success">
                <Sparkles size={12} /> {profile.totalXp} XP
              </Badge>
            </div>
            <h1 className="mt-3 text-3xl font-bold text-text">Achievements</h1>
            <p className="mt-1 text-sm text-text-secondary">
              Every milestone is earned from your real tracked habits and goals.
            </p>
          </div>
          <div className="w-full max-w-sm">
            <div className="flex items-center justify-between text-xs text-text-secondary">
              <span className="font-medium">
                {profile.currentLevelXp} / {profile.nextLevelXp} XP
              </span>
              <span>{profile.xpToNextLevel} XP to level {profile.level + 1}</span>
            </div>
            <ProgressBar
              value={profile.progressToNextLevelPercentage}
              className="mt-2"
              barClassName="bg-primary"
            />
          </div>
        </div>
      </Card>

      <section className="grid gap-4 lg:grid-cols-3">
        <Card>
          <div className="flex items-start justify-between gap-4">
            <div>
              <h2 className="text-lg font-semibold text-text">Progress overview</h2>
              <p className="mt-1 text-xs text-text-secondary">Across all predefined achievements.</p>
            </div>
            <div className="rounded-xl bg-primary/10 p-3 text-primary">
              <Target className="h-5 w-5" />
            </div>
          </div>
          <div className="mt-6 grid grid-cols-3 gap-2 text-center">
            <div className="rounded-lg bg-surface p-3">
              <p className="text-xl font-semibold text-accent">{progress.unlockedAchievements}</p>
              <p className="text-[11px] text-text-secondary">Unlocked</p>
            </div>
            <div className="rounded-lg bg-surface p-3">
              <p className="text-xl font-semibold text-text">{progress.inProgressAchievements}</p>
              <p className="text-[11px] text-text-secondary">In progress</p>
            </div>
            <div className="rounded-lg bg-surface p-3">
              <p className="text-xl font-semibold text-text">{progress.totalAchievements}</p>
              <p className="text-[11px] text-text-secondary">Available</p>
            </div>
          </div>
          <div className="mt-5">
            <div className="flex items-center justify-between text-xs text-text-secondary">
              <span>Overall completion</span>
              <span>{Math.round(progress.overallProgressPercentage)}%</span>
            </div>
            <ProgressBar value={progress.overallProgressPercentage} className="mt-2" />
          </div>
          <p className="mt-4 text-xs text-muted">Timezone: {progress.timezone}</p>
        </Card>

        <Card className="lg:col-span-2">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <div>
              <h2 className="text-lg font-semibold text-text">Recently unlocked</h2>
              <p className="mt-1 text-sm text-text-secondary">
                Milestones already earned stay on your record.
              </p>
            </div>
            <Badge variant="neutral">{progress.recentUnlocks.length} recorded</Badge>
          </div>
          <div className="mt-5">
            {progress.recentUnlocks.length === 0 ? (
              <EmptyState
                icon={Award}
                title="No unlocks yet"
                description="Complete a scheduled habit to earn your first achievement."
              />
            ) : (
              <ul className="grid gap-3 sm:grid-cols-2">
                {progress.recentUnlocks.slice(0, 6).map((unlock) => (
                  <RecentUnlock key={unlock.id} unlock={unlock} />
                ))}
              </ul>
            )}
          </div>
        </Card>
      </section>

      {unlocked.length > 0 && (
        <Card>
          <div className="flex flex-wrap items-center justify-between gap-3">
            <h2 className="text-lg font-semibold text-text">Unlocked ({unlocked.length})</h2>
            <Badge variant="success">Earned from real activity</Badge>
          </div>
          <div className="mt-5 grid gap-4 sm:grid-cols-2 xl:grid-cols-3">
            {unlocked.map((achievement) => (
              <AchievementCard key={achievement.id} achievement={achievement} />
            ))}
          </div>
        </Card>
      )}

      {inProgress.length > 0 && (
        <Card>
          <h2 className="text-lg font-semibold text-text">In progress ({inProgress.length})</h2>
          <div className="mt-5 grid gap-4 sm:grid-cols-2 xl:grid-cols-3">
            {inProgress.map((achievement) => (
              <AchievementCard key={achievement.id} achievement={achievement} />
            ))}
          </div>
        </Card>
      )}

      {locked.length > 0 && (
        <Card>
          <h2 className="text-lg font-semibold text-text">Locked ({locked.length})</h2>
          <div className="mt-5 grid gap-4 sm:grid-cols-2 xl:grid-cols-3">
            {locked.map((achievement) => (
              <AchievementCard key={achievement.id} achievement={achievement} />
            ))}
          </div>
        </Card>
      )}

      <Card>
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div>
            <h2 className="text-lg font-semibold text-text">Leaderboard</h2>
            <p className="mt-1 text-sm text-text-secondary">
              Public level and XP only — no private profile details.
            </p>
          </div>
          <Badge variant="neutral">{leaderboard.totalParticipants} participants</Badge>
        </div>
        <div className="mt-5">
          {leaderboard.entries.length === 0 ? (
            <p className="rounded-xl border border-dashed border-border bg-surface p-4 text-sm text-muted">
              No ranked players yet.
            </p>
          ) : (
            <ol className="space-y-2">
              {leaderboard.entries.map((entry) => (
                <li
                  key={entry.userId}
                  className="flex items-center gap-3 rounded-xl border border-border bg-surface p-3"
                >
                  <span className="w-6 shrink-0 text-center text-sm font-semibold text-muted">
                    {entry.rank}
                  </span>
                  <div className="min-w-0 flex-1">
                    <p className="truncate text-sm font-medium text-text">{entry.displayName}</p>
                    <p className="text-xs text-muted">
                      Level {entry.level} · {entry.unlockedAchievements} achievements
                    </p>
                  </div>
                  <Badge variant="primary">{entry.totalXp} XP</Badge>
                </li>
              ))}
            </ol>
          )}
        </div>
      </Card>
    </div>
  );
}
