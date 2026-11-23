import type {
  NotificationResponse,
  ReminderRequest,
  ReminderResponse,
  UnreadCountResponse,
} from '@/types';
import { apiRequest } from './api';

/** Phase 13 — real notification inbox and server-side reminder APIs. */
export const notificationService = {
  listNotifications(limit = 50): Promise<NotificationResponse[]> {
    return apiRequest<NotificationResponse[]>(`/v1/notifications?limit=${limit}`, {
      method: 'GET',
    });
  },

  getUnreadCount(): Promise<UnreadCountResponse> {
    return apiRequest<UnreadCountResponse>('/v1/notifications/unread-count', { method: 'GET' });
  },

  markRead(id: string): Promise<NotificationResponse> {
    return apiRequest<NotificationResponse>(`/v1/notifications/${id}/read`, { method: 'PATCH' });
  },

  markAllRead(): Promise<number> {
    return apiRequest<number>('/v1/notifications/read-all', { method: 'PATCH' });
  },

  deleteNotification(id: string): Promise<void> {
    return apiRequest<void>(`/v1/notifications/${id}`, { method: 'DELETE' });
  },
};

export const reminderService = {
  listReminders(): Promise<ReminderResponse[]> {
    return apiRequest<ReminderResponse[]>('/v1/reminders', { method: 'GET' });
  },

  createReminder(payload: ReminderRequest): Promise<ReminderResponse> {
    return apiRequest<ReminderResponse>('/v1/reminders', {
      method: 'POST',
      body: JSON.stringify(payload),
    });
  },

  updateReminder(id: string, payload: ReminderRequest): Promise<ReminderResponse> {
    return apiRequest<ReminderResponse>(`/v1/reminders/${id}`, {
      method: 'PUT',
      body: JSON.stringify(payload),
    });
  },

  deleteReminder(id: string): Promise<void> {
    return apiRequest<void>(`/v1/reminders/${id}`, { method: 'DELETE' });
  },

  toggleReminder(id: string, enabled: boolean): Promise<ReminderResponse> {
    return apiRequest<ReminderResponse>(`/v1/reminders/${id}/toggle?enabled=${enabled}`, {
      method: 'PATCH',
    });
  },
};
