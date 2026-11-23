import { ArrowLeft, Flame, ShieldCheck, TrendingUp } from 'lucide-react';
import type { ReactNode } from 'react';
import { Link } from 'react-router-dom';

interface AuthShellProps {
  title: string;
  subtitle: string;
  children: ReactNode;
  footer: ReactNode;
}

const HIGHLIGHTS = [
  { icon: Flame, text: 'Build streaks that actually stick.' },
  { icon: TrendingUp, text: 'See your progress at a glance.' },
  { icon: ShieldCheck, text: 'Your account, your habits, your data.' },
];

export default function AuthShell({ title, subtitle, children, footer }: AuthShellProps) {
  return (
    <div className="min-h-dvh bg-bg text-text">
      <div className="mx-auto grid min-h-dvh max-w-7xl lg:grid-cols-2">
        <aside
          className="relative hidden overflow-hidden p-12 text-white lg:flex lg:flex-col lg:justify-between"
          style={{ background: 'linear-gradient(135deg, var(--color-primary), var(--color-accent))' }}
        >
          <Link to="/" className="inline-flex items-center gap-3">
            <span className="flex h-10 w-10 items-center justify-center rounded-xl bg-white/20 backdrop-blur">
              <Flame size={20} />
            </span>
            <span className="text-xl font-bold tracking-tight">HabitFlow</span>
          </Link>

          <div className="max-w-md">
            <p className="text-xs font-semibold uppercase tracking-[0.2em] text-white/80">
              Your better routine starts here
            </p>
            <h2 className="mt-4 text-4xl font-bold leading-tight sm:text-5xl">
              Small steps.
              <br />
              Real momentum.
            </h2>
            <p className="mt-5 text-base leading-relaxed text-white/90">
              Track the habits that matter, celebrate every win, and watch consistency become
              second nature.
            </p>
            <div className="mt-8 space-y-4">
              {HIGHLIGHTS.map(({ icon: Icon, text }) => (
                <div key={text} className="flex items-center gap-3 text-sm font-medium text-white/95">
                  <span className="flex h-9 w-9 items-center justify-center rounded-lg bg-white/15">
                    <Icon size={17} />
                  </span>
                  {text}
                </div>
              ))}
            </div>
          </div>

          <p className="text-sm text-white/70">© 2026 HabitFlow. Build better, one day at a time.</p>
          <div className="absolute -right-24 top-1/4 -z-0 h-72 w-72 rounded-full bg-white/10 blur-3xl" />
          <div className="absolute -bottom-20 left-1/4 -z-0 h-64 w-64 rounded-full bg-white/5 blur-2xl" />
        </aside>

        <main className="flex flex-col px-5 py-8 sm:px-10 lg:px-16 lg:py-12">
          <Link
            to="/"
            className="inline-flex w-fit items-center gap-2 text-sm text-text-secondary transition-colors hover:text-text"
          >
            <ArrowLeft size={14} /> Back to home
          </Link>

          <div className="mx-auto flex w-full max-w-md flex-1 flex-col justify-center py-8">
            <header className="mb-7">
              <div className="mb-5 flex h-10 w-10 items-center justify-center rounded-xl bg-primary text-primary-foreground lg:hidden">
                <Flame size={20} />
              </div>
              <h1 className="text-3xl font-bold tracking-tight text-text">{title}</h1>
              <p className="mt-2 text-sm leading-relaxed text-text-secondary">{subtitle}</p>
            </header>

            {children}

            <div className="mt-6 text-center text-sm text-text-secondary">{footer}</div>
          </div>
        </main>
      </div>
    </div>
  );
}
