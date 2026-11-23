import { Award, BarChart2, CheckCircle, ChevronRight, Flag, Flame, ShieldCheck, Target, Zap } from 'lucide-react';
import { Link } from 'react-router-dom';
import { Card } from '@/components/ui/Card';
import { Badge } from '@/components/ui/Badge';

const FEATURES = [
  {
    icon: CheckCircle,
    title: 'Simple habit checks',
    description: 'Check off a habit in seconds — no forms, no friction.',
  },
  {
    icon: Flame,
    title: 'Unbreakable streaks',
    description: 'Track your streak every day and watch it grow.',
  },
  {
    icon: Zap,
    title: 'Instant progress',
    description: 'See completion rates and streaks at a glance.',
  },
  {
    icon: ShieldCheck,
    title: 'Privacy-first by design',
    description: 'Your habits are scoped to your own account and stored in your database.',
  },
  {
    icon: BarChart2,
    title: 'Beautiful analytics',
    description: 'Charts that make your progress visible.',
  },
  {
    icon: Target,
    title: 'Goals that stick',
    description: 'Set targets, watch progress, celebrate wins.',
  },
];

const STEPS = [
  { number: 1, icon: Flame, title: 'Start small', description: 'Pick one habit and commit to it daily.' },
  { number: 2, icon: Flag, title: 'Track daily', description: 'Check it off each day — no perfection required.' },
  { number: 3, icon: Award, title: 'Watch it grow', description: 'See your streak build over time.' },
];

const FOOTER_LINKS = [
  { label: 'Sign in', href: '/login' },
  { label: 'Create account', href: '/register' },
  { label: 'Dashboard', href: '/dashboard' },
  { label: 'My Habits', href: '/habits' },
  { label: 'Calendar', href: '/calendar' },
  { label: 'Analytics', href: '/analytics' },
  { label: 'Goals', href: '/goals' },
  { label: 'Achievements', href: '/achievements' },
  { label: 'Settings', href: '/settings' },
];

export default function LandingPage() {
  return (
    <div className="space-y-8 fade-in-up">
      {/* Hero */}
      <section
        className="relative overflow-hidden rounded-3xl"
        style={{ background: 'linear-gradient(135deg, var(--color-primary), var(--color-accent))' }}
      >
        <div className="relative mx-auto max-w-6xl px-4 py-14 sm:px-8 sm:py-20 lg:px-12">
          <div className="max-w-3xl">
            <Badge variant="neutral">Modern habit tracking</Badge>
            <h1 className="mt-4 text-5xl font-bold text-white sm:text-6xl lg:text-7xl">
              Build better habits.
              <br />
              One day at a time.
            </h1>
            <p className="mt-6 max-w-xl text-lg text-white">
              HabitFlow is a premium, modern platform that helps you build better habits,
              break bad ones, and watch your progress evolve — every single day.
            </p>
            <div className="mt-8 flex flex-wrap gap-3">
              <Link
                to="/register"
                className="inline-flex items-center gap-2 rounded-xl bg-white px-5 py-3.5 text-base font-semibold text-gray-900 transition-colors hover:bg-gray-200"
              >
                <Zap size={16} /> Get Started
              </Link>
              <Link
                to="#features"
                className="inline-flex items-center gap-2 rounded-xl border border-[rgba(255,255,255,0.25)] px-5 py-3.5 text-base font-semibold text-white transition-colors hover:border-[rgba(255,255,255,0.45)] hover:bg-[rgba(255,255,255,0.1)]"
              >
                View Features <ChevronRight size={16} />
              </Link>
              <Link
                to="/login"
                className="inline-flex items-center gap-2 rounded-xl px-5 py-3.5 text-base font-semibold text-white transition-colors hover:bg-[rgba(255,255,255,0.1)]"
              >
                Sign in
              </Link>
            </div>
          </div>
        </div>
        {/* Abstract shape accents */}
        <div className="absolute right-0 top-0 -z-10 h-72 w-72 rounded-full bg-white/10 blur-3xl" />
        <div className="absolute bottom-0 left-0 -z-10 h-56 w-56 rounded-full bg-white/5 blur-2xl" />
      </section>

      {/* Product introduction */}
      <section id="features" className="space-y-4 scroll-mt-6">
        <div>
          <Badge variant="primary">Product highlights</Badge>
          <h2 className="mt-3 text-2xl font-bold text-text sm:text-3xl">What HabitFlow helps you build</h2>
          <p className="mt-2 max-w-xl text-base text-text-secondary">
            A clean, polished platform where checking a habit off takes seconds and seeing your
            streak grow becomes satisfying rather than optional.
          </p>
        </div>
        <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
          {FEATURES.map((feature) => {
            const Icon = feature.icon;
            return (
              <Card key={feature.title} className="space-y-3">
                <div className="flex h-12 w-12 items-center justify-center rounded-2xl bg-surface text-primary">
                  <Icon className="h-6 w-6" />
                </div>
                <h3 className="text-lg font-semibold text-text">{feature.title}</h3>
                <p className="text-sm text-text-secondary">{feature.description}</p>
              </Card>
            );
          })}
        </div>
      </section>

      {/* How it works */}
      <section className="space-y-4">
        <div>
          <Badge variant="primary">Simple flow</Badge>
          <h2 className="mt-3 text-2xl font-bold text-text sm:text-3xl">How it works in three steps</h2>
        </div>
        <ol className="grid gap-4 md:grid-cols-3">
          {STEPS.map((step) => (
            <Card key={step.number} className="flex gap-4">
              <span className="flex h-10 w-10 shrink-0 items-center justify-center rounded-lg bg-surface text-sm font-bold text-text-secondary">
                {step.number}
              </span>
              <div>
                <h3 className="text-lg font-semibold text-text">{step.title}</h3>
                <p className="mt-1 text-sm text-text-secondary">{step.description}</p>
              </div>
            </Card>
          ))}
        </ol>
      </section>

      {/* CTA */}
      <section className="relative overflow-hidden rounded-3xl bg-primary px-8 py-12 text-white sm:px-12">
        <div className="relative mx-auto max-w-2xl text-center">
          <h2 className="text-2xl font-bold sm:text-3xl">Ready to build better habits?</h2>
          <p className="mt-3 text-base text-white/90 sm:text-lg">
            Start tracking today and build streaks that stick.
          </p>
          <div className="mt-6 flex flex-wrap justify-center gap-3">
            <Link
              to="/register"
              className="rounded-xl bg-white px-5 py-3 font-semibold text-gray-900 transition-colors hover:bg-gray-200"
            >
              Get Started
            </Link>
            <Link
              to="/login"
              className="rounded-xl border border-[rgba(255,255,255,0.3)] px-5 py-3 font-semibold text-white transition-colors hover:border-[rgba(255,255,255,0.55)] hover:bg-[rgba(255,255,255,0.1)]"
            >
              Sign in
            </Link>
          </div>
        </div>
        <div className="absolute -right-20 top-0 -z-10 h-64 w-64 rounded-full bg-white/5 blur-3xl" />
      </section>

      {/* Footer */}
      <footer className="border-t border-border pt-8">
        <div className="mx-auto flex flex-col gap-6 sm:flex-row sm:items-center sm:justify-between">
          <div className="flex items-center gap-3">
            <Flame className="h-6 w-6 text-primary" />
            <span className="font-bold text-text">HabitFlow</span>
            <span className="text-sm text-text-secondary">
              Build better habits. One day at a time. © 2026
            </span>
          </div>
          <nav className="flex flex-wrap gap-x-5 gap-y-2 text-sm text-text-secondary">
            {FOOTER_LINKS.map((item) => (
              <Link key={item.href} to={item.href} className="transition-colors hover:text-text">
                {item.label}
              </Link>
            ))}
          </nav>
        </div>
      </footer>
    </div>
  );
}
