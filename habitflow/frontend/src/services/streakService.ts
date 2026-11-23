import type { HabitStreak, StreakSummary } from '@/types';
import { apiRequest } from './api';

/** Real streak statistics calculated by the backend from HabitLog records. */
export const streakService = {
  getAllStreaks(): Promise<HabitStreak[]> {
    return apiRequest<HabitStreak[]>('/v1/streaks', { method: 'GET' });
  },

  getSummary(): Promise<StreakSummary> {
    return apiRequest<StreakSummary>('/v1/streaks/summary', { method: 'GET' });
  },

  getHabitStreak(habitId: string): Promise<HabitStreak> {
    return apiRequest<HabitStreak>(`/v1/habits/${habitId}/streak`, { method: 'GET' });
  },
};
