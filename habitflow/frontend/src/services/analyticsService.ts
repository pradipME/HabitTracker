import type {
  AnalyticsDateFilter,
  AnalyticsHabits,
  AnalyticsOverview,
  AnalyticsSummary,
  AnalyticsTrends,
} from '@/types';
import { apiRequest } from './api';

function withFilters(filters: AnalyticsDateFilter = {}): string {
  const params = new URLSearchParams();
  if (filters.from) params.set('from', filters.from);
  if (filters.to) params.set('to', filters.to);
  if (filters.period) params.set('period', filters.period);
  const query = params.toString();
  return query ? `?${query}` : '';
}

/** Real analytics calculated by the backend from HabitLog records. */
export const analyticsService = {
  getOverview(filters: AnalyticsDateFilter = {}): Promise<AnalyticsOverview> {
    return apiRequest<AnalyticsOverview>(`/v1/analytics/overview${withFilters(filters)}`, {
      method: 'GET',
    });
  },

  getTrends(filters: AnalyticsDateFilter = {}): Promise<AnalyticsTrends> {
    return apiRequest<AnalyticsTrends>(`/v1/analytics/trends${withFilters(filters)}`, {
      method: 'GET',
    });
  },

  getHabits(filters: AnalyticsDateFilter = {}): Promise<AnalyticsHabits> {
    return apiRequest<AnalyticsHabits>(`/v1/analytics/habits${withFilters(filters)}`, {
      method: 'GET',
    });
  },

  getSummary(filters: AnalyticsDateFilter = {}): Promise<AnalyticsSummary> {
    return apiRequest<AnalyticsSummary>(`/v1/analytics/summary${withFilters(filters)}`, {
      method: 'GET',
    });
  },
};
