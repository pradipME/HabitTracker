import { Moon, Sun } from 'lucide-react';
import { useUserSettings } from '@/context/SettingsContext';
import { useToast } from '@/context/ToastContext';
import { describeApiError } from '@/utils/errors';
import { Button } from './Button';

const MODES = [
  { label: 'Day mode', value: 'light', icon: Sun },
  { label: 'Night mode', value: 'dark', icon: Moon },
] as const;

export default function ThemeModeSelector() {
  const settings = useUserSettings();
  const { showToast } = useToast();

  if (!settings) return null;

  const activeTheme = settings.settings?.theme ?? 'dark';
  const disabled = settings.loading || settings.saving;

  const selectTheme = async (theme: 'light' | 'dark'): Promise<void> => {
    if (disabled || theme === activeTheme) return;
    try {
      await settings.saveTheme(theme);
      showToast(theme === 'light' ? 'Day mode enabled.' : 'Night mode enabled.', 'success');
    } catch (error) {
      showToast(describeApiError(error, 'Unable to save your theme.').message, 'error');
    }
  };

  return (
    <div
      role="group"
      aria-label="Theme mode"
      className="inline-flex flex-wrap gap-2 rounded-xl border border-border bg-surface/50 p-1"
    >
      {MODES.map(({ label, value, icon: Icon }) => {
        const active = activeTheme === value;
        return (
          <Button
            key={value}
            type="button"
            variant={active ? 'primary' : 'ghost'}
            icon={Icon}
            aria-pressed={active}
            disabled={disabled}
            loading={settings.saving && active}
            className="min-w-[112px]"
            onClick={() => void selectTheme(value)}
          >
            {label}
          </Button>
        );
      })}
    </div>
  );
}
