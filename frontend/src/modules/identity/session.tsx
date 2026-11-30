import { createContext, useCallback, useContext, useEffect, useMemo, useState, type ReactNode } from 'react';
import { ApiError, setUnauthorizedHandler, tokenStore } from '../../lib/http';
import { identityApi } from './api';
import type { User } from './types';

const RETRY_DELAY_MS = 3000;

/**
 * Only a client error (401 expired or forged token, 403/404 for a user who was disabled or removed) means the stored
 * session is no longer valid. A server error or no answer at all, as while the server restarts during a deploy, says
 * nothing about the session, so it is kept and checked again.
 */
const sessionRejected = (error: unknown) => error instanceof ApiError && error.status >= 400 && error.status < 500;

interface AuthState {
  user: User | null;
  loading: boolean;
  /** The server could not be reached while restoring a saved session; it is retried until it answers. */
  unreachable: boolean;
  login: (username: string, password: string) => Promise<void>;
  logout: () => void;
}

const AuthContext = createContext<AuthState | null>(null);

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<User | null>(null);
  const [loading, setLoading] = useState(tokenStore.get() !== null);
  const [unreachable, setUnreachable] = useState(false);

  const logout = useCallback(() => {
    tokenStore.clear();
    setUser(null);
  }, []);

  useEffect(() => {
    setUnauthorizedHandler(logout);
    if (tokenStore.get() === null) return;
    let cancelled = false;
    let retry: number | undefined;
    const restore = () => {
      identityApi
        .me()
        .then((restored) => {
          if (cancelled) return;
          setUser(restored);
          setUnreachable(false);
          setLoading(false);
        })
        .catch((error: unknown) => {
          if (cancelled) return;
          if (sessionRejected(error)) {
            logout();
            setUnreachable(false);
            setLoading(false);
            return;
          }
          setUnreachable(true);
          retry = window.setTimeout(restore, RETRY_DELAY_MS);
        });
    };
    restore();
    return () => {
      cancelled = true;
      window.clearTimeout(retry);
    };
  }, [logout]);

  const login = useCallback(async (username: string, password: string) => {
    const result = await identityApi.login(username, password);
    tokenStore.set(result.token);
    setUser(result.user);
  }, []);

  const value = useMemo(() => ({ user, loading, unreachable, login, logout }), [user, loading, unreachable, login, logout]);
  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useSession(): AuthState {
  const context = useContext(AuthContext);
  if (context === null) throw new Error('useSession must be used inside AuthProvider');
  return context;
}
