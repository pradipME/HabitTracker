import { Loader2 } from 'lucide-react';

export interface LoadingStateProps {
  message?: string;
}

export function LoadingState({ message = 'Loading...' }: LoadingStateProps) {
  return (
    <div className="flex flex-col items-center justify-center gap-3 rounded-xl border border-border bg-card p-10 text-center">
      <Loader2 className="h-8 w-8 animate-spin text-muted" />
      <p className="text-sm text-text-secondary">{message}</p>
    </div>
  );
}
