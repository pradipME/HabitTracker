import type {
  GoalRequest,
  GoalResponse,
  GoalStatus,
  GoalSummary,
} from '@/types';
import { apiRequest } from './api';

/** Real database-backed goals API. Progress is calculated by the backend from HabitLog rows. */
export const goalService = {
  listGoals(status?: GoalStatus | 'ALL'): Promise<GoalResponse[]> {
    const suffix = status && status !== 'ALL' ? `?status=${status}` : '';
    return apiRequest<GoalResponse[]>(`/v1/goals${suffix}`, { method: 'GET' });
  },

  getGoal(id: string): Promise<GoalResponse> {
    return apiRequest<GoalResponse>(`/v1/goals/${id}`, { method: 'GET' });
  },

  getSummary(): Promise<GoalSummary> {
    return apiRequest<GoalSummary>('/v1/goals/summary', { method: 'GET' });
  },

  createGoal(payload: GoalRequest): Promise<GoalResponse> {
    return apiRequest<GoalResponse>('/v1/goals', {
      method: 'POST',
      body: JSON.stringify(payload),
    });
  },

  updateGoal(id: string, payload: GoalRequest): Promise<GoalResponse> {
    return apiRequest<GoalResponse>(`/v1/goals/${id}`, {
      method: 'PUT',
      body: JSON.stringify(payload),
    });
  },

  deleteGoal(id: string): Promise<void> {
    return apiRequest<void>(`/v1/goals/${id}`, { method: 'DELETE' });
  },

  cancelGoal(id: string): Promise<GoalResponse> {
    return apiRequest<GoalResponse>(`/v1/goals/${id}/cancel`, { method: 'PATCH' });
  },
};
