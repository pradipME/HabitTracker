import { AlarmClock, ArrowLeft, Award, Bell, CalendarDays, Flame, LayoutGrid, ListChecks, Settings, Target, TrendingUp } from 'lucide-react';
import { useEffect, useRef } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import NotificationBell from '@/components/notifications/NotificationBell';
import { useAuth } from '@/context/AuthContext';
import { formatToday } from '@/utils/date';
import { cn } from '@/utils/cn';

const NAV = [
  { label: 'Overview', href: '/dashboard', icon: LayoutGrid },
  { label: 'My Habits', href: '/habits', icon: ListChecks },
  { label: 'Calendar', href: '/calendar', icon: CalendarDays },
  { label: 'Analytics', href: '/analytics', icon: TrendingUp },
  { label: 'Goals', href: '/goals', icon: Target },
  { label: 'Achievements', href: '/achievements', icon: Award },
  { label: 'Notifications', href: '/notifications', icon: Bell },
  { label: 'Reminders', href: '/reminders', icon: AlarmClock },
  { label: 'Settings', href: '/settings', icon: Settings },
] as const;

export default function Header() {
  const { user } = useAuth();
  const { pathname } = useLocation();
  const navigate = useNavigate();
  const navRef = useRef<HTMLElement>(null);

  // React Router stores the entry index in history state; without prior entries
  // (e.g. after a full reload) fall back to the overview page.
  const handleBack = () => {
    const index = typeof window !== 'undefined' ? (window.history.state?.idx ?? 0) : 0;
    if (index > 0) {
      navigate(-1);
      return;
    }
    navigate('/dashboard');
  };

  useEffect(() => {
    const nav = navRef.current;
    const active = nav?.querySelector<HTMLElement>('[aria-current="page"]');
    if (!nav || !active) return;
    const navRect = nav.getBoundingClientRect();
    const activeRect = active.getBoundingClientRect();
    nav.scrollLeft += activeRect.left - navRect.left - (navRect.width - activeRect.width) / 2;
  }, [pathname]);

  return (
    <header className="sticky top-0 z-30 border-b border-border bg-bg/90 backdrop-blur-md">
      <div className="mx-auto max-w-[1600px] px-4 sm:px-6 lg:px-8">
        <div className="flex h-14 items-center justify-between gap-3">
          <div className="flex min-w-0 items-center gap-3">
            <button
              type="button"
              onClick={handleBack}
              aria-label="Go back"
              title="Go back"
              className="group inline-flex h-9 shrink-0 items-center gap-1.5 rounded-lg border border-border bg-card px-2 text-text-secondary shadow-sm transition-colors duration-200 hover:border-primary/40 hover:bg-card-hover hover:text-text focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring sm:px-3"
            >
              <ArrowLeft
                size={17}
                className="transition-transform duration-200 ease-out group-hover:-translate-x-0.5"
              />
              <span className="hidden text-xs font-semibold sm:inline">Back</span>
            </button>
            <Link
              to="/dashboard"
              className="flex shrink-0 items-center gap-2 rounded-lg px-1 py-1 transition-colors hover:bg-card-hover"
            >
              <span className="flex h-8 w-8 items-center justify-center rounded-xl bg-primary text-primary-foreground">
                <Flame size={17} />
              </span>
              <span className="text-base font-bold tracking-tight text-text sm:text-lg">
                HabitFlow
              </span>
            </Link>
            <span className="hidden h-6 w-px bg-border md:block" />
            <div className="hidden min-w-0 md:block">
              <p className="text-[10px] font-semibold uppercase tracking-wider text-text-secondary">
                Today
              </p>
              <p className="truncate text-xs font-medium text-text">
                {formatToday(user?.timezone)}
              </p>
            </div>
          </div>
          <div className="flex shrink-0 items-center gap-2">
            {user && (
              <Link
                to="/settings"
                aria-label="Account & Settings"
                className="hidden items-center gap-2 rounded-full border border-border bg-card px-3 py-1.5 transition-colors hover:bg-card-hover sm:flex"
              >
                <span className="flex h-6 w-6 items-center justify-center rounded-full bg-primary text-[10px] font-bold text-primary-foreground">
                  {user.fullName.slice(0, 2).toUpperCase()}
                </span>
                <span className="max-w-32 truncate text-sm font-medium text-text">
                  {user.fullName}
                </span>
              </Link>
            )}
            <NotificationBell />
          </div>
        </div>
        <nav
          ref={navRef}
          aria-label="Main navigation"
          className="no-scrollbar -mx-4 flex items-center justify-between gap-0.5 overflow-x-auto px-4 pb-2 sm:-mx-6 sm:px-6 lg:-mx-8 lg:px-8"
        >
          {NAV.map((item) => {
            const isActive = pathname === item.href;
            const Icon = item.icon;
            return (
              <Link
                key={item.href}
                to={item.href}
                aria-current={isActive ? 'page' : undefined}
                className={cn(
                  'flex shrink-0 items-center gap-1 rounded-lg px-2 py-1.5 text-[11px] font-medium transition-colors sm:text-xs',
                  isActive
                    ? 'bg-card-hover text-text'
                    : 'text-text-secondary hover:bg-card-hover hover:text-text',
                )}
              >
                <Icon className={cn('h-3.5 w-3.5', isActive && 'text-primary')} />
                <span>{item.label}</span>
              </Link>
            );
          })}
        </nav>
      </div>
    </header>
  );
}
