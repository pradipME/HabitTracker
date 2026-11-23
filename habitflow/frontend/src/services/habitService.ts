import type { HabitPage, HabitQuery, HabitRequest, HabitResponse } from '@/types';
import { apiRequest } from './api';

/** Real database-backed habit endpoints. The JWT is injected by apiRequest. */
export const habitService = {
  listHabits(query: HabitQuery = {}): Promise<HabitPage> {
    const params = new URLSearchParams();
    const entries: [string, string | number | undefined][] = [
      ['page', query.page],
      ['size', query.size],
      ['search', query.search?.trim() || undefined],
      ['category', query.category || undefined],
      ['status', query.status && query.status !== 'ALL' ? query.status : undefined],
      ['sortBy', query.sortBy],
      ['direction', query.direction],
    ];
    for (const [key, value] of entries) {
      if (value !== undefined && value !== '') params.set(key, String(value));
    }
    const suffix = params.toString();
    return apiRequest<HabitPage>(`/v1/habits${suffix ? `?${suffix}` : ''}`, { method: 'GET' });
  },

  getHabit(id: string): Promise<HabitResponse> {
    return apiRequest<HabitResponse>(`/v1/habits/${id}`, { method: 'GET' });
  },

  createHabit(payload: HabitRequest): Promise<HabitResponse> {
    return apiRequest<HabitResponse>('/v1/habits', {
      method: 'POST',
      body: JSON.stringify(payload),
    });
  },

  updateHabit(id: string, payload: HabitRequest): Promise<HabitResponse> {
    return apiRequest<HabitResponse>(`/v1/habits/${id}`, {
      method: 'PUT',
      body: JSON.stringify(payload),
    });
  },

  deleteHabit(id: string): Promise<void> {
    return apiRequest<void>(`/v1/habits/${id}`, { method: 'DELETE' });
  },

  archiveHabit(id: string): Promise<HabitResponse> {
    return apiRequest<HabitResponse>(`/v1/habits/${id}/archive`, { method: 'PATCH' });
  },

  restoreHabit(id: string): Promise<HabitResponse> {
    return apiRequest<HabitResponse>(`/v1/habits/${id}/restore`, { method: 'PATCH' });
  },
};
