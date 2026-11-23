import { useQueryClient } from '@tanstack/react-query';
import { LogOut, Monitor, Save, ShieldCheck } from 'lucide-react';
import { useEffect, useRef, useState } from 'react';
import type { ChangeEvent, FormEvent, ReactNode } from 'react';
import { useNavigate } from 'react-router-dom';
import { Badge } from '@/components/ui/Badge';
import { Button } from '@/components/ui/Button';
import { Card } from '@/components/ui/Card';
import { Input } from '@/components/ui/Input';
import ThemeModeSelector from '@/components/ui/ThemeModeSelector';
import { useAuth } from '@/context/AuthContext';
import { DEFAULT_SETTINGS, useUserSettings } from '@/context/SettingsContext';
import { useToast } from '@/context/ToastContext';
import { userService } from '@/services/userService';
import type { UserSettings } from '@/types';
import {
  browserNotificationPermission,
  browserNotificationSupported,
  requestBrowserNotifications,
} from '@/utils/browserNotifications';
import { invalidateHabitData } from '@/utils/cache';
import { formatTimestamp } from '@/utils/date';
import { describeApiError } from '@/utils/errors';

const MAX_AVATAR_BYTES = 2 * 1024 * 1024;
const AVATAR_TYPES = ['image/jpeg', 'image/png', 'image/webp'];

interface ProfileForm {
  fullName: string;
  email: string;
  timezone: string;
}

interface PasswordForm {
  currentPassword: string;
  newPassword: string;
  confirmPassword: string;
}

const EMPTY_PASSWORD_FORM: PasswordForm = {
  currentPassword: '',
  newPassword: '',
  confirmPassword: '',
};

function SectionHeader({
  title,
  description,
  action,
}: {
  title: string;
  description: string;
  action?: ReactNode;
}) {
  return (
    <div className="flex flex-wrap items-start justify-between gap-3">
      <div className="min-w-0">
        <h2 className="text-lg font-semibold text-text">{title}</h2>
        <p className="mt-1 text-sm text-text-secondary">{description}</p>
      </div>
      {action}
    </div>
  );
}

function ToggleRow({
  label,
  description,
  checked,
  disabled,
  onChange,
}: {
  label: string;
  description: string;
  checked: boolean;
  disabled?: boolean;
  onChange: (checked: boolean) => void;
}) {
  return (
    <label
      className={`flex cursor-pointer items-start gap-3 rounded-lg border border-border bg-surface/40 p-3 ${
        disabled ? 'opacity-60' : ''
      }`}
    >
      <input
        type="checkbox"
        className="mt-0.5 h-4 w-4"
        style={{ accentColor: 'var(--color-primary)' }}
        checked={checked}
        disabled={disabled}
        onChange={(event) => onChange(event.target.checked)}
      />
      <span>
        <span className="block text-sm font-medium text-text">{label}</span>
        <span className="mt-0.5 block text-xs text-text-secondary">{description}</span>
      </span>
    </label>
  );
}

function formatMemberSince(value: string | undefined, timeZone: string): string {
  if (!value) return '—';
  return (
    formatTimestamp(value, timeZone, { year: 'numeric', month: 'long', day: 'numeric' }) || '—'
  );
}

export default function SettingsPage() {
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const { user, logout, setProfile, clearSession } = useAuth();
  const { showToast } = useToast();
  const settingsContext = useUserSettings();

  if (!settingsContext) {
    throw new Error('SettingsPage must be rendered inside SettingsProvider.');
  }

  const {
    settings,
    loading: settingsLoading,
    saving: settingsSaving,
    error: settingsError,
    saveSettings,
    reload: reloadSettings,
  } = settingsContext;

  const [profileForm, setProfileForm] = useState<ProfileForm>({
    fullName: user?.fullName ?? '',
    email: user?.email ?? '',
    timezone: user?.timezone ?? 'UTC',
  });
  const [profileError, setProfileError] = useState<string | null>(null);
  const [savingProfile, setSavingProfile] = useState(false);

  const [storedAvatarUrl, setStoredAvatarUrl] = useState<string | null>(null);
  const [stagedAvatar, setStagedAvatar] = useState<{ file: File; url: string } | null>(null);
  const [avatarLoading, setAvatarLoading] = useState(false);
  const [avatarVersion, setAvatarVersion] = useState(0);
  const fileInputRef = useRef<HTMLInputElement>(null);

  const [passwordForm, setPasswordForm] = useState<PasswordForm>(EMPTY_PASSWORD_FORM);
  const [passwordError, setPasswordError] = useState<string | null>(null);
  const [changingPassword, setChangingPassword] = useState(false);

  const [settingsForm, setSettingsForm] = useState<UserSettings>(settings ?? DEFAULT_SETTINGS);
  const [browserPermission, setBrowserPermission] = useState(() => browserNotificationPermission());
  const loadedForUserRef = useRef<string | null>(null);
  const [signingOut, setSigningOut] = useState(false);

  useEffect(() => {
    if (!user) return;
    setProfileForm({
      fullName: user.fullName,
      email: user.email,
      timezone: user.timezone || 'UTC',
    });
  }, [user]);

  useEffect(() => {
    if (!user?.avatarUrl) {
      setStoredAvatarUrl(null);
      return;
    }
    let active = true;
    let objectUrl: string | null = null;
    setAvatarLoading(true);
    userService
      .getAvatar()
      .then((blob) => {
        if (!active) return;
        objectUrl = URL.createObjectURL(blob);
        setStoredAvatarUrl(objectUrl);
      })
      .catch(() => {
        if (active) setStoredAvatarUrl(null);
      })
      .finally(() => {
        if (active) setAvatarLoading(false);
      });
    return () => {
      active = false;
      if (objectUrl) URL.revokeObjectURL(objectUrl);
    };
  }, [user?.avatarUrl, avatarVersion]);

  useEffect(() => {
    return () => {
      if (stagedAvatar) URL.revokeObjectURL(stagedAvatar.url);
    };
  }, [stagedAvatar]);

  useEffect(() => {
    if (!settings || !user) return;
    if (loadedForUserRef.current !== user.id) {
      loadedForUserRef.current = user.id;
      setSettingsForm(settings);
      return;
    }
    setSettingsForm((previous) => ({
      ...previous,
      theme: settings.theme,
      timezone: settings.timezone,
    }));
  }, [settings, user?.id]);

  useEffect(() => {
    if (!settings) {
      loadedForUserRef.current = null;
      setSettingsForm(DEFAULT_SETTINGS);
    }
  }, [settings]);

  const profileDirty = user
    ? profileForm.fullName !== user.fullName ||
      profileForm.email !== user.email ||
      profileForm.timezone !== user.timezone
    : false;
  const settingsDirty = settings
    ? (Object.keys(settingsForm) as (keyof UserSettings)[]).some(
        (key) => settingsForm[key] !== settings[key],
      )
    : false;
  const passwordDirty = Object.values(passwordForm).some(Boolean);
  const avatarPreviewUrl = stagedAvatar?.url ?? storedAvatarUrl;
  const initials = user?.fullName.slice(0, 2).toUpperCase() || '?';

  const updateProfileField =
    (field: keyof ProfileForm) =>
    (event: ChangeEvent<HTMLInputElement>): void => {
      setProfileForm((previous) => ({ ...previous, [field]: event.target.value }));
    };

  const updatePasswordField =
    (field: keyof PasswordForm) =>
    (event: ChangeEvent<HTMLInputElement>): void => {
      setPasswordForm((previous) => ({ ...previous, [field]: event.target.value }));
    };

  const updateSettingsField =
    (field: keyof UserSettings) =>
    (event: ChangeEvent<HTMLInputElement>): void => {
      setSettingsForm((previous) => ({ ...previous, [field]: event.target.value }));
    };

  const updateSetting =
    <K extends keyof UserSettings>(field: K, value: UserSettings[K]): void => {
      setSettingsForm((previous) => ({ ...previous, [field]: value }));
    };

  const enableBrowserAlerts = async (): Promise<void> => {
    const next = await requestBrowserNotifications();
    setBrowserPermission(next);
    if (next === 'granted') {
      showToast('Browser alerts enabled for new in-app notifications.', 'success');
    } else if (next === 'denied') {
      showToast('Browser alerts are blocked. In-app notifications still work.', 'info');
    }
  };

  const handleAvatarSelection = (event: ChangeEvent<HTMLInputElement>): void => {
    const file = event.target.files?.[0];
    event.target.value = '';
    if (!file) return;
    if (!AVATAR_TYPES.includes(file.type)) {
      showToast('Choose a JPEG, PNG or WebP image.', 'error');
      return;
    }
    if (file.size > MAX_AVATAR_BYTES) {
      showToast('Profile pictures must be 2 MB or smaller.', 'error');
      return;
    }
    setStagedAvatar({ file, url: URL.createObjectURL(file) });
    setProfileError(null);
  };

  const handleProfileCancel = (): void => {
    if (!user) return;
    setProfileForm({
      fullName: user.fullName,
      email: user.email,
      timezone: user.timezone || 'UTC',
    });
    setStagedAvatar(null);
    setProfileError(null);
  };

  const handleProfileSubmit = async (event: FormEvent<HTMLFormElement>): Promise<void> => {
    event.preventDefault();
    if (!user) return;

    if (!profileForm.fullName.trim()) {
      setProfileError('Full name is required.');
      return;
    }
    if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(profileForm.email.trim())) {
      setProfileError('Enter a valid email address.');
      return;
    }
    if (!profileForm.timezone.trim()) {
      setProfileError('Timezone is required.');
      return;
    }

    const previousTimezone = user?.timezone;
    setSavingProfile(true);
    setProfileError(null);
    try {
      let updated = await userService.updateProfile({
        fullName: profileForm.fullName.trim(),
        email: profileForm.email.trim(),
        timezone: profileForm.timezone.trim(),
      });
      setProfile(updated);

      if (stagedAvatar) {
        await userService.uploadAvatar(stagedAvatar.file);
        updated = await userService.getProfile();
        setProfile(updated);
        setStagedAvatar(null);
        setAvatarVersion((version) => version + 1);
      }

      try {
        await reloadSettings();
      } catch {
        // The profile change was saved; the settings context reports reload failures itself.
      }
      if (previousTimezone && previousTimezone !== updated.timezone) {
        invalidateHabitData(queryClient);
      }
      showToast('Profile updated.', 'success');
    } catch (error) {
      const described = describeApiError(error, 'Unable to update your profile.');
      setProfileError(described.message);
      showToast(described.message, 'error');
    } finally {
      setSavingProfile(false);
    }
  };

  const handlePasswordSubmit = async (event: FormEvent<HTMLFormElement>): Promise<void> => {
    event.preventDefault();
    setPasswordError(null);

    if (passwordForm.newPassword.length < 8) {
      setPasswordError('New password must be at least 8 characters.');
      return;
    }
    if (passwordForm.newPassword !== passwordForm.confirmPassword) {
      setPasswordError('New passwords do not match.');
      return;
    }

    setChangingPassword(true);
    try {
      await userService.changePassword(passwordForm);
      clearSession();
      setPasswordForm(EMPTY_PASSWORD_FORM);
      showToast('Password changed. Please sign in again.', 'success');
      navigate('/login', { replace: true });
    } catch (error) {
      const described = describeApiError(error, 'Unable to change your password.');
      setPasswordError(described.message);
      showToast(described.message, 'error');
    } finally {
      setChangingPassword(false);
    }
  };

  const handleSettingsSubmit = async (event: FormEvent<HTMLFormElement>): Promise<void> => {
    event.preventDefault();
    try {
      await saveSettings(settingsForm);
      showToast('Preferences saved.', 'success');
    } catch (error) {
      showToast(describeApiError(error, 'Unable to save your preferences.').message, 'error');
    }
  };

  const handleSignOut = async (): Promise<void> => {
    setSigningOut(true);
    try {
      await logout();
      showToast('You have been signed out.', 'info');
      navigate('/login', { replace: true });
    } catch (error) {
      showToast(describeApiError(error, 'Unable to sign out. Please try again.').message, 'error');
    } finally {
      setSigningOut(false);
    }
  };

  return (
    <div className="space-y-8 fade-in-up">
      <header>
        <h1 className="text-3xl font-bold text-text">Settings</h1>
        <p className="mt-1 text-sm text-text-secondary">
          Manage your profile, security and preferences.
        </p>
      </header>

      <div className="space-y-6">
        {/* Profile */}
        <Card>
          <SectionHeader
            title="Profile"
            description="This information is visible to your HabitFlow account."
            action={<Badge variant="neutral">Member</Badge>}
          />
          <div className="mt-5 flex flex-col gap-6 sm:flex-row">
            <div className="flex flex-col items-center gap-2 sm:w-32">
              <div className="flex h-20 w-20 items-center justify-center overflow-hidden rounded-full border border-border bg-surface text-lg font-bold text-primary">
                {avatarPreviewUrl ? (
                  <img
                    src={avatarPreviewUrl}
                    alt="Profile preview"
                    className="h-full w-full object-cover"
                  />
                ) : (
                  initials
                )}
              </div>
              <input
                ref={fileInputRef}
                type="file"
                accept="image/jpeg,image/png,image/webp"
                className="hidden"
                onChange={handleAvatarSelection}
              />
              <Button
                variant="secondary"
                size="sm"
                disabled={savingProfile || avatarLoading}
                onClick={() => fileInputRef.current?.click()}
              >
                Change photo
              </Button>
              <p className="text-center text-xs text-muted">JPEG, PNG or WebP · max 2 MB</p>
            </div>

            <form className="grid flex-1 gap-4 sm:grid-cols-2" onSubmit={handleProfileSubmit}>
              <Input
                label="Full name"
                value={profileForm.fullName}
                disabled={savingProfile}
                onChange={updateProfileField('fullName')}
              />
              <Input
                label="Email"
                type="email"
                value={profileForm.email}
                disabled={savingProfile}
                onChange={updateProfileField('email')}
              />
              <Input
                label="Account timezone"
                list="profile-timezones"
                value={profileForm.timezone}
                disabled={savingProfile}
                help="Tracking dates, calendar and analytics · IANA name, for example Asia/Kolkata"
                onChange={updateProfileField('timezone')}
              />
              <datalist id="profile-timezones">
                <option value="UTC" />
                <option value="Asia/Kolkata" />
                <option value="Europe/London" />
                <option value="America/New_York" />
                <option value="America/Los_Angeles" />
                <option value="Asia/Tokyo" />
                <option value="Australia/Sydney" />
              </datalist>
              <div className="sm:col-span-2 flex flex-wrap items-center justify-between gap-3">
                <p className="text-xs text-muted">
                  Member since {formatMemberSince(user?.createdAt, user?.timezone ?? 'UTC')}
                </p>
                <div className="flex gap-2">
                  <Button
                    type="button"
                    variant="ghost"
                    disabled={savingProfile || (!profileDirty && !stagedAvatar)}
                    onClick={handleProfileCancel}
                  >
                    Cancel
                  </Button>
                  <Button
                    type="submit"
                    icon={Save}
                    loading={savingProfile}
                    disabled={(!profileDirty && !stagedAvatar) || savingProfile}
                  >
                    Save changes
                  </Button>
                </div>
              </div>
              {profileError && (
                <p role="alert" className="sm:col-span-2 text-sm font-medium text-destructive">
                  {profileError}
                </p>
              )}
            </form>
          </div>
        </Card>

        {/* Account */}
        <Card>
          <SectionHeader
            title="Account"
            description="Your signed-in identity and active session."
          />
          <dl className="mt-4 grid gap-4 text-sm sm:grid-cols-2">
            <div>
              <dt className="text-xs uppercase tracking-wide text-muted">Email</dt>
              <dd className="mt-1 truncate font-medium text-text">{user?.email ?? '—'}</dd>
            </div>
            <div>
              <dt className="text-xs uppercase tracking-wide text-muted">Account created</dt>
              <dd className="mt-1 font-medium text-text">
                {formatMemberSince(user?.createdAt, user?.timezone ?? 'UTC')}
              </dd>
            </div>
          </dl>
          <div className="mt-5 flex justify-end">
            <Button
              variant="danger"
              icon={LogOut}
              loading={signingOut}
              onClick={() => void handleSignOut()}
            >
              Sign out
            </Button>
          </div>
        </Card>

        {/* Security */}
        <Card>
          <SectionHeader
            title="Security"
            description="Changing your password signs you out of every device."
          />
          <form className="mt-4 grid gap-4 sm:grid-cols-2" onSubmit={handlePasswordSubmit}>
            <Input
              label="Current password"
              type="password"
              autoComplete="current-password"
              value={passwordForm.currentPassword}
              disabled={changingPassword}
              onChange={updatePasswordField('currentPassword')}
            />
            <Input
              label="New password"
              type="password"
              autoComplete="new-password"
              value={passwordForm.newPassword}
              disabled={changingPassword}
              help="At least 8 characters"
              onChange={updatePasswordField('newPassword')}
            />
            <Input
              label="Confirm new password"
              type="password"
              autoComplete="new-password"
              value={passwordForm.confirmPassword}
              disabled={changingPassword}
              onChange={updatePasswordField('confirmPassword')}
            />
            <div className="sm:col-span-2 flex flex-wrap items-center justify-between gap-3">
              {passwordError ? (
                <p role="alert" className="text-sm font-medium text-destructive">
                  {passwordError}
                </p>
              ) : (
                <span />
              )}
              <div className="flex gap-2">
                <Button
                  type="button"
                  variant="ghost"
                  disabled={changingPassword || !passwordDirty}
                  onClick={() => {
                    setPasswordForm(EMPTY_PASSWORD_FORM);
                    setPasswordError(null);
                  }}
                >
                  Cancel
                </Button>
                <Button
                  type="submit"
                  loading={changingPassword}
                  disabled={changingPassword || !passwordDirty}
                >
                  Change password
                </Button>
              </div>
            </div>
          </form>
        </Card>

        {/* Appearance */}
        <Card>
          <SectionHeader
            title="Appearance"
            description="Choose day or night mode. Your theme is saved to your account automatically."
          />
          <div className="mt-4 flex flex-wrap items-center justify-between gap-4">
            <p className="text-sm font-medium text-text">
              Current theme: {settings?.theme === 'light' ? 'Day mode' : 'Night mode'}
            </p>
            <ThemeModeSelector />
          </div>
        </Card>

        <form className="space-y-6" onSubmit={handleSettingsSubmit}>
          {/* Notifications */}
          <Card>
            <SectionHeader
              title="Notifications"
              description="Choose which reminders HabitFlow may send."
              action={
                settingsLoading ? (
                  <span className="text-xs text-muted">Loading preferences…</span>
                ) : (
                  <div className="flex flex-wrap gap-2">
                    <Button href="/notifications" variant="secondary" size="sm">
                      Notification center
                    </Button>
                    <Button href="/reminders" variant="secondary" size="sm">
                      Reminders
                    </Button>
                  </div>
                )
              }
            />
            <div className="mt-4 grid gap-3">
              <ToggleRow
                label="Notifications enabled"
                description="Master switch for all reminder types."
                checked={settingsForm.notificationsEnabled}
                disabled={settingsLoading || settingsSaving}
                onChange={(checked) => updateSetting('notificationsEnabled', checked)}
              />
              <ToggleRow
                label="Email notifications"
                description="Reserved for future email delivery; no email sender is configured yet."
                checked={settingsForm.emailNotifications}
                disabled={
                  settingsLoading || settingsSaving || !settingsForm.notificationsEnabled
                }
                onChange={(checked) => updateSetting('emailNotifications', checked)}
              />
              <ToggleRow
                label="Daily reminder"
                description="Get a nudge to complete your habits each day."
                checked={settingsForm.dailyReminder}
                disabled={
                  settingsLoading || settingsSaving || !settingsForm.notificationsEnabled
                }
                onChange={(checked) => updateSetting('dailyReminder', checked)}
              />
              <ToggleRow
                label="Weekly summary"
                description="Receive a recap of your progress every week."
                checked={settingsForm.weeklySummary}
                disabled={
                  settingsLoading || settingsSaving || !settingsForm.notificationsEnabled
                }
                onChange={(checked) => updateSetting('weeklySummary', checked)}
              />
              <p className="mt-1 text-xs text-muted">
                These switches control server-side in-app reminders and summaries. Manage individual
                habit reminders from the notification center or reminders page.
              </p>
            </div>
          </Card>

          <Card>
            <SectionHeader
              title="Browser alerts (optional)"
              description="Local pop-ups are requested only after you click. Server-side delivery does not depend on them."
            />
            <div className="mt-4 flex flex-wrap items-center justify-between gap-3">
              <div className="flex items-center gap-2 text-sm text-text-secondary">
                <Monitor size={16} />
                <span>
                  {!browserNotificationSupported()
                    ? 'This browser does not support local notifications.'
                    : browserPermission === 'granted'
                      ? 'Local pop-ups are enabled.'
                      : browserPermission === 'denied'
                        ? 'Local pop-ups are blocked in browser settings.'
                        : 'Local pop-ups are not enabled yet.'}
                </span>
              </div>
              <Button
                variant="secondary"
                size="sm"
                disabled={!browserNotificationSupported() || browserPermission !== 'default'}
                onClick={() => void enableBrowserAlerts()}
              >
                {browserPermission === 'granted' ? 'Browser alerts on' : 'Enable browser alerts'}
              </Button>
            </div>
            <p className="mt-3 flex items-center gap-2 text-xs text-muted">
              <ShieldCheck size={14} /> HabitFlow does not configure push or email delivery. Real
              reminders always appear in the in-app notification center.
            </p>
          </Card>

          {/* Preferences */}
          <Card>
            <SectionHeader
              title="Preferences"
              description="Regional settings used for reminders and summaries."
            />
            <div className="mt-4 max-w-md">
              <Input
                label="Reminder & summary timezone"
                list="settings-timezones"
                value={settingsForm.timezone}
                disabled={settingsLoading || settingsSaving}
                help="Used for server-side reminders and your weekly summary. Saving also updates the account timezone."
                onChange={updateSettingsField('timezone')}
              />
              <datalist id="settings-timezones">
                <option value="UTC" />
                <option value="Asia/Kolkata" />
                <option value="Europe/London" />
                <option value="America/New_York" />
                <option value="America/Los_Angeles" />
                <option value="Asia/Tokyo" />
                <option value="Australia/Sydney" />
              </datalist>
            </div>
            {settingsError && (
              <p role="alert" className="mt-4 text-sm font-medium text-destructive">
                {settingsError}
              </p>
            )}
            <div className="mt-5 flex justify-end gap-2">
              <Button
                type="button"
                variant="ghost"
                disabled={settingsLoading || settingsSaving || !settingsDirty}
                onClick={() => setSettingsForm(settings ?? DEFAULT_SETTINGS)}
              >
                Cancel
              </Button>
              <Button
                type="submit"
                icon={Save}
                loading={settingsSaving}
                disabled={settingsLoading || settingsSaving || !settingsDirty}
              >
                Save preferences
              </Button>
            </div>
          </Card>
        </form>
      </div>
    </div>
  );
}
