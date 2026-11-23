import type { QueryClient } from '@tanstack/react-query';

/**
 * Habit, category and tracking changes affect every derived view. Invalidating the whole
 * family together keeps daily progress, streaks, analytics, goals, achievements and the
 * notification inbox consistent after a mutation.
 */
const HABIT_DERIVED_QUERY_KEYS: readonly (readonly string[])[] = [
  ['habits'],
  ['categories'],
  ['tracking'],
  ['streaks'],
  ['analytics'],
  ['goals'],
  ['achievements'],
  ['gamification'],
  ['notifications'],
  ['reminders'],
];

export function invalidateHabitData(queryClient: QueryClient): void {
  for (const queryKey of HABIT_DERIVED_QUERY_KEYS) {
    void queryClient.invalidateQueries({ queryKey: [...queryKey] });
  }
}
