export interface CalendarDay {
  /** The date of the grid cell (may fall in the previous month). */
  date: Date;
  /** Zero-padded day number. */
  label: string;
  isToday: boolean;
}

/** Returns a full calendar month grid (7 columns, Monday first). */
export function monthDays(monthDate: Date): CalendarDay[] {
  const year = monthDate.getFullYear();
  const month = monthDate.getMonth();

  const start = new Date(year, month, 1);
  // Monday = 1..Sunday = 0 → offset of the first Monday in the grid.
  const firstMondayOffset = start.getDay() === 0 ? 6 : start.getDay() - 1;
  const daysInMonth = new Date(year, month + 1, 0).getDate();
  const totalCells = Math.ceil((daysInMonth + firstMondayOffset) / 7) * 7;

  const today = new Date();
  const days: CalendarDay[] = [];
  for (let i = 0; i < totalCells; i++) {
    const date = new Date(year, month, 1 - firstMondayOffset + i);
    days.push({
      date,
      label: String(date.getDate()).padStart(2, '0'),
      isToday:
        date.getFullYear() === today.getFullYear() &&
        date.getMonth() === today.getMonth() &&
        date.getDate() === today.getDate(),
    });
  }
  return days;
}
