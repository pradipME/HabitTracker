import { cn } from '@/utils/cn';

export interface ProgressBarProps {
  value: number;
  max?: number;
  size?: 'sm' | 'md' | 'lg';
  showLabel?: boolean;
  label?: string;
  className?: string;
  /** Optional override for the filled bar colour (used by password strength). */
  barClassName?: string;
}

export function ProgressBar({
  value,
  max = 100,
  size = 'md',
  showLabel = true,
  label,
  className,
  barClassName,
}: ProgressBarProps) {
  const safeValue = Math.max(0, Math.min(max, value));
  const pct = max > 0 ? Math.round((safeValue / max) * 100) : 0;
  const heightClass = size === 'sm' ? 'h-1.5' : size === 'lg' ? 'h-3' : 'h-2';

  const text = label ?? `${pct}%`;

  return (
    <div
      role="progressbar"
      aria-valuenow={safeValue}
      aria-valuemin={0}
      aria-valuemax={max}
      aria-valuetext={text}
      className={cn(
        'flex w-full items-center gap-3 rounded-full bg-surface',
        heightClass,
        className,
      )}
    >
      <div
        className={cn('h-full rounded-full bg-accent transition', heightClass, barClassName)}
        style={{ width: `${pct}%` }}
      />
      {showLabel && text && (
        <span className="shrink-0 text-xs font-medium text-text-secondary">{text}</span>
      )}
    </div>
  );
}
