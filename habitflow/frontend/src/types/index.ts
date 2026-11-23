export interface User {
  name: string;
  email: string;
  plan: string;
  role: string;
}

export interface Habit {
  id: string;
  name: string;
  description?: string;
  targetFrequency: number;
  currentStreak: number;
  totalStreaks: number;
  /** 0–100 */
  completionRate: number;
  status: 'todo' | 'done' | 'missed';
}

export interface HabitStreakPoint {
  day: string; // 'Mon', 'Tue', ...
  value: number;
}

export interface HabitActivityPoint {
  date: string; // ISO date, e.g. '2026-10-26'
  completed: number;
  missed: number;
  streak: number;
}

export interface ActivityFeedItem {
  id: string;
  title: string;
  description: string;
  time: string;
  type: 'completed' | 'missed' | 'achieved';
}

export interface Goal {
  id: string;
  title: string;
  target: number;
  /** 0–100 */
  progress: number;
  unit?: string;
}

export type AchievementIconName =
  | 'flame'
  | 'check-circle'
  | 'award'
  | 'trending-up'
  | 'moon'
  | 'target'
  | 'zap';

/** Kept for legacy presentation data; live pages use the Phase 12 API shapes below. */
export interface Achievement {
  id: string;
  title: string;
  description: string;
  icon: AchievementIconName;
  earned: boolean;
}

/** Phase 12 — predefined achievements and live progress derived from real activity. */
export type AchievementCategory =
  | 'FOUNDATION'
  | 'STREAK'
  | 'MILESTONE'
  | 'GOAL'
  | 'CONSISTENCY';

export type AchievementCriteria =
  | 'TOTAL_COMPLETIONS'
  | 'LONGEST_STREAK'
  | 'COMPLETED_GOALS'
  | 'MAX_COMPLETIONS_IN_DAY'
  | 'ROLLING_CONSISTENCY';

export interface AchievementResponse {
  id: string;
  code: string;
  name: string;
  description: string;
  icon: AchievementIconName;
  category: AchievementCategory;
  xpReward: number;
  criteria: AchievementCriteria;
  criteriaTarget: number;
  criteriaDescription: string;
  sortOrder: number;
  unlocked: boolean;
  unlockedAt: string | null;
  currentProgress: number;
  /** 0–100 */
  progressPercentage: number;
  remaining: number;
}

export interface UnlockedAchievementResponse {
  id: string;
  achievementId: string;
  code: string;
  name: string;
  description: string;
  icon: AchievementIconName;
  category: AchievementCategory;
  xpReward: number;
  unlockedAt: string;
}

export interface AchievementProgressResponse {
  timezone: string;
  totalAchievements: number;
  unlockedAchievements: number;
  inProgressAchievements: number;
  /** 0–100 */
  overallProgressPercentage: number;
  totalXp: number;
  level: number;
  achievements: AchievementResponse[];
  recentUnlocks: UnlockedAchievementResponse[];
}

export interface GamificationProfileResponse {
  userId: string;
  level: number;
  totalXp: number;
  currentLevelXp: number;
  nextLevelXp: number;
  xpToNextLevel: number;
  /** 0–100 */
  progressToNextLevelPercentage: number;
  unlockedAchievements: number;
  totalAchievements: number;
  recentUnlocks: UnlockedAchievementResponse[];
  timezone: string;
}

export interface LeaderboardEntryResponse {
  rank: number;
  userId: string;
  displayName: string;
  avatarUrl: string | null;
  level: number;
  totalXp: number;
  unlockedAchievements: number;
}

export interface LeaderboardResponse {
  entries: LeaderboardEntryResponse[];
  totalParticipants: number;
}

/** Phase 13 — database-backed notifications, reminders and delivery tracking. */
export type NotificationType =
  | 'HABIT_REMINDER'
  | 'GOAL_DEADLINE'
  | 'GOAL_COMPLETED'
  | 'STREAK_WARNING'
  | 'ACHIEVEMENT_UNLOCKED'
  | 'DAILY_SUMMARY'
  | 'WEEKLY_SUMMARY';

export interface NotificationResponse {
  id: string;
  type: NotificationType;
  title: string;
  message: string;
  read: boolean;
  createdAt: string;
  readAt: string | null;
}

export interface UnreadCountResponse {
  count: number;
}

export interface ReminderRequest {
  habitId: string;
  reminderTime: string;
  weekdays: Weekday[];
  enabled: boolean;
  timezone: string;
}

export interface ReminderResponse {
  id: string;
  userId: string;
  habitId: string;
  habitName: string;
  habitStatus: HabitStatus;
  reminderTime: string;
  weekdays: Weekday[];
  enabled: boolean;
  timezone: string;
  createdAt: string;
  updatedAt: string;
}

/** Public account shape returned by the auth API. */
export interface AuthUser {
  id: string;
  fullName: string;
  email: string;
  createdAt: string;
  avatarUrl: string | null;
  timezone: string;
}

export interface UpdateProfileRequest {
  fullName: string;
  email: string;
  timezone: string;
}

export interface ChangePasswordRequest {
  currentPassword: string;
  newPassword: string;
  confirmPassword: string;
}

export interface UserSettings {
  theme: 'dark' | 'light';
  timezone: string;
  notificationsEnabled: boolean;
  emailNotifications: boolean;
  dailyReminder: boolean;
  weeklySummary: boolean;
}

export type UpdateSettingsRequest = UserSettings;

export interface AvatarUploadResponse {
  avatarUrl: string;
}

/** Phase 5 — database-backed habit types. */
export type HabitCategory =
  | 'HEALTH'
  | 'FITNESS'
  | 'LEARNING'
  | 'PRODUCTIVITY'
  | 'MINDFULNESS'
  | 'PERSONAL'
  | 'OTHER';

export type HabitFrequency = 'DAILY' | 'WEEKLY' | 'CUSTOM';
export type HabitStatus = 'ACTIVE' | 'ARCHIVED';
export type Weekday =
  | 'MONDAY'
  | 'TUESDAY'
  | 'WEDNESDAY'
  | 'THURSDAY'
  | 'FRIDAY'
  | 'SATURDAY'
  | 'SUNDAY';
export type HabitIconName =
  | 'heart'
  | 'dumbbell'
  | 'book'
  | 'zap'
  | 'brain'
  | 'user'
  | 'sparkles'
  | 'target'
  | 'sun'
  | 'moon'
  | 'droplet'
  | 'coffee';

/** A built-in value such as HEALTH, or the UUID of a user-defined category. */
export type CategoryValue = HabitCategory | string;

export interface CategoryRequest {
  name: string;
  icon: HabitIconName;
  color: string;
}

export interface CategoryResponse {
  id: string;
  name: string;
  icon: HabitIconName;
  color: string;
  custom: boolean;
  createdAt: string | null;
  updatedAt: string | null;
}

export interface HabitRequest {
  name: string;
  description: string | null;
  category: CategoryValue;
  icon: HabitIconName;
  color: string;
  frequency: HabitFrequency;
  weekdays: Weekday[];
  startDate: string;
  endDate: string | null;
}

export interface HabitResponse extends Omit<HabitRequest, 'category'> {
  id: string;
  category: CategoryValue;
  categoryName: string;
  categoryIcon: HabitIconName;
  categoryColor: string;
  scheduleSummary: string;
  status: HabitStatus;
  createdAt: string;
  updatedAt: string;
}

export interface HabitPage {
  content: HabitResponse[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  first: boolean;
  last: boolean;
}

export interface HabitQuery {
  page?: number;
  size?: number;
  search?: string;
  category?: CategoryValue | '';
  status?: HabitStatus | 'ALL';
  sortBy?: 'name' | 'createdAt' | 'status';
  direction?: 'asc' | 'desc';
}

/** Phase 7 — real database-backed daily tracking. */
export interface HabitLog {
  id: string;
  habitId: string;
  habitName: string;
  habitIcon: HabitIconName;
  habitColor: string;
  categoryName: string;
  completionDate: string;
  completedAt: string;
  createdAt: string;
  updatedAt: string;
}

export interface TrackedHabit {
  habit: HabitResponse;
  completed: boolean;
  log: HabitLog | null;
}

export interface DailyProgress {
  date: string;
  timezone: string;
  totalScheduled: number;
  completed: number;
  pending: number;
  /** completed / scheduled × 100, or 0 when nothing is scheduled */
  percentage: number;
  habits: TrackedHabit[];
  completions: HabitLog[];
}

export interface DailyHistoryEntry {
  date: string;
  totalScheduled: number;
  completed: number;
  pending: number;
  percentage: number;
  completions: HabitLog[];
}

export interface TrackingHistory {
  from: string;
  to: string;
  timezone: string;
  days: DailyHistoryEntry[];
}

/** Phase 8 — streak statistics calculated from real HabitLog records. */
export interface HabitStreak {
  habitId: string;
  habitName: string;
  habitIcon: HabitIconName;
  habitColor: string;
  categoryName: string;
  status: HabitStatus;
  currentStreak: number;
  longestStreak: number;
  totalCompletions: number;
  consistencyPercentage: number;
  lastCompletionDate: string | null;
  bestStreakStartDate: string | null;
  bestStreakEndDate: string | null;
}

export interface StreakSummary {
  totalHabits: number;
  habitsWithActiveStreak: number;
  totalCurrentStreakDays: number;
  longestStreak: number;
  totalCompletions: number;
  averageConsistencyPercentage: number;
  habits: HabitStreak[];
}

/** Phase 10 — analytics calculated from real tracking records. */
export type AnalyticsPeriod = 'DAY' | 'WEEK' | 'MONTH' | 'YEAR';

export interface AnalyticsDateFilter {
  from?: string;
  to?: string;
  period?: AnalyticsPeriod;
}

export interface AnalyticsOverview {
  from: string;
  to: string;
  timezone: string;
  totalScheduledHabits: number;
  totalCompletedHabits: number;
  totalMissedHabits: number;
  overallCompletionPercentage: number;
  averageConsistencyPercentage: number;
  totalCompletionCount: number;
  activeHabits: number;
  archivedHabits: number;
}

export interface AnalyticsTrendPoint {
  label: string;
  periodStart: string;
  periodEnd: string;
  scheduled: number;
  completed: number;
  missed: number;
  completionPercentage: number;
}

export interface AnalyticsTrends {
  from: string;
  to: string;
  timezone: string;
  period: AnalyticsPeriod;
  points: AnalyticsTrendPoint[];
}

export interface HabitPerformance {
  habitId: string;
  habitName: string;
  habitIcon: HabitIconName;
  habitColor: string;
  categoryName: string;
  status: HabitStatus;
  scheduled: number;
  completed: number;
  missed: number;
  completionPercentage: number;
  consistencyPercentage: number;
  currentStreak: number;
  longestStreak: number;
  lastCompletionDate: string | null;
}

export interface AnalyticsHabits {
  from: string;
  to: string;
  timezone: string;
  habits: HabitPerformance[];
  bestPerforming: HabitPerformance[];
  leastConsistent: HabitPerformance[];
}

export interface AnalyticsSummary {
  from: string;
  to: string;
  timezone: string;
  overview: AnalyticsOverview;
  dailyTrend: AnalyticsTrendPoint[];
  weeklyTrend: AnalyticsTrendPoint[];
  monthlyTrend: AnalyticsTrendPoint[];
  bestPerforming: HabitPerformance[];
  leastConsistent: HabitPerformance[];
}

/** Phase 11 — real goals and targets backed by HabitLog-derived progress. */
export type GoalType = 'DAILY' | 'WEEKLY' | 'MONTHLY' | 'CUSTOM';
export type GoalStatus = 'ACTIVE' | 'COMPLETED' | 'FAILED' | 'CANCELLED';
export type GoalStatusFilter = GoalStatus | 'ALL';

export interface GoalLinkedHabit {
  habitId: string;
  habitName: string;
  habitIcon: HabitIconName;
  habitColor: string;
  categoryName: string;
  status: HabitStatus;
}

export interface GoalResponse {
  id: string;
  title: string;
  description: string | null;
  goalType: GoalType;
  targetValue: number;
  currentProgress: number;
  /** 0–100 */
  progressPercentage: number;
  startDate: string;
  deadline: string | null;
  status: GoalStatus;
  overdue: boolean;
  daysRemaining: number | null;
  timezone: string;
  habits: GoalLinkedHabit[];
  createdAt: string;
  updatedAt: string;
}

export interface GoalRequest {
  title: string;
  description: string | null;
  goalType: GoalType;
  targetValue: number;
  startDate: string;
  deadline: string | null;
  habitIds: string[];
}

export interface GoalSummary {
  timezone: string;
  totalGoals: number;
  activeGoals: number;
  completedGoals: number;
  failedGoals: number;
  cancelledGoals: number;
  overallProgressPercentage: number;
  activeGoalsPreview: GoalResponse[];
  upcomingDeadlines: GoalResponse[];
  recentlyCompleted: GoalResponse[];
}

export interface LoginResponse {
  accessToken: string;
  tokenType: string;
  user: AuthUser;
}

export interface RegisterRequest {
  fullName: string;
  email: string;
  password: string;
}

export interface LoginRequest {
  email: string;
  password: string;
}

export interface ApiErrorPayload {
  status?: number;
  message?: string;
  detail?: string;
  path?: string;
  fieldErrors?: Record<string, string>;
}
