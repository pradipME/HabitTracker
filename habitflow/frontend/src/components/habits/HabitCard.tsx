import { Archive, Flame, MoreHorizontal, Pencil, RotateCcw, Trash2 } from 'lucide-react';
import { Badge } from '@/components/ui/Badge';
import { Card } from '@/components/ui/Card';
import { Dropdown } from '@/components/ui/Dropdown';
import { Skeleton } from '@/components/ui/Skeleton';
import type { HabitResponse, HabitStreak } from '@/types';
import { describeSchedule, formatHabitDate } from '@/utils/habitPresentation';
import { HABIT_ICON_COMPONENTS } from './habitIcons';

interface HabitCardProps {
  habit: HabitResponse;
  streak?: HabitStreak;
  streakLoading?: boolean;
  streakError?: string | null;
  busy?: boolean;
  onEdit: () => void;
  onDelete: () => void;
  onArchive: () => void;
  onRestore: () => void;
}

export function HabitCard({
  habit,
  streak,
  streakLoading = false,
  streakError = null,
  busy = false,
  onEdit,
  onDelete,
  onArchive,
  onRestore,
}: HabitCardProps) {
  const Icon = HABIT_ICON_COMPONENTS[habit.icon];

  return (
    <Card className="flex h-full flex-col justify-between">
      <div className="flex items-start gap-3">
        <div
          className="flex h-11 w-11 shrink-0 items-center justify-center rounded-xl border"
          style={{ backgroundColor: `${habit.color}22`, borderColor: `${habit.color}55`, color: habit.color }}
        >
          <Icon size={20} />
        </div>
        <div className="min-w-0 flex-1">
          <h3 className="truncate font-semibold text-text">{habit.name}</h3>
          {habit.description ? (
            <p className="mt-0.5 line-clamp-2 text-sm text-text-secondary">
              {habit.description}
            </p>
          ) : (
            <p className="mt-0.5 text-xs text-muted">No description</p>
          )}
        </div>
        <Dropdown label={`Actions for ${habit.name}`} trigger={<MoreHorizontal size={18} />}>
          <button
            type="button"
            disabled={busy}
            onClick={onEdit}
            className="flex w-full items-center gap-2 rounded-lg px-3 py-2 text-sm text-text transition-colors hover:bg-card-hover disabled:opacity-50"
          >
            <Pencil size={15} /> Edit
          </button>
          {habit.status === 'ACTIVE' ? (
            <button
              type="button"
              disabled={busy}
              onClick={onArchive}
              className="flex w-full items-center gap-2 rounded-lg px-3 py-2 text-sm text-text transition-colors hover:bg-card-hover disabled:opacity-50"
            >
              <Archive size={15} /> Archive
            </button>
          ) : (
            <button
              type="button"
              disabled={busy}
              onClick={onRestore}
              className="flex w-full items-center gap-2 rounded-lg px-3 py-2 text-sm text-text transition-colors hover:bg-card-hover disabled:opacity-50"
            >
              <RotateCcw size={15} /> Restore
            </button>
          )}
          <button
            type="button"
            disabled={busy}
            onClick={onDelete}
            className="flex w-full items-center gap-2 rounded-lg px-3 py-2 text-sm text-destructive transition-colors hover:bg-destructive/10 disabled:opacity-50"
          >
            <Trash2 size={15} /> Delete
          </button>
        </Dropdown>
      </div>

      <div className="mt-4 flex flex-wrap gap-2">
        <Badge variant="primary">{habit.categoryName || habit.category}</Badge>
        <Badge variant="neutral">
          {habit.scheduleSummary || describeSchedule(habit.frequency, habit.weekdays)}
        </Badge>
        <Badge variant={habit.status === 'ACTIVE' ? 'success' : 'muted'}>{habit.status}</Badge>
      </div>

      <div className="mt-4 rounded-xl border border-border bg-surface p-3">
        <div className="mb-2 flex items-center gap-1.5 text-xs font-semibold text-text-secondary">
          <Flame size={14} className="text-warning" />
          Streak statistics
        </div>
        {streakLoading ? (
          <div className="grid grid-cols-2 gap-2">
            {Array.from({ length: 4 }, (_, i) => (
              <Skeleton key={i} className="h-10 w-full rounded-lg" />
            ))}
          </div>
        ) : streakError ? (
          <p className="text-xs text-destructive">{streakError}</p>
        ) : streak ? (
          <dl className="grid grid-cols-2 gap-2 text-xs">
            <div>
              <dt className="text-muted">Current streak</dt>
              <dd className="mt-0.5 font-semibold text-text">{streak.currentStreak} day{streak.currentStreak === 1 ? '' : 's'}</dd>
            </div>
            <div>
              <dt className="text-muted">Longest streak</dt>
              <dd className="mt-0.5 font-semibold text-text">{streak.longestStreak} day{streak.longestStreak === 1 ? '' : 's'}</dd>
            </div>
            <div>
              <dt className="text-muted">Consistency</dt>
              <dd className="mt-0.5 font-semibold text-text">{Math.round(streak.consistencyPercentage)}%</dd>
            </div>
            <div>
              <dt className="text-muted">Completed days</dt>
              <dd className="mt-0.5 font-semibold text-text">{streak.totalCompletions}</dd>
            </div>
            <div className="col-span-2">
              <dt className="text-muted">Last completed</dt>
              <dd className="mt-0.5 font-medium text-text">{streak.lastCompletionDate ? formatHabitDate(streak.lastCompletionDate) : 'Never'}</dd>
            </div>
          </dl>
        ) : null}
      </div>

      <dl className="mt-4 grid grid-cols-2 gap-3 border-t border-border pt-4 text-xs">
        <div>
          <dt className="text-muted">Starts</dt>
          <dd className="mt-0.5 font-medium text-text">{formatHabitDate(habit.startDate)}</dd>
        </div>
        <div>
          <dt className="text-muted">Ends</dt>
          <dd className="mt-0.5 font-medium text-text">{formatHabitDate(habit.endDate)}</dd>
        </div>
      </dl>
    </Card>
  );
}
