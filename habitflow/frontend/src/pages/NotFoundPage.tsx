import { Button } from '@/components/ui/Button';
import { Link } from 'react-router-dom';
import { ArrowLeft } from 'lucide-react';

export default function NotFoundPage() {
  return (
    <div className="flex min-h-[60vh] flex-col items-center justify-center gap-4 text-center fade-in-up">
      <h1 className="text-5xl font-bold text-muted sm:text-6xl">404</h1>
      <h2 className="text-2xl font-semibold text-text">Page not found</h2>
      <p className="max-w-md text-sm text-text-secondary">
        The page you are looking for does not exist or has moved.
      </p>
      <div className="flex gap-3">
        <Button href="/" icon={ArrowLeft}>
          Go back home
        </Button>
        <Link to="/dashboard" className="rounded-lg bg-card-hover px-4 py-2.5 font-medium text-text transition-colors hover:bg-surface">
          Dashboard
        </Link>
      </div>
    </div>
  );
}
