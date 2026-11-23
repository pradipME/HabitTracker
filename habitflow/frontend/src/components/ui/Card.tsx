import type { HTMLAttributes } from 'react';
import { cn } from '@/utils/cn';

export interface CardProps extends HTMLAttributes<HTMLDivElement> {
  interactive?: boolean;
}

export function Card({ className, interactive = false, ...props }: CardProps) {
  return (
    <div
      className={cn(
        'rounded-xl bg-card p-5 shadow-sm transition-shadow',
        interactive && 'cursor-pointer hover:shadow-lg',
        className,
      )}
      {...props}
    />
  );
}
