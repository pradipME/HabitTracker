import { createContext, useCallback, useContext, useEffect, useState } from 'react';
import type { ReactNode } from 'react';
import { useQueryClient } from '@tanstack/react-query';
import { userService } from '@/services/userService';
import type { UserSettings } from '@/types';
import { invalidateHabitData } from '@/utils/cache';
import { describeApiError } from '@/utils/errors';
import { useAuth } from './AuthContext';

export type ThemeName = UserSettings['theme'];

interface SettingsContextValue {
  settings: UserSettings | null;
  loading: boolean;
  saving: boolean;
  error: string | null;
  reload: () => Promise<void>;
  saveSettings: (updates: Partial<UserSettings>) => Promise<UserSettings>;
  saveTheme: (theme: ThemeName) => Promise<void>;
}

const SettingsContext = createContext<SettingsContextValue | null>(null);

export const DEFAULT_SETTINGS: UserSettings = {
  theme: 'dark',
  timezone: 'UTC',
  notificationsEnabled: true,
  emailNotifications: true,
  dailyReminder: true,
  weeklySummary: false,
};

export function getInitialTheme(): ThemeName {
  try {
    return localStorage.getItem('theme') === 'light' ? 'light' : 'dark';
  } catch {
    return 'dark';
  }
}

/** Applies the theme class and keeps a local cache for fast first paint. */
export function applyTheme(theme: ThemeName): void {
  document.documentElement.classList.toggle('dark', theme === 'dark');
  document.documentElement.dataset.theme = theme;
  try {
    localStorage.setItem('theme', theme);
  } catch {
    // Storage may be unavailable; the database remains the source of truth.
  }
}

export function SettingsProvider({ children }: { children: ReactNode }) {
  const { user, setProfile } = useAuth();
  const queryClient = useQueryClient();
  const [settings, setSettings] = useState<UserSettings | null>(null);
  const [loading, setLoading] = useState(false);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const reload = useCallback(async () => {
    if (!user) {
      setSettings(null);
      return;
    }
    const loaded = await userService.getSettings();
    setSettings(loaded);
    applyTheme(loaded.theme);
  }, [user]);

  useEffect(() => {
    if (!user) {
      setSettings(null);
      setError(null);
      return;
    }

    let active = true;
    setLoading(true);
    setError(null);
    userService
      .getSettings()
      .then((loaded) => {
        if (!active) return;
        setSettings(loaded);
        applyTheme(loaded.theme);
      })
      .catch((cause: unknown) => {
        if (!active) return;
        setError(describeApiError(cause, 'Unable to load your preferences.').message);
        applyTheme(getInitialTheme());
      })
      .finally(() => {
        if (active) setLoading(false);
      });

    return () => {
      active = false;
    };
  }, [user?.id]);

  const saveSettings = useCallback(
    async (updates: Partial<UserSettings>): Promise<UserSettings> => {
      if (!user) {
        throw new Error('Sign in to save preferences.');
      }
      const base: UserSettings = {
        ...DEFAULT_SETTINGS,
        timezone: user.timezone || DEFAULT_SETTINGS.timezone,
        ...(settings ?? {}),
      };
      const payload: UserSettings = { ...base, ...updates };

      setSaving(true);
      setError(null);
      try {
        const saved = await userService.updateSettings(payload);
        setSettings(saved);
        applyTheme(saved.theme);
        if (user.timezone !== saved.timezone) {
          // The backend keeps profile and preference timezones in sync, so refresh the auth user
          // and every date-dependent derived view instead of leaving stale query keys behind.
          setProfile({ ...user, timezone: saved.timezone });
          invalidateHabitData(queryClient);
        }
        return saved;
      } catch (cause: unknown) {
        const described = describeApiError(cause, 'Unable to save your preferences.');
        setError(described.message);
        throw cause;
      } finally {
        setSaving(false);
      }
    },
    [user, settings, setProfile, queryClient],
  );

  const saveTheme = useCallback(
    async (theme: ThemeName): Promise<void> => {
      await saveSettings({ theme });
    },
    [saveSettings],
  );

  const value: SettingsContextValue = {
    settings,
    loading,
    saving,
    error,
    reload,
    saveSettings,
    saveTheme,
  };

  return <SettingsContext.Provider value={value}>{children}</SettingsContext.Provider>;
}

/** Returns null when used outside the authenticated app shell. */
export function useUserSettings(): SettingsContextValue | null {
  return useContext(SettingsContext);
}
