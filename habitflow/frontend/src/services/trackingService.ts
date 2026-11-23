import type { DailyProgress, HabitLog, TrackingHistory } from '@/types';
import { apiRequest } from './api';

function withDate(date?: string): string {
  return date ? `?date=${encodeURIComponent(date)}` : '';
}

/** Database-backed completion and progress APIs. The JWT is injected by apiRequest. */
export const trackingService = {
  completeHabit(habitId: string, date?: string): Promise<HabitLog> {
    return apiRequest<HabitLog>(`/v1/habits/${habitId}/complete${withDate(date)}`, {
      method: 'POST',
    });
  },

  undoCompletion(habitId: string, date?: string): Promise<HabitLog> {
    return apiRequest<HabitLog>(`/v1/habits/${habitId}/complete${withDate(date)}`, {
      method: 'DELETE',
    });
  },

  listHabitLogs(habitId: string): Promise<HabitLog[]> {
    return apiRequest<HabitLog[]>(`/v1/habits/${habitId}/logs`, { method: 'GET' });
  },

  getTodayProgress(): Promise<DailyProgress> {
    return apiRequest<DailyProgress>('/v1/tracking/today', { method: 'GET' });
  },

  getDateProgress(date: string): Promise<DailyProgress> {
    return apiRequest<DailyProgress>(`/v1/tracking/date${withDate(date)}`, { method: 'GET' });
  },

  getHistory(from?: string, to?: string): Promise<TrackingHistory> {
    const params = new URLSearchParams();
    if (from) params.set('from', from);
    if (to) params.set('to', to);
    const suffix = params.toString();
    return apiRequest<TrackingHistory>(`/v1/tracking/history${suffix ? `?${suffix}` : ''}`, {
      method: 'GET',
    });
  },
};
