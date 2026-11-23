import {
  Area,
  AreaChart,
  Bar,
  BarChart,
  CartesianGrid,
  Cell,
  Legend,
  Line,
  LineChart,
  ReferenceLine,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts';
import type { AnalyticsTrendPoint, HabitPerformance } from '@/types';

const GRID = 'var(--color-border)';
const AXIS = 'var(--color-muted)';
const PRIMARY = 'var(--color-primary)';
const ACCENT = 'var(--color-accent)';
const DESTRUCTIVE = 'var(--color-destructive)';
const SURFACE = 'var(--color-surface)';
const TEXT = 'var(--color-text-secondary)';

interface TooltipItem {
  name?: string | number;
  value?: number | string;
  color?: string;
  dataKey?: string | number;
  payload?: Record<string, unknown>;
}

interface ChartTooltipProps {
  active?: boolean;
  payload?: TooltipItem[];
  label?: string | number;
  suffix?: string;
  showRange?: boolean;
}

/** Styled tooltip shared by all analytics charts. */
function ChartTooltip({ active, payload, label, suffix = '', showRange = false }: ChartTooltipProps) {
  if (!active || !payload || payload.length === 0) return null;
  const range = showRange ? payload[0]?.payload : null;
  const rangeStart = range?.periodStart;
  const rangeEnd = range?.periodEnd;
  const rangeLabel = rangeStart
    ? `${String(rangeStart)}${rangeEnd && rangeEnd !== rangeStart ? ` – ${String(rangeEnd)}` : ''}`
    : null;
  return (
    <div className="rounded-lg border border-border bg-card px-3 py-2 text-xs shadow-lg">
      {label !== undefined && <p className="mb-1 font-semibold text-text">{label}</p>}
      {rangeLabel && <p className="mb-1 text-muted">{rangeLabel}</p>}
      {payload.map((item, index) => (
        <p key={`${String(item.dataKey ?? index)}`} className="flex items-center gap-2 text-text-secondary">
          <span className="h-2 w-2 rounded-full" style={{ background: item.color }} />
          <span>{item.name}</span>
          <span className="ml-auto font-semibold text-text">
            {typeof item.value === 'number' ? Math.round(item.value) : item.value}
            {suffix}
          </span>
        </p>
      ))}
    </div>
  );
}

const axisTick = { fontSize: 11, fill: AXIS };

interface DailyActivityChartProps {
  data: AnalyticsTrendPoint[];
}

/** Completed vs missed scheduled habits per day. */
export function DailyActivityChart({ data }: DailyActivityChartProps) {
  return (
    <div className="h-[300px] w-full" aria-label="Daily completed and missed habits chart" role="img">
      <ResponsiveContainer width="100%" height="100%">
        <LineChart data={data} margin={{ top: 8, right: 12, bottom: 0, left: -12 }}>
          <CartesianGrid stroke={GRID} strokeDasharray="4 6" vertical={false} />
          <XAxis dataKey="label" tick={axisTick} tickLine={false} axisLine={false} minTickGap={16} />
          <YAxis allowDecimals={false} tick={axisTick} tickLine={false} axisLine={false} />
          <Tooltip content={<ChartTooltip />} />
          <Legend wrapperStyle={{ fontSize: 12, color: TEXT }} iconType="circle" />
          <Line
            type="monotone"
            dataKey="completed"
            name="Completed"
            stroke={ACCENT}
            strokeWidth={2.5}
            dot={false}
            activeDot={{ r: 4 }}
          />
          <Line
            type="monotone"
            dataKey="missed"
            name="Missed"
            stroke={DESTRUCTIVE}
            strokeWidth={2}
            strokeDasharray="6 6"
            dot={false}
            activeDot={{ r: 4 }}
          />
        </LineChart>
      </ResponsiveContainer>
    </div>
  );
}

interface WeeklyCompletionChartProps {
  data: AnalyticsTrendPoint[];
}

/** Completion percentage per ISO week with a 100% reference line. */
export function WeeklyCompletionChart({ data }: WeeklyCompletionChartProps) {
  return (
    <div className="h-[300px] w-full" aria-label="Weekly completion percentage chart" role="img">
      <ResponsiveContainer width="100%" height="100%">
        <BarChart data={data} margin={{ top: 8, right: 12, bottom: 0, left: -12 }} barSize={28}>
          <CartesianGrid stroke={GRID} strokeDasharray="4 6" vertical={false} />
          <XAxis dataKey="label" tick={axisTick} tickLine={false} axisLine={false} />
          <YAxis domain={[0, 100]} tick={axisTick} tickLine={false} axisLine={false} unit="%" />
          <Tooltip content={<ChartTooltip suffix="%" showRange />} cursor={{ fill: SURFACE }} />
          <ReferenceLine y={100} stroke={GRID} strokeDasharray="3 3" />
          <Bar dataKey="completionPercentage" name="Completion" fill={PRIMARY} radius={[6, 6, 0, 0]} />
        </BarChart>
      </ResponsiveContainer>
    </div>
  );
}

interface MonthlyProgressChartProps {
  data: AnalyticsTrendPoint[];
}

/** Monthly completion percentage trend. */
export function MonthlyProgressChart({ data }: MonthlyProgressChartProps) {
  return (
    <div className="h-[300px] w-full" aria-label="Monthly completion percentage chart" role="img">
      <ResponsiveContainer width="100%" height="100%">
        <AreaChart data={data} margin={{ top: 8, right: 12, bottom: 0, left: -12 }}>
          <defs>
            <linearGradient id="monthlyProgressFill" x1="0" y1="0" x2="0" y2="1">
              <stop offset="0%" stopColor={ACCENT} stopOpacity={0.45} />
              <stop offset="100%" stopColor={ACCENT} stopOpacity={0.02} />
            </linearGradient>
          </defs>
          <CartesianGrid stroke={GRID} strokeDasharray="4 6" vertical={false} />
          <XAxis dataKey="label" tick={axisTick} tickLine={false} axisLine={false} minTickGap={16} />
          <YAxis domain={[0, 100]} tick={axisTick} tickLine={false} axisLine={false} unit="%" />
          <Tooltip content={<ChartTooltip suffix="%" showRange />} />
          <Area
            type="monotone"
            dataKey="completionPercentage"
            name="Completion"
            stroke={ACCENT}
            strokeWidth={2.5}
            fill="url(#monthlyProgressFill)"
            activeDot={{ r: 5 }}
          />
        </AreaChart>
      </ResponsiveContainer>
    </div>
  );
}

interface HabitPerformanceChartProps {
  habits: HabitPerformance[];
}

/** Horizontal comparison of each habit's completion percentage. */
export function HabitPerformanceChart({ habits }: HabitPerformanceChartProps) {
  const data = habits.map((habit) => ({
    name: habit.habitName.length > 18 ? `${habit.habitName.slice(0, 17)}…` : habit.habitName,
    completion: Math.round(habit.completionPercentage),
    consistency: Math.round(habit.consistencyPercentage),
    color: habit.habitColor,
  }));

  return (
    <div
      className="w-full"
      style={{ height: Math.max(220, data.length * 44) }}
      aria-label="Habit performance comparison chart"
      role="img"
    >
      <ResponsiveContainer width="100%" height="100%">
        <BarChart data={data} layout="vertical" margin={{ top: 4, right: 16, bottom: 4, left: 8 }} barSize={14}>
          <CartesianGrid stroke={GRID} strokeDasharray="4 6" horizontal={false} />
          <XAxis type="number" domain={[0, 100]} tick={axisTick} tickLine={false} axisLine={false} unit="%" />
          <YAxis type="category" dataKey="name" width={130} tick={{ ...axisTick, fontSize: 11 }} tickLine={false} axisLine={false} />
          <Tooltip content={<ChartTooltip suffix="%" />} cursor={{ fill: SURFACE }} />
          <Legend wrapperStyle={{ fontSize: 12, color: TEXT }} iconType="circle" />
          <Bar dataKey="completion" name="Completion" radius={[0, 6, 6, 0]}>
            {data.map((entry, index) => (
              <Cell key={`completion-${index}`} fill={entry.color || PRIMARY} />
            ))}
          </Bar>
          <Bar dataKey="consistency" name="Consistency" fill={PRIMARY} radius={[0, 6, 6, 0]} />
        </BarChart>
      </ResponsiveContainer>
    </div>
  );
}
