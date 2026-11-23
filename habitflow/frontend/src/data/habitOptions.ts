import type {
  CategoryResponse,
  HabitCategory,
  HabitFrequency,
  HabitIconName,
  HabitStatus,
  Weekday,
} from '@/types';

export interface Option<T extends string> {
  value: T;
  label: string;
}

export const HABIT_CATEGORIES: Option<HabitCategory>[] = [
  { value: 'HEALTH', label: 'Health' },
  { value: 'FITNESS', label: 'Fitness' },
  { value: 'LEARNING', label: 'Learning' },
  { value: 'PRODUCTIVITY', label: 'Productivity' },
  { value: 'MINDFULNESS', label: 'Mindfulness' },
  { value: 'PERSONAL', label: 'Personal' },
  { value: 'OTHER', label: 'Other' },
];

export const HABIT_FREQUENCIES: Option<HabitFrequency>[] = [
  { value: 'DAILY', label: 'Daily' },
  { value: 'WEEKLY', label: 'Weekly' },
  { value: 'CUSTOM', label: 'Custom days' },
];

export const HABIT_STATUSES: Option<HabitStatus>[] = [
  { value: 'ACTIVE', label: 'Active' },
  { value: 'ARCHIVED', label: 'Archived' },
];

export const HABIT_ICONS: Option<HabitIconName>[] = [
  { value: 'heart', label: 'Heart' },
  { value: 'dumbbell', label: 'Dumbbell' },
  { value: 'book', label: 'Book' },
  { value: 'zap', label: 'Energy' },
  { value: 'brain', label: 'Brain' },
  { value: 'user', label: 'Person' },
  { value: 'sparkles', label: 'Sparkles' },
  { value: 'target', label: 'Target' },
  { value: 'sun', label: 'Sun' },
  { value: 'moon', label: 'Moon' },
  { value: 'droplet', label: 'Water' },
  { value: 'coffee', label: 'Coffee' },
];

export const HABIT_COLORS: Option<string>[] = [
  { value: '#6C5CE7', label: 'Violet' },
  { value: '#2D9D78', label: 'Emerald' },
  { value: '#D97706', label: 'Amber' },
  { value: '#DC3545', label: 'Red' },
  { value: '#0EA5E9', label: 'Sky' },
  { value: '#EC4899', label: 'Pink' },
  { value: '#14B8A6', label: 'Teal' },
  { value: '#F59E0B', label: 'Gold' },
];

export interface WeekdayOption {
  value: Weekday;
  short: string;
  label: string;
}

export const WEEKDAYS: WeekdayOption[] = [
  { value: 'MONDAY', short: 'Mon', label: 'Monday' },
  { value: 'TUESDAY', short: 'Tue', label: 'Tuesday' },
  { value: 'WEDNESDAY', short: 'Wed', label: 'Wednesday' },
  { value: 'THURSDAY', short: 'Thu', label: 'Thursday' },
  { value: 'FRIDAY', short: 'Fri', label: 'Friday' },
  { value: 'SATURDAY', short: 'Sat', label: 'Saturday' },
  { value: 'SUNDAY', short: 'Sun', label: 'Sunday' },
];

/** Maps API categories (built-in + custom) to select options. */
export function categoryOptions(categories: CategoryResponse[]): Option<string>[] {
  return categories.map((category) => ({ value: category.id, label: category.name }));
}

export function categoryLabel(value: string): string {
  return HABIT_CATEGORIES.find((category) => category.value === value)?.label ?? value;
}

export function iconLabel(value: HabitIconName): string {
  return HABIT_ICONS.find((icon) => icon.value === value)?.label ?? value;
}
