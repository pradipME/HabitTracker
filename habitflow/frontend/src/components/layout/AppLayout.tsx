import { Outlet } from 'react-router-dom';
import Header from './Header';

export default function AppLayout() {
  return (
    <div className="relative min-h-dvh bg-bg text-text">
      <Header />
      <main className="mx-auto max-w-[1600px] px-4 py-6 pb-24 sm:px-6 lg:px-8 lg:pb-8">
        <Outlet />
      </main>
    </div>
  );
}
