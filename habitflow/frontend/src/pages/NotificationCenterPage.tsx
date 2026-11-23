import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  Award,
  BellRing,
  CheckCircle2,
  Clock3,
  Inbox,
  Monitor,
  RotateCcw,
  Settings2,
  ShieldCheck,
  Target,
  Trash2,
  TrendingUp,
  Zap,
} from 'lucide-react';
import { useEffect, useRef, useState } from 'react';
import type { ComponentType } from 'react';
import { Badge } from '@/components/ui/Badge';
import { Button } from '@/components/ui/Button';
import { Card } from '@/components/ui/Card';
import { EmptyState } from '@/components/ui/EmptyState';
import { Skeleton } from '@/components/ui/Skeleton';
import { useAuth } from '@/context/AuthContext';
import { useToast } from '@/context/ToastContext';
import { notificationService } from '@/services/notificationService';
import type { NotificationResponse, NotificationType } from '@/types';
import { cn } from '@/utils/cn';
import { formatTimestamp } from '@/utils/date';
import {
  browserNotificationPermission,
  browserNotificationSupported,
  requestBrowserNotifications,
  showBrowserNotification,
  type BrowserNotificationPermission,
} from '@/utils/browserNotifications';
import { describeApiError } from '@/utils/errors';

const TYPE_META: Record<NotificationType, { label: string; icon: ComponentType<any> }> = {
  HABIT_REMINDER: { label: 'Habit reminder', icon: Clock3 },
  GOAL_DEADLINE: { label: 'Goal deadline', icon: Target },
  GOAL_COMPLETED: { label: 'Goal completed', icon: CheckCircle2 },
  STREAK_WARNING: { label: 'Streak warning', icon: Zap },
  ACHIEVEMENT_UNLOCKED: { label: 'Achievement', icon: Award },
  DAILY_SUMMARY: { label: 'Daily summary', icon: TrendingUp },
  WEEKLY_SUMMARY: { label: 'Weekly summary', icon: TrendingUp },
};

function formatTime(value: string, timeZone: string): string {
  return formatTimestamp(value, timeZone, {
    year: 'numeric',
    month: 'short',
    day: 'numeric',
    hour: 'numeric',
    minute: '2-digit',
    timeZoneName: 'short',
  });
}

const PERMISSION_TEXT: Record<BrowserNotificationPermission, string> = {
  unsupported: 'This browser does not support local notifications.',
  default: 'Not enabled yet.',
  granted: 'Enabled for local pop-ups.',
  denied: 'Blocked in browser settings.',
};

export default function NotificationCenterPage() {
  const queryClient = useQueryClient();
  const { user } = useAuth();
  const timezone = user?.timezone ?? 'UTC';
  const { showToast } = useToast();
  const [filter, setFilter] = useState<'ALL' | 'UNREAD'>('ALL');
  const [permission, setPermission] = useState<BrowserNotificationPermission>(() =>
    browserNotificationPermission(),
  );
  const seenIds = useRef<Set<string> | null>(null);

  const listQuery = useQuery({
    queryKey: ['notifications', 'list', 'center'],
    queryFn: () => notificationService.listNotifications(200),
    refetchInterval: 60_000,
  });
  const unreadQuery = useQuery({
    queryKey: ['notifications', 'unread-count'],
    queryFn: notificationService.getUnreadCount,
  });

  const invalidate = () => {
    void queryClient.invalidateQueries({ queryKey: ['notifications'] });
  };

  const markRead = useMutation({
    mutationFn: (notification: NotificationResponse) => notificationService.markRead(notification.id),
    onSuccess: invalidate,
    onError: (cause: unknown) =>
      showToast(describeApiError(cause, 'Unable to update this notification.').message, 'error'),
  });
  const markAll = useMutation({
    mutationFn: notificationService.markAllRead,
    onSuccess: (updated) => {
      invalidate();
      showToast(`${updated} notification${updated === 1 ? '' : 's'} marked as read.`, 'success');
    },
    onError: (cause: unknown) =>
      showToast(describeApiError(cause, 'Unable to update notifications.').message, 'error'),
  });
  const remove = useMutation({
    mutationFn: (notification: NotificationResponse) =>
      notificationService.deleteNotification(notification.id),
    onSuccess: () => {
      invalidate();
      showToast('Notification deleted.', 'success');
    },
    onError: (cause: unknown) =>
      showToast(describeApiError(cause, 'Unable to delete this notification.').message, 'error'),
  });

  // Optional local pop-ups only for notifications that arrive after the first page load.
  useEffect(() => {
    const items = listQuery.data;
    if (!items) return;
    const ids = new Set(items.map((item) => item.id));
    if (seenIds.current === null) {
      seenIds.current = ids;
      return;
    }
    const fresh = items.filter((item) => !seenIds.current?.has(item.id)).slice(0, 3);
    seenIds.current = ids;
    fresh.forEach((item) => showBrowserNotification(item.title, item.message));
  }, [listQuery.data]);

  const enableBrowser = async () => {
    const next = await requestBrowserNotifications();
    setPermission(next);
    if (next === 'granted') {
      showToast('Browser alerts enabled for new in-app notifications.', 'success');
    } else if (next === 'denied') {
      showToast('Browser alerts are blocked. In-app notifications still work.', 'info');
    }
  };

  if (listQuery.isLoading || unreadQuery.isLoading) {
    return (
      <div className="space-y-5 fade-in-up">
        <Skeleton className="h-28 w-full rounded-xl" />
        <Skeleton className="h-96 w-full rounded-xl" />
      </div>
    );
  }

  if (listQuery.isError || !listQuery.data || !unreadQuery.data) {
    return (
      <Card className="flex flex-wrap items-center justify-between gap-3 fade-in-up">
        <p role="alert" className="text-sm font-medium text-destructive">
          {describeApiError(listQuery.error ?? unreadQuery.error, 'Unable to load notifications.').message}
        </p>
        <Button
          variant="secondary"
          onClick={() => {
            void listQuery.refetch();
            void unreadQuery.refetch();
          }}
        >
          Retry
        </Button>
      </Card>
    );
  }

  const notifications = listQuery.data;
  const unread = unreadQuery.data.count;
  const visible = filter === 'UNREAD' ? notifications.filter((item) => !item.read) : notifications;

  return (
    <div className="space-y-6 fade-in-up">
      <Card>
        <div className="flex flex-wrap items-start justify-between gap-4">
          <div>
            <div className="flex flex-wrap items-center gap-2">
              <Badge variant="primary">
                <BellRing size={12} /> Notification center
              </Badge>
              <Badge variant={unread > 0 ? 'warning' : 'muted'}>{unread} unread</Badge>
            </div>
            <h1 className="mt-3 text-3xl font-bold text-text">Notifications</h1>
            <p className="mt-1 text-sm text-text-secondary">
              Real reminders and updates generated by the server from your habits and goals.
            </p>
          </div>
          <div className="flex flex-wrap gap-2">
            <Button href="/reminders" variant="secondary" icon={Clock3}>
              Manage reminders
            </Button>
            <Button href="/settings" variant="secondary" icon={Settings2}>
              Preferences
            </Button>
          </div>
        </div>
      </Card>

      <Card>
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div className="flex gap-2">
            <Button
              size="sm"
              variant={filter === 'ALL' ? 'primary' : 'secondary'}
              onClick={() => setFilter('ALL')}
            >
              All ({notifications.length})
            </Button>
            <Button
              size="sm"
              variant={filter === 'UNREAD' ? 'primary' : 'secondary'}
              onClick={() => setFilter('UNREAD')}
            >
              Unread ({unread})
            </Button>
          </div>
          <Button
            size="sm"
            variant="ghost"
            icon={RotateCcw}
            loading={listQuery.isFetching}
            onClick={() => {
              void listQuery.refetch();
              void unreadQuery.refetch();
            }}
          >
            Refresh
          </Button>
          <Button
            size="sm"
            variant="secondary"
            icon={CheckCircle2}
            disabled={unread === 0 || markAll.isPending}
            loading={markAll.isPending}
            onClick={() => markAll.mutate()}
          >
            Mark all as read
          </Button>
        </div>

        <div className="mt-5">
          {visible.length === 0 ? (
            <EmptyState
              icon={Inbox}
              title={filter === 'UNREAD' ? 'No unread notifications' : 'No notifications yet'}
              description="Complete a habit or create a reminder and server-side updates will appear here."
            />
          ) : (
            <ul className="space-y-2">
              {visible.map((item) => {
                const meta = TYPE_META[item.type] ?? { label: 'Update', icon: BellRing };
                const Icon = meta.icon;
                return (
                  <li
                    key={item.id}
                    className={cn(
                      'flex flex-wrap items-start gap-3 rounded-xl border p-3',
                      item.read ? 'border-border bg-transparent' : 'border-primary/40 bg-surface/70',
                    )}
                  >
                    <div className="rounded-lg bg-primary/10 p-2 text-primary">
                      <Icon size={17} />
                    </div>
                    <div className="min-w-0 flex-1">
                      <div className="flex flex-wrap items-center gap-2">
                        <p className="text-sm font-semibold text-text">{item.title}</p>
                        <Badge variant="muted">{meta.label}</Badge>
                        {!item.read && <Badge variant="warning">New</Badge>}
                      </div>
                      <p className="mt-1 text-sm text-text-secondary">{item.message}</p>
                      <p className="mt-1 text-xs text-muted">
                        {formatTime(item.createdAt, timezone)}
                        {item.readAt ? ` · Read ${formatTime(item.readAt, timezone)}` : ''}
                      </p>
                    </div>
                    <div className="flex gap-1">
                      {!item.read && (
                        <Button
                          size="sm"
                          variant="ghost"
                          icon={CheckCircle2}
                          aria-label={`Mark ${item.title} as read`}
                          disabled={markRead.isPending}
                          onClick={() => markRead.mutate(item)}
                        >
                          Read
                        </Button>
                      )}
                      <Button
                        size="sm"
                        variant="ghost"
                        icon={Trash2}
                        aria-label={`Delete ${item.title}`}
                        disabled={remove.isPending}
                        onClick={() => remove.mutate(item)}
                      >
                        Delete
                      </Button>
                    </div>
                  </li>
                );
              })}
            </ul>
          )}
        </div>
      </Card>

      <Card>
        <div className="flex flex-wrap items-start justify-between gap-4">
          <div>
            <h2 className="text-lg font-semibold text-text">Optional browser alerts</h2>
            <p className="mt-1 max-w-2xl text-sm text-text-secondary">
              These are local pop-ups from your browser, enabled only after you click the button.
              They never replace the in-app inbox. HabitFlow does not configure push notifications or
              email delivery, so all server-side reminders are delivered to this notification center.
            </p>
          </div>
          <div className="flex flex-wrap items-center gap-2">
            <Badge variant={permission === 'granted' ? 'success' : permission === 'denied' ? 'danger' : 'neutral'}>
              <Monitor size={12} /> {PERMISSION_TEXT[permission]}
            </Badge>
            <Button
              size="sm"
              variant="secondary"
              disabled={!browserNotificationSupported() || permission === 'granted' || permission === 'denied'}
              onClick={() => void enableBrowser()}
            >
              {permission === 'granted' ? 'Browser alerts on' : 'Enable browser alerts'}
            </Button>
          </div>
        </div>
        <p className="mt-4 flex items-center gap-2 text-xs text-muted">
          <ShieldCheck size={14} /> Denied or unsupported browsers remain fully functional in-app.
        </p>
      </Card>
    </div>
  );
}
