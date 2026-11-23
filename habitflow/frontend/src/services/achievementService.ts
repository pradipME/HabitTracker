import type {
  AchievementProgressResponse,
  AchievementResponse,
  GamificationProfileResponse,
  LeaderboardResponse,
  UnlockedAchievementResponse,
} from '@/types';
import { apiRequest } from './api';

/** Phase 12 — real achievement, XP, and leaderboard APIs. All progress is calculated server-side. */
export const achievementService = {
  listAchievements(): Promise<AchievementResponse[]> {
    return apiRequest<AchievementResponse[]>('/v1/achievements', { method: 'GET' });
  },

  getUnlocked(): Promise<UnlockedAchievementResponse[]> {
    return apiRequest<UnlockedAchievementResponse[]>('/v1/achievements/unlocked', {
      method: 'GET',
    });
  },

  getProgress(): Promise<AchievementProgressResponse> {
    return apiRequest<AchievementProgressResponse>('/v1/achievements/progress', {
      method: 'GET',
    });
  },

  getProfile(): Promise<GamificationProfileResponse> {
    return apiRequest<GamificationProfileResponse>('/v1/gamification/profile', {
      method: 'GET',
    });
  },

  getLeaderboard(limit = 10): Promise<LeaderboardResponse> {
    return apiRequest<LeaderboardResponse>(`/v1/gamification/leaderboard?limit=${limit}`, {
      method: 'GET',
    });
  },
};
