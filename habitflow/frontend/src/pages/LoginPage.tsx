import { Eye, EyeOff, LogIn, Sparkles } from 'lucide-react';
import { useState } from 'react';
import type { FormEvent } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import AuthShell from '@/components/auth/AuthShell';
import { Button } from '@/components/ui/Button';
import { Input } from '@/components/ui/Input';
import { useAuth } from '@/context/AuthContext';
import { useToast } from '@/context/ToastContext';
import type { LoginRequest } from '@/types';
import { describeApiError } from '@/utils/errors';

/**
 * Sample account that ships with the local demo data. The demo button signs in
 * with it so reviewers can explore HabitFlow without registering first.
 */
const DEMO_ACCOUNT: LoginRequest = {
  email: 'demo.1796458799@habitflow.local',
  password: 'DemoPass!23',
};

export default function LoginPage() {
  const navigate = useNavigate();
  const location = useLocation();
  const { login } = useAuth();
  const { showToast } = useToast();
  const [form, setForm] = useState<LoginRequest>({ email: '', password: '' });
  const [showPassword, setShowPassword] = useState(false);
  const [submitting, setSubmitting] = useState<'form' | 'demo' | null>(null);
  const [errors, setErrors] = useState<Record<string, string>>({});
  const [formError, setFormError] = useState<string | null>(null);

  const setField = (key: keyof LoginRequest) => (value: string) => {
    setForm((previous) => ({ ...previous, [key]: value }));
    setErrors((previous) => ({ ...previous, [key]: '' }));
    setFormError(null);
  };

  const validate = () => {
    const next: Record<string, string> = {};
    if (!form.email.trim()) {
      next.email = 'Email is required.';
    } else if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(form.email.trim())) {
      next.email = 'Enter a valid email address.';
    }
    if (!form.password) {
      next.password = 'Password is required.';
    }
    setErrors(next);
    setFormError(null);
    return Object.keys(next).length === 0;
  };

  const reportLoginError = (error: unknown) => {
    const described = describeApiError(error, 'Unable to sign in. Please try again.');
    setErrors((previous) => ({ ...previous, ...described.fieldErrors }));
    setFormError(Object.keys(described.fieldErrors).length > 0 ? null : described.message);
    showToast(described.message, 'error');
  };

  const completeLogin = async (credentials: LoginRequest) => {
    const profile = await login(credentials);
    const firstName = profile.fullName.split(' ')[0] || profile.fullName;
    showToast(`Welcome back, ${firstName}!`, 'success');
    const requestedPath = (location.state as { from?: string } | null)?.from;
    navigate(requestedPath ?? '/dashboard', { replace: true });
  };

  const handleSubmit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    if (!validate()) return;
    if (submitting) return;

    setSubmitting('form');
    try {
      await completeLogin({ email: form.email.trim(), password: form.password });
    } catch (error) {
      reportLoginError(error);
    } finally {
      setSubmitting(null);
    }
  };

  const handleDemoLogin = async () => {
    if (submitting) return;

    // Surface the credentials in the form while the request is in flight.
    setForm({ email: DEMO_ACCOUNT.email, password: DEMO_ACCOUNT.password });
    setErrors({});
    setFormError(null);
    setSubmitting('demo');
    try {
      await completeLogin(DEMO_ACCOUNT);
    } catch (error) {
      reportLoginError(error);
    } finally {
      setSubmitting(null);
    }
  };

  return (
    <AuthShell
      title="Welcome back"
      subtitle="Sign in to pick up your streaks exactly where you left off."
      footer={
        <>
          New to HabitFlow?{' '}
          <Link to="/register" className="font-semibold text-primary hover:text-primary-hover">
            Create an account
          </Link>
        </>
      }
    >
      <form onSubmit={handleSubmit} className="space-y-5" noValidate>
        <Input
          label="Email"
          type="email"
          placeholder="you@example.com"
          autoComplete="email"
          value={form.email}
          error={errors.email}
          onChange={(event) => setField('email')(event.target.value)}
        />

        <div className="relative">
          <Input
            label="Password"
            type={showPassword ? 'text' : 'password'}
            placeholder="Enter your password"
            autoComplete="current-password"
            className="pr-12"
            value={form.password}
            error={errors.password}
            onChange={(event) => setField('password')(event.target.value)}
          />
          <button
            type="button"
            onClick={() => setShowPassword((visible) => !visible)}
            aria-label={showPassword ? 'Hide password' : 'Show password'}
            className="absolute right-3 top-12 -translate-y-1/2 rounded-md p-1 text-text-secondary transition-colors hover:text-text"
          >
            {showPassword ? <EyeOff size={18} /> : <Eye size={18} />}
          </button>
        </div>

        {formError && (
          <p role="alert" className="rounded-lg border border-destructive/30 bg-destructive/5 p-3 text-sm font-medium text-destructive">
            {formError}
          </p>
        )}

        <Button
          type="submit"
          size="lg"
          className="w-full"
          loading={submitting === 'form'}
          disabled={submitting !== null}
          icon={LogIn}
        >
          {submitting === 'form' ? 'Signing in…' : 'Sign in'}
        </Button>

        <div className="flex items-center gap-3" aria-hidden="true">
          <span className="h-px flex-1 bg-border" />
          <span className="text-xs font-medium uppercase tracking-wide text-muted">or</span>
          <span className="h-px flex-1 bg-border" />
        </div>

        <Button
          type="button"
          variant="secondary"
          size="lg"
          className="w-full"
          loading={submitting === 'demo'}
          disabled={submitting !== null}
          icon={Sparkles}
          onClick={handleDemoLogin}
        >
          {submitting === 'demo' ? 'Signing in…' : 'Try the demo account'}
        </Button>
        <p className="-mt-2 text-center text-xs text-muted">
          Signs in with the sample data account — no registration needed.
        </p>
      </form>
    </AuthShell>
  );
}
