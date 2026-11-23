import { WEEKDAYS } from '@/data/habitOptions';
import type { HabitFrequency, Weekday } from '@/types';

/** Mirrors the backend ScheduleSummary util so previews and stored habits read the same. */
export function describeSchedule(
  frequency: HabitFrequency,
  weekdays: Weekday[],
  endDate: string | null = null,
): string {
  let summary: string;
  if (frequency === 'DAILY') {
    summary = 'Every day';
  } else {
    const prefix = frequency === 'WEEKLY' ? 'Weekly on ' : 'Custom days: ';
    const days = WEEKDAYS.filter((day) => weekdays.includes(day.value)).map((day) => day.short);
    summary = days.length > 0 ? `${prefix}${days.join(', ')}` : `${prefix}no days selected`;
  }
  if (endDate) {
    summary += ` · until ${formatHabitDate(endDate)}`;
  }
  return summary;
}

/** Shared client-side rules; the backend applies the same constraints. */
export function validateSchedule(values: {
  frequency: HabitFrequency;
  weekdays: Weekday[];
  startDate: string;
  endDate: string;
}): string | null {
  if (!values.startDate) {
    return 'Start date is required.';
  }
  if (values.frequency !== 'DAILY' && values.weekdays.length === 0) {
    return 'Choose at least one weekday for weekly and custom habits.';
  }
  if (values.endDate && values.endDate < values.startDate) {
    return 'End date must be on or after the start date.';
  }
  return null;
}

export function formatHabitDate(value: string | null): string {
  if (!value) return 'No end date';
  const date = new Date(`${value}T00:00:00`);
  if (Number.isNaN(date.getTime())) return value;
  return new Intl.DateTimeFormat('en-GB', {
    day: 'numeric',
    month: 'short',
    year: 'numeric',
  }).format(date);
}

export function toDateInputValue(date: Date = new Date()): string {
  const local = new Date(date.getTime() - date.getTimezoneOffset() * 60_000);
  return local.toISOString().slice(0, 10);
}

/**
 * Completion timestamps are wall-clock values in the user's timezone (no offset).
 * Parsing them as UTC and formatting in UTC preserves that local time.
 */
export function formatCompletionTimestamp(value: string): string {
  const parsed = new Date(`${value}Z`);
  if (Number.isNaN(parsed.getTime())) return value;
  return new Intl.DateTimeFormat('en-GB', {
    day: 'numeric',
    month: 'short',
    hour: '2-digit',
    minute: '2-digit',
    hourCycle: 'h23',
    timeZone: 'UTC',
  }).format(parsed);
}
