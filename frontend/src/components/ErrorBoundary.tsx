import { Component, ErrorInfo, ReactNode } from 'react';

interface Props {
  children: ReactNode;
}
interface State {
  error: Error | null;
}

/**
 * Last-resort error boundary. Without one, a single render error anywhere in the
 * tree unmounts the whole app and leaves a blank white page with no way back.
 */
export class ErrorBoundary extends Component<Props, State> {
  state: State = { error: null };

  static getDerivedStateFromError(error: Error): State {
    return { error };
  }

  componentDidCatch(error: Error, info: ErrorInfo) {
    // eslint-disable-next-line no-console
    console.error('B9 unhandled render error', error, info?.componentStack);
  }

  render() {
    if (!this.state.error) return this.props.children;
    return (
      <div className="flex min-h-screen items-center justify-center bg-b9-bg px-6">
        <div className="b9-card max-w-md p-8 text-center">
          <p className="b9-eyebrow">Something went wrong</p>
          <h1 className="mt-2 font-display text-2xl font-semibold text-b9-ivory">This screen failed to load</h1>
          <p className="mt-3 text-sm text-b9-muted">
            An unexpected error interrupted the page. Reloading usually fixes it. If it keeps happening, sign out and
            back in.
          </p>
          <div className="mt-5 flex justify-center gap-2">
            <button
              onClick={() => window.location.reload()}
              className="h-10 rounded-lg bg-b9-gold px-4 text-sm font-semibold text-b9-bg transition hover:bg-b9-goldSoft"
            >
              Reload
            </button>
            <button
              onClick={() => {
                window.localStorage.removeItem('b9_auth');
                window.location.href = '/login';
              }}
              className="h-10 rounded-lg border border-b9-border px-4 text-sm font-medium text-b9-ivory transition hover:bg-b9-surface2"
            >
              Sign out
            </button>
          </div>
        </div>
      </div>
    );
  }
}
