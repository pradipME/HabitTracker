const OFFSET_SUFFIX = /(?:Z|[+-]\d{2}:?\d{2})$/i;

/** Human-readable current date, optionally rendered in the account timezone. */
export function formatToday(timeZone?: string): string {
  const now = new Date();
  try {
    return new Intl.DateTimeFormat('en-US', {
      weekday: 'long',
      month: 'long',
      day: 'numeric',
      year: 'numeric',
      ...(timeZone ? { timeZone } : {}),
    }).format(now);
  } catch {
    return now.toLocaleDateString('en-US', {
      weekday: 'long',
      month: 'long',
      day: 'numeric',
      year: 'numeric',
    });
  }
}

export function formatMonthYear(date: Date): string {
  return date.toLocaleDateString('en-US', { month: 'long', year: 'numeric' });
}

export function weekdayNames(): string[] {
  return ['Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat', 'Sun'];
}

/**
 * Backend timestamps are UTC wall-clock values serialized without an offset. Treat those as
 * instants in UTC, then render them in the account timezone. Values that already carry an
 * offset are parsed normally.
 */
export function parseServerTimestamp(value: string): Date | null {
  if (!value) return null;
  const parsed = new Date(OFFSET_SUFFIX.test(value) ? value : `${value}Z`);
  return Number.isNaN(parsed.getTime()) ? null : parsed;
}

export function formatTimestamp(
  value: string | null | undefined,
  timeZone: string,
  options: Intl.DateTimeFormatOptions,
): string {
  if (!value) return '';
  const parsed = parseServerTimestamp(value);
  if (!parsed) return '';
  try {
    return new Intl.DateTimeFormat('en-GB', { ...options, timeZone }).format(parsed);
  } catch {
    return new Intl.DateTimeFormat('en-GB', options).format(parsed);
  }
}

/** YYYY-MM-DD key for "now" in an IANA timezone, suitable for date inputs and API dates. */
export function dateKeyInTimeZone(timeZone: string, date: Date = new Date()): string {
  try {
    const parts = new Intl.DateTimeFormat('en-US', {
      timeZone,
      year: 'numeric',
      month: '2-digit',
      day: '2-digit',
    }).formatToParts(date);
    const part = (type: Intl.DateTimeFormatPartTypes): string =>
      parts.find((item) => item.type === type)?.value ?? '';
    return `${part('year')}-${part('month')}-${part('day')}`;
  } catch {
    const local = new Date(date.getTime() - date.getTimezoneOffset() * 60_000);
    return local.toISOString().slice(0, 10);
  }
}
