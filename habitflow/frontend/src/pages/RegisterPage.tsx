import { Eye, EyeOff, UserPlus } from 'lucide-react';
import { useMemo, useState } from 'react';
import type { FormEvent } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import AuthShell from '@/components/auth/AuthShell';
import { Button } from '@/components/ui/Button';
import { Input } from '@/components/ui/Input';
import { ProgressBar } from '@/components/ui/ProgressBar';
import { useAuth } from '@/context/AuthContext';
import { useToast } from '@/context/ToastContext';
import type { RegisterRequest } from '@/types';
import { cn } from '@/utils/cn';
import { describeApiError } from '@/utils/errors';

interface RegistrationForm extends RegisterRequest {
  confirmPassword: string;
}

type FormKey = keyof RegistrationForm;

interface PasswordStrength {
  score: number;
  label: string;
  barClass: string;
  labelClass: string;
}

const STRENGTH_LEVELS = [
  { label: 'Too weak', barClass: 'bg-destructive', labelClass: 'text-destructive' },
  { label: 'Weak', barClass: 'bg-warning', labelClass: 'text-warning' },
  { label: 'Fair', barClass: 'bg-warning', labelClass: 'text-warning' },
  { label: 'Good', barClass: 'bg-primary', labelClass: 'text-primary' },
  { label: 'Strong', barClass: 'bg-accent', labelClass: 'text-accent' },
] as const;

function getPasswordStrength(password: string): PasswordStrength {
  if (!password) {
    return { score: 0, label: 'Enter a password', barClass: 'bg-surface', labelClass: 'text-muted' };
  }

  let rawScore = 0;
  if (password.length >= 8) rawScore += 1;
  if (password.length >= 12) rawScore += 1;
  if (/[a-z]/.test(password) && /[A-Z]/.test(password)) rawScore += 1;
  if (/\d/.test(password)) rawScore += 1;
  if (/[^A-Za-z0-9]/.test(password)) rawScore += 1;

  const score = Math.min(rawScore, STRENGTH_LEVELS.length - 1);
  return { ...STRENGTH_LEVELS[score], score };
}

export default function RegisterPage() {
  const navigate = useNavigate();
  const { register } = useAuth();
  const { showToast } = useToast();
  const [form, setForm] = useState<RegistrationForm>({
    fullName: '',
    email: '',
    password: '',
    confirmPassword: '',
  });
  const [showPassword, setShowPassword] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [errors, setErrors] = useState<Record<string, string>>({});
  const [formError, setFormError] = useState<string | null>(null);

  const strength = useMemo(() => getPasswordStrength(form.password), [form.password]);

  const setField = (key: FormKey) => (value: string) => {
    setForm((previous) => ({ ...previous, [key]: value }));
    setErrors((previous) => ({ ...previous, [key]: '' }));
    setFormError(null);
  };

  const validate = () => {
    const next: Record<string, string> = {};
    if (!form.fullName.trim()) {
      next.fullName = 'Full name is required.';
    }
    if (!form.email.trim()) {
      next.email = 'Email is required.';
    } else if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(form.email.trim())) {
      next.email = 'Enter a valid email address.';
    }
    if (form.password.length < 8) {
      next.password = 'Password must be at least 8 characters.';
    }
    if (form.confirmPassword !== form.password) {
      next.confirmPassword = 'Passwords do not match.';
    }
    setErrors(next);
    setFormError(null);
    return Object.keys(next).length === 0;
  };

  const handleSubmit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    if (!validate()) return;

    setSubmitting(true);
    try {
      await register({
        fullName: form.fullName.trim(),
        email: form.email.trim(),
        password: form.password,
      });
      showToast('Account created. Sign in to get started!', 'success');
      navigate('/login', { replace: true });
    } catch (error) {
      const described = describeApiError(error, 'Unable to create your account. Please try again.');
      setErrors((previous) => ({ ...previous, ...described.fieldErrors }));
      setFormError(Object.keys(described.fieldErrors).length > 0 ? null : described.message);
      showToast(described.message, 'error');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <AuthShell
      title="Create your account"
      subtitle="A calmer, more consistent routine starts with one small step."
      footer={
        <>
          Already have an account?{' '}
          <Link to="/login" className="font-semibold text-primary hover:text-primary-hover">
            Sign in
          </Link>
        </>
      }
    >
      <form onSubmit={handleSubmit} className="space-y-5" noValidate>
        <Input
          label="Full name"
          placeholder="Alex Morgan"
          autoComplete="name"
          value={form.fullName}
          error={errors.fullName}
          onChange={(event) => setField('fullName')(event.target.value)}
        />

        <Input
          label="Email"
          type="email"
          placeholder="you@example.com"
          autoComplete="email"
          value={form.email}
          error={errors.email}
          onChange={(event) => setField('email')(event.target.value)}
        />

        <div>
          <div className="relative">
            <Input
              label="Password"
              type={showPassword ? 'text' : 'password'}
              placeholder="At least 8 characters"
              autoComplete="new-password"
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
          <div className="mt-2">
            <div className="mb-1.5 flex items-center justify-between text-xs">
              <span className="text-text-secondary">Password strength</span>
              <span className={cn('font-semibold', strength.labelClass)}>{strength.label}</span>
            </div>
            <ProgressBar
              value={strength.score}
              max={4}
              size="sm"
              showLabel={false}
              barClassName={strength.barClass}
            />
          </div>
        </div>

        <Input
          label="Confirm password"
          type={showPassword ? 'text' : 'password'}
          placeholder="Re-enter your password"
          autoComplete="new-password"
          value={form.confirmPassword}
          error={errors.confirmPassword}
          onChange={(event) => setField('confirmPassword')(event.target.value)}
        />

        {formError && (
          <p role="alert" className="rounded-lg border border-destructive/30 bg-destructive/5 p-3 text-sm font-medium text-destructive">
            {formError}
          </p>
        )}

        <Button type="submit" size="lg" className="w-full" loading={submitting} icon={UserPlus}>
          {submitting ? 'Creating account…' : 'Create account'}
        </Button>
      </form>
    </AuthShell>
  );
}
