import { useId, type ReactNode, type SelectHTMLAttributes } from 'react';
import { cn } from '@/utils/cn';

export interface SelectProps extends SelectHTMLAttributes<HTMLSelectElement> {
  label?: string;
  error?: string;
  help?: string;
  children: ReactNode;
}

export function Select({ label, error, help, className, id, children, ...props }: SelectProps) {
  const generatedId = useId();
  const selectId = id ?? generatedId;
  const messageId = `${generatedId}-message`;
  const describedBy = [props['aria-describedby'], error || help ? messageId : undefined]
    .filter(Boolean)
    .join(' ') || undefined;

  return (
    <div className="flex flex-col gap-1.5">
      {label && (
        <label htmlFor={selectId} className="text-sm font-medium text-text-secondary">
          {label}
        </label>
      )}
      <select
        {...props}
        id={selectId}
        className={cn(
          'w-full rounded-lg border border-border bg-card px-3 py-2.5 text-sm text-text transition-colors focus:border-primary focus:outline-none focus:ring-2 focus:ring-ring',
          className,
        )}
        aria-invalid={error ? true : props['aria-invalid']}
        aria-describedby={describedBy}
      >
        {children}
      </select>
      {error ? (
        <p id={messageId} role="alert" className="text-xs font-medium text-destructive">
          {error}
        </p>
      ) : help ? (
        <p id={messageId} className="text-xs text-muted">
          {help}
        </p>
      ) : null}
    </div>
  );
}
