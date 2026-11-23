import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  ArrowDown,
  ArrowLeft,
  ArrowRight,
  ArrowUp,
  CheckCircle,
  Plus,
  Tags,
} from 'lucide-react';
import { useEffect, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { CategoryManagerModal } from '@/components/categories/CategoryManagerModal';
import { HabitCard } from '@/components/habits/HabitCard';
import { HabitFormModal } from '@/components/habits/HabitFormModal';
import { DailyTrackingPanel } from '@/components/tracking/DailyTrackingPanel';
import { Button } from '@/components/ui/Button';
import { Card } from '@/components/ui/Card';
import { EmptyState } from '@/components/ui/EmptyState';
import { Input } from '@/components/ui/Input';
import { Modal } from '@/components/ui/Modal';
import { Select } from '@/components/ui/Select';
import { Skeleton } from '@/components/ui/Skeleton';
import { useToast } from '@/context/ToastContext';
import { HABIT_CATEGORIES, HABIT_STATUSES, categoryOptions } from '@/data/habitOptions';
import { categoryService } from '@/services/categoryService';
import { habitService } from '@/services/habitService';
import { streakService } from '@/services/streakService';
import type { HabitQuery, HabitResponse, HabitStatus } from '@/types';
import { invalidateHabitData } from '@/utils/cache';
import { describeApiError } from '@/utils/errors';

const PAGE_SIZE = 9;
type StatusFilter = HabitStatus | 'ALL';
type SortField = NonNullable<HabitQuery['sortBy']>;

export default function HabitsPage() {
  const queryClient = useQueryClient();
  const { showToast } = useToast();
  const [searchParams, setSearchParams] = useSearchParams();

  const [search, setSearch] = useState('');
  const [debouncedSearch, setDebouncedSearch] = useState('');
  const [category, setCategory] = useState<string>('');
  const [status, setStatus] = useState<StatusFilter>('ACTIVE');
  const [sortBy, setSortBy] = useState<SortField>('createdAt');
  const [direction, setDirection] = useState<'asc' | 'desc'>('desc');
  const [page, setPage] = useState(0);
  const [formOpen, setFormOpen] = useState(false);
  const [categoryManagerOpen, setCategoryManagerOpen] = useState(false);
  const [editingHabit, setEditingHabit] = useState<HabitResponse | null>(null);
  const [deletingHabit, setDeletingHabit] = useState<HabitResponse | null>(null);

  useEffect(() => {
    const timer = window.setTimeout(() => setDebouncedSearch(search), 300);
    return () => window.clearTimeout(timer);
  }, [search]);

  useEffect(() => {
    setPage(0);
  }, [debouncedSearch, category, status, sortBy, direction]);

  // Dashboard "Add Habit" links here with ?create=1 so the action opens the form directly.
  useEffect(() => {
    if (searchParams.get('create') !== '1') return;
    setEditingHabit(null);
    setFormOpen(true);
    const next = new URLSearchParams(searchParams);
    next.delete('create');
    setSearchParams(next, { replace: true });
  }, [searchParams, setSearchParams]);

  const query: HabitQuery = {
    page,
    size: PAGE_SIZE,
    search: debouncedSearch,
    category,
    status,
    sortBy,
    direction,
  };

  const habitsQuery = useQuery({
    queryKey: ['habits', query],
    queryFn: () => habitService.listHabits(query),
  });

  const categoriesQuery = useQuery({
    queryKey: ['categories'],
    queryFn: categoryService.listCategories,
  });

  const streaksQuery = useQuery({
    queryKey: ['streaks', 'all'],
    queryFn: streakService.getAllStreaks,
  });

  const statusMutation = useMutation({
    mutationFn: ({
      habit,
      action,
    }: {
      habit: HabitResponse;
      action: 'archive' | 'restore';
    }) =>
      action === 'archive'
        ? habitService.archiveHabit(habit.id)
        : habitService.restoreHabit(habit.id),
    onSuccess: (_result, variables) => {
      invalidateHabitData(queryClient);
      showToast(
        variables.action === 'archive' ? 'Habit archived.' : 'Habit restored.',
        'success',
      );
    },
    onError: (cause: unknown) => {
      showToast(describeApiError(cause, 'Unable to update this habit.').message, 'error');
    },
  });

  const deleteMutation = useMutation({
    mutationFn: (habit: HabitResponse) => habitService.deleteHabit(habit.id),
    onSuccess: () => {
      invalidateHabitData(queryClient);
      setDeletingHabit(null);
      showToast('Habit deleted.', 'success');
    },
    onError: (cause: unknown) => {
      showToast(describeApiError(cause, 'Unable to delete this habit.').message, 'error');
    },
  });

  const openCreate = (): void => {
    setEditingHabit(null);
    setFormOpen(true);
  };

  const openEdit = (habit: HabitResponse): void => {
    setEditingHabit(habit);
    setFormOpen(true);
  };

  const clearFilters = (): void => {
    setSearch('');
    setDebouncedSearch('');
    setCategory('');
    setStatus('ACTIVE');
    setSortBy('createdAt');
    setDirection('desc');
    setPage(0);
  };

  const hasFilters =
    Boolean(search.trim()) ||
    Boolean(category) ||
    status !== 'ACTIVE' ||
    sortBy !== 'createdAt' ||
    direction !== 'desc';
  const data = habitsQuery.data;
  const busy = statusMutation.isPending || deleteMutation.isPending;
  const categoryFilterOptions: { value: string; label: string }[] = categoriesQuery.data
    ? categoryOptions(categoriesQuery.data)
    : HABIT_CATEGORIES.map((option) => ({ value: option.value as string, label: option.label }));

  return (
    <div className="space-y-8 fade-in-up">
      <header className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <h1 className="text-3xl font-bold text-text">My Habits</h1>
          <p className="mt-1 text-sm text-text-secondary">
            Create, organise and manage every habit in one place.
          </p>
        </div>
        <div className="flex flex-wrap gap-3">
          <Button
            variant="secondary"
            icon={Tags}
            onClick={() => setCategoryManagerOpen(true)}
          >
            Manage categories
          </Button>
          <Button icon={Plus} onClick={openCreate}>
            Add Habit
          </Button>
        </div>
      </header>

      <Card className="flex flex-col gap-3 lg:flex-row lg:items-center">
        <div className="grid flex-1 gap-3 sm:grid-cols-2 xl:grid-cols-5">
          <Input
            type="search"
            value={search}
            placeholder="Search habits..."
            aria-label="Search habits"
            className="sm:col-span-2 xl:col-span-1"
            onChange={(event) => setSearch(event.target.value)}
          />
          <Select
            aria-label="Filter by category"
            value={category}
            onChange={(event) => setCategory(event.target.value)}
          >
            <option value="">All categories</option>
            {categoryFilterOptions.map((option) => (
              <option key={option.value} value={option.value}>
                {option.label}
              </option>
            ))}
          </Select>
          <Select
            aria-label="Filter by status"
            value={status}
            onChange={(event) => setStatus(event.target.value as StatusFilter)}
          >
            <option value="ALL">All statuses</option>
            {HABIT_STATUSES.map((option) => (
              <option key={option.value} value={option.value}>
                {option.label}
              </option>
            ))}
          </Select>
          <Select
            aria-label="Sort habits"
            value={sortBy}
            onChange={(event) => setSortBy(event.target.value as SortField)}
          >
            <option value="createdAt">Creation date</option>
            <option value="name">Name</option>
            <option value="status">Status</option>
          </Select>
          <Button
            variant="secondary"
            icon={direction === 'asc' ? ArrowUp : ArrowDown}
            onClick={() => setDirection((previous) => (previous === 'asc' ? 'desc' : 'asc'))}
          >
            {direction === 'asc' ? 'Ascending' : 'Descending'}
          </Button>
        </div>
        {hasFilters && (
          <Button variant="ghost" onClick={clearFilters}>
            Clear filters
          </Button>
        )}
      </Card>

      <DailyTrackingPanel />

      {habitsQuery.isFetching && !habitsQuery.isLoading && (
        <p className="text-xs text-muted">Updating habits…</p>
      )}

      {habitsQuery.isLoading ? (
        <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-3">
          {Array.from({ length: 6 }, (_, index) => (
            <Card key={index} className="h-56 space-y-4">
              <div className="flex gap-3">
                <Skeleton className="h-11 w-11 rounded-xl" />
                <div className="flex-1 space-y-2">
                  <Skeleton className="h-5 w-2/3" />
                  <Skeleton className="h-4 w-full" />
                </div>
              </div>
              <div className="flex gap-2">
                <Skeleton className="h-6 w-20 rounded-full" />
                <Skeleton className="h-6 w-28 rounded-full" />
              </div>
              <Skeleton className="h-px w-full" />
              <Skeleton className="h-4 w-1/2" />
            </Card>
          ))}
        </div>
      ) : habitsQuery.isError ? (
        <Card className="flex flex-wrap items-center justify-between gap-4">
          <p role="alert" className="text-sm font-medium text-destructive">
            {describeApiError(habitsQuery.error, 'Unable to load your habits.').message}
          </p>
          <Button variant="secondary" onClick={() => void habitsQuery.refetch()}>
            Retry
          </Button>
        </Card>
      ) : !data || data.content.length === 0 ? (
        <EmptyState
          icon={CheckCircle}
          title={hasFilters ? 'No habits match your filters' : 'Start your first habit'}
          description={
            hasFilters
              ? 'Try a different search, category or status.'
              : 'Create a habit to begin building a better routine.'
          }
          action={
            hasFilters
              ? { label: 'Clear filters', onClick: clearFilters, variant: 'secondary' }
              : { label: 'Add Habit', onClick: openCreate }
          }
        />
      ) : (
        <>
          <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-3">
            {data.content.map((habit) => (
              <HabitCard
                key={habit.id}
                habit={habit}
                streak={streaksQuery.data?.find((s) => s.habitId === habit.id)}
                streakLoading={streaksQuery.isLoading}
                streakError={
                  streaksQuery.isError
                    ? describeApiError(streaksQuery.error, 'Unable to load streak data.').message
                    : null
                }
                busy={busy}
                onEdit={() => openEdit(habit)}
                onDelete={() => setDeletingHabit(habit)}
                onArchive={() =>
                  statusMutation.mutate({ habit, action: 'archive' })
                }
                onRestore={() =>
                  statusMutation.mutate({ habit, action: 'restore' })
                }
              />
            ))}
          </div>

          {data.totalPages > 1 && (
            <div className="flex flex-wrap items-center justify-between gap-3">
              <p className="text-sm text-text-secondary">
                Page {data.page + 1} of {data.totalPages} · {data.totalElements} habits
              </p>
              <div className="flex gap-2">
                <Button
                  variant="secondary"
                  icon={ArrowLeft}
                  disabled={data.first}
                  onClick={() => setPage((previous) => Math.max(0, previous - 1))}
                >
                  Previous
                </Button>
                <Button
                  variant="secondary"
                  icon={ArrowRight}
                  disabled={data.last}
                  onClick={() => setPage((previous) => previous + 1)}
                >
                  Next
                </Button>
              </div>
            </div>
          )}
        </>
      )}

      <HabitFormModal
        open={formOpen}
        habit={editingHabit}
        onClose={() => {
          setFormOpen(false);
          setEditingHabit(null);
        }}
      />

      <Modal
        open={Boolean(deletingHabit)}
        onClose={() => setDeletingHabit(null)}
        title="Delete habit"
        description={`Delete “${deletingHabit?.name ?? ''}”? This cannot be undone.`}
        footer={
          <>
            <Button
              variant="ghost"
              disabled={deleteMutation.isPending}
              onClick={() => setDeletingHabit(null)}
            >
              Cancel
            </Button>
            <Button
              variant="danger"
              loading={deleteMutation.isPending}
              onClick={() => {
                if (deletingHabit) deleteMutation.mutate(deletingHabit);
              }}
            >
              Delete
            </Button>
          </>
        }
      >
        <p className="text-sm text-text-secondary">
          The habit and its schedule will be permanently removed from your account.
        </p>
      </Modal>

      <CategoryManagerModal
        open={categoryManagerOpen}
        onClose={() => setCategoryManagerOpen(false)}
      />
    </div>
  );
}
