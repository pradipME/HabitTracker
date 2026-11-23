import type { HTMLAttributes } from 'react';
import { cn } from '@/utils/cn';

export type BadgeVariant = 'neutral' | 'muted' | 'success' | 'warning' | 'primary' | 'danger';

const VARIANT_STYLES: Record<BadgeVariant, string> = {
  neutral: 'bg-surface text-text-secondary border border-border',
  muted: 'bg-surface text-muted',
  success: 'bg-accent text-bg-elevated',
  warning: 'bg-warning text-white',
  primary: 'bg-primary text-white',
  danger: 'bg-destructive text-white',
};

export interface BadgeProps extends HTMLAttributes<HTMLSpanElement> {
  variant?: BadgeVariant;
}

export function Badge({ variant = 'neutral', className, children, ...props }: BadgeProps) {
  return (
    <span
      className={cn(
        'inline-flex items-center gap-1 rounded-full px-2.5 py-0.5 text-xs font-semibold',
        VARIANT_STYLES[variant],
        className,
      )}
      {...props}
    >
      {children}
    </span>
  );
}
