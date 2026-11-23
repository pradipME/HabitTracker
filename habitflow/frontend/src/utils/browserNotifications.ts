export type BrowserNotificationPermission = 'unsupported' | 'default' | 'granted' | 'denied';

/**
 * Optional local pop-ups only. HabitFlow's real reminder delivery is server-side and always
 * written to the in-app notification center; no push provider or email sender is configured.
 */
export function browserNotificationSupported(): boolean {
  return typeof window !== 'undefined' && 'Notification' in window;
}

export function browserNotificationPermission(): BrowserNotificationPermission {
  if (!browserNotificationSupported()) return 'unsupported';
  return window.Notification.permission as BrowserNotificationPermission;
}

/** Must be called directly from a user interaction; never request on page load. */
export async function requestBrowserNotifications(): Promise<BrowserNotificationPermission> {
  if (!browserNotificationSupported()) return 'unsupported';
  try {
    return (await window.Notification.requestPermission()) as BrowserNotificationPermission;
  } catch {
    return browserNotificationPermission();
  }
}

export function showBrowserNotification(title: string, body: string): void {
  if (browserNotificationPermission() !== 'granted') return;
  try {
    new window.Notification(title, { body, tag: 'habitflow-notification' });
  } catch {
    // Some browsers require a service worker; in-app notifications remain unaffected.
  }
}
