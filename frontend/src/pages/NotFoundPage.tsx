import { Link } from 'react-router-dom';

export function NotFoundPage() {
  return (
    <div className="flex min-h-screen items-center justify-center bg-b9-bg px-6">
      <div className="max-w-md text-center">
        <p className="b9-eyebrow">404</p>
        <h1 className="mt-2 font-display text-4xl font-semibold text-b9-ivory">Page not found</h1>
        <p className="mt-3 text-sm text-b9-muted">
          The page you were looking for doesn't exist or has moved. Head back to the dashboard to continue.
        </p>
        <Link
          to="/"
          className="mt-6 inline-flex h-10 items-center rounded-lg bg-b9-gold px-5 text-sm font-semibold text-b9-bg transition hover:bg-b9-goldSoft"
        >
          Back to dashboard
        </Link>
      </div>
    </div>
  );
}
