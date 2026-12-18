import { lazy, Suspense } from 'react';
import { Loader2 } from 'lucide-react';
import { type RouteObject, Outlet, ScrollRestoration, createBrowserRouter } from 'react-router-dom';
import AppLayout from '../components/layout/AppLayout';
import ProtectedRoute from '../components/auth/ProtectedRoute';
import { AuthProvider } from '@/context/AuthContext';
import { SettingsProvider } from '@/context/SettingsContext';
import { ToastProvider } from '@/context/ToastContext';

// Each page is a separate chunk; the router still renders the same routes.
const LandingPage = lazy(() => import('../pages/LandingPage'));
const LoginPage = lazy(() => import('../pages/LoginPage'));
const RegisterPage = lazy(() => import('../pages/RegisterPage'));
const DashboardPage = lazy(() => import('../pages/DashboardPage'));
const HabitsPage = lazy(() => import('../pages/HabitsPage'));
const CalendarPage = lazy(() => import('../pages/CalendarPage'));
const AnalyticsPage = lazy(() => import('../pages/AnalyticsPage'));
const GoalsPage = lazy(() => import('../pages/GoalsPage'));
const AchievementsPage = lazy(() => import('../pages/AchievementsPage'));
const NotificationCenterPage = lazy(() => import('../pages/NotificationCenterPage'));
const RemindersPage = lazy(() => import('../pages/RemindersPage'));
const SettingsPage = lazy(() => import('../pages/SettingsPage'));
const NotFoundPage = lazy(() => import('../pages/NotFoundPage'));

function RouteFallback() {
  return (
    <div
      className="flex min-h-dvh items-center justify-center bg-bg text-text"
      role="status"
      aria-label="Loading page"
    >
      <Loader2 size={28} className="animate-spin text-primary" />
    </div>
  );
}

function AppProviders() {
  return (
    <AuthProvider>
      <SettingsProvider>
        <ToastProvider>
          {/* New pages open at the top; browser back/forward restores the exact
              scroll position of the page being returned to. */}
          <ScrollRestoration />
          <Suspense fallback={<RouteFallback />}>
            <Outlet />
          </Suspense>
        </ToastProvider>
      </SettingsProvider>
    </AuthProvider>
  );
}

const routes: RouteObject[] = [
  {
    element: <AppProviders />,
    children: [
      { path: '/', element: <LandingPage /> },
      { path: '/login', element: <LoginPage /> },
      { path: '/register', element: <RegisterPage /> },
      {
        element: <ProtectedRoute />,
        children: [
          {
            path: '/dashboard',
            element: <AppLayout />,
            children: [{ index: true, element: <DashboardPage /> }],
          },
          {
            path: '/habits',
            element: <AppLayout />,
            children: [{ index: true, element: <HabitsPage /> }],
          },
          {
            path: '/calendar',
            element: <AppLayout />,
            children: [{ index: true, element: <CalendarPage /> }],
          },
          {
            path: '/analytics',
            element: <AppLayout />,
            children: [{ index: true, element: <AnalyticsPage /> }],
          },
          {
            path: '/goals',
            element: <AppLayout />,
            children: [{ index: true, element: <GoalsPage /> }],
          },
          {
            path: '/achievements',
            element: <AppLayout />,
            children: [{ index: true, element: <AchievementsPage /> }],
          },
          {
            path: '/notifications',
            element: <AppLayout />,
            children: [{ index: true, element: <NotificationCenterPage /> }],
          },
          {
            path: '/reminders',
            element: <AppLayout />,
            children: [{ index: true, element: <RemindersPage /> }],
          },
          {
            path: '/settings',
            element: <AppLayout />,
            children: [{ index: true, element: <SettingsPage /> }],
          },
        ],
      },
      { path: '*', element: <NotFoundPage /> },
    ],
  },
];

export const router = createBrowserRouter(routes);
