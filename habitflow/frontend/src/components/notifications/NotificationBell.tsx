import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Award, Bell, CheckCircle2, Clock3, Inbox, Target, TrendingUp, Zap } from 'lucide-react';
import { useEffect, useRef, useState } from 'react';
import type { ComponentType } from 'react';
import { useNavigate } from 'react-router-dom';
import { Badge } from '@/components/ui/Badge';
import { Button } from '@/components/ui/Button';
import { useAuth } from '@/context/AuthContext';
import { notificationService } from '@/services/notificationService';
import type { NotificationResponse, NotificationType } from '@/types';
import { cn } from '@/utils/cn';
import { formatTimestamp } from '@/utils/date';
import { describeApiError } from '@/utils/errors';

const TYPE_ICONS: Record<NotificationType, ComponentType<any>> = {
  HABIT_REMINDER: Clock3,
  GOAL_DEADLINE: Target,
  GOAL_COMPLETED: CheckCircle2,
  STREAK_WARNING: Zap,
  ACHIEVEMENT_UNLOCKED: Award,
  DAILY_SUMMARY: TrendingUp,
  WEEKLY_SUMMARY: TrendingUp,
};

function formatTime(value: string, timeZone: string): string {
  return formatTimestamp(value, timeZone, {
    month: 'short',
    day: 'numeric',
    hour: 'numeric',
    minute: '2-digit',
    timeZoneName: 'short',
  });
}

/** Header bell backed by the real unread-count and notification APIs. */
export default function NotificationBell() {
  const navigate = useNavigate();
  const { user } = useAuth();
  const timezone = user?.timezone ?? 'UTC';
  const [open, setOpen] = useState(false);
  const containerRef = useRef<HTMLDivElement>(null);
  const queryClient = useQueryClient();

  const unreadQuery = useQuery({
    queryKey: ['notifications', 'unread-count'],
    queryFn: notificationService.getUnreadCount,
    refetchInterval: 60_000,
  });
  const listQuery = useQuery({
    queryKey: ['notifications', 'list', 'bell'],
    queryFn: () => notificationService.listNotifications(5),
    enabled: open,
  });

  const invalidate = () => {
    void queryClient.invalidateQueries({ queryKey: ['notifications'] });
  };

  const markRead = useMutation({
    mutationFn: (notification: NotificationResponse) => notificationService.markRead(notification.id),
    onSuccess: invalidate,
  });

  useEffect(() => {
    if (!open) return undefined;
    const onPointerDown = (event: MouseEvent) => {
      if (containerRef.current && !containerRef.current.contains(event.target as Node)) {
        setOpen(false);
      }
    };
    const onKeyDown = (event: KeyboardEvent) => {
      if (event.key === 'Escape') setOpen(false);
    };
    document.addEventListener('mousedown', onPointerDown);
    document.addEventListener('keydown', onKeyDown);
    return () => {
      document.removeEventListener('mousedown', onPointerDown);
      document.removeEventListener('keydown', onKeyDown);
    };
  }, [open]);

  const unread = unreadQuery.data?.count ?? 0;
  const items = listQuery.data ?? [];

  return (
    <div ref={containerRef} className="relative">
      <button
        type="button"
        aria-label={unread > 0 ? `Notifications, ${unread} unread` : 'Notifications'}
        aria-expanded={open}
        onClick={() => setOpen((previous) => !previous)}
        className="relative flex h-9 w-9 items-center justify-center rounded-lg p-0 text-text-secondary transition-colors hover:bg-card-hover hover:text-text"
      >
        <Bell size={20} />
        {unread > 0 && (
          <span className="absolute -right-0.5 -top-0.5 flex h-4 min-w-4 items-center justify-center rounded-full bg-destructive px-1 text-[10px] font-bold text-white">
            {unread > 99 ? '99+' : unread}
          </span>
        )}
      </button>

      {open && (
        <div className="absolute right-0 top-full z-50 mt-2 w-[min(22rem,calc(100vw-2rem))] rounded-xl border border-border bg-card p-3 shadow-lg">
          <div className="flex items-center justify-between gap-2">
            <p className="text-sm font-semibold text-text">Notifications</p>
            <Badge variant={unread > 0 ? 'warning' : 'muted'}>{unread} unread</Badge>
          </div>

          {listQuery.isLoading ? (
            <p className="py-6 text-center text-xs text-muted">Loading…</p>
          ) : listQuery.isError ? (
            <p role="alert" className="py-4 text-center text-xs text-destructive">
              {describeApiError(listQuery.error, 'Unable to load notifications.').message}
            </p>
          ) : items.length === 0 ? (
            <div className="py-6 text-center">
              <Inbox className="mx-auto h-8 w-8 text-muted" />
              <p className="mt-2 text-xs text-text-secondary">You are all caught up.</p>
            </div>
          ) : (
            <ul className="mt-3 max-h-80 space-y-1 overflow-y-auto">
              {items.map((item) => {
                const Icon = TYPE_ICONS[item.type] ?? Bell;
                return (
                  <li
                    key={item.id}
                    className={cn(
                      'flex gap-2 rounded-lg p-2',
                      item.read ? 'bg-transparent' : 'bg-surface/70',
                    )}
                  >
                    <Icon size={15} className="mt-0.5 shrink-0 text-primary" />
                    <div className="min-w-0 flex-1">
                      <p className="truncate text-xs font-semibold text-text">{item.title}</p>
                      <p className="line-clamp-2 text-xs text-text-secondary">{item.message}</p>
                      <p className="mt-0.5 text-[10px] text-muted">
                        {formatTime(item.createdAt, timezone)}
                      </p>
                    </div>
                    {!item.read && (
                      <button
                        type="button"
                        aria-label={`Mark ${item.title} as read`}
                        title="Mark as read"
                        disabled={markRead.isPending}
                        onClick={() => markRead.mutate(item)}
                        className="shrink-0 rounded-md p-1 text-text-secondary transition-colors hover:bg-card-hover hover:text-accent"
                      >
                        <CheckCircle2 size={14} />
                      </button>
                    )}
                  </li>
                );
              })}
            </ul>
          )}

          <div className="mt-3 border-t border-border pt-3">
            <Button
              variant="secondary"
              size="sm"
              className="w-full"
              onClick={() => {
                setOpen(false);
                navigate('/notifications');
              }}
            >
              Open notification center
            </Button>
          </div>
        </div>
      )}
    </div>
  );
}
