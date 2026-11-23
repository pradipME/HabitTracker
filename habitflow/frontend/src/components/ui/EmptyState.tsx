import type { ComponentType, ReactNode } from 'react';
import { Button } from './Button';
import { cn } from '@/utils/cn';

export interface EmptyStateProps {
  icon: ComponentType<any>;
  title: string;
  description?: ReactNode;
  action?: {
    label: string;
    onClick: () => void;
    variant?: 'primary' | 'secondary';
  };
  className?: string;
}

export function EmptyState({ icon: Icon, title, description, action, className }: EmptyStateProps) {
  return (
    <div
      className={cn(
        'flex flex-col items-center gap-4 rounded-2xl border border-dashed border-border bg-surface p-10 text-center',
        className,
      )}
    >
      <Icon className="h-12 w-12 text-muted" />
      <div className="space-y-1">
        <h3 className="text-lg font-semibold text-text">{title}</h3>
        {description && (
          <p className="max-w-sm text-sm text-text-secondary">{description}</p>
        )}
      </div>
      {action && (
        <Button variant={action.variant ?? 'secondary'} onClick={action.onClick}>
          {action.label}
        </Button>
      )}
    </div>
  );
}
