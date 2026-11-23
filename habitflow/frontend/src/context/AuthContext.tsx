import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import type { ReactNode } from 'react';
import { useQueryClient } from '@tanstack/react-query';
import { authService } from '@/services/authService';
import { tokenStore, UNAUTHORIZED_EVENT } from '@/services/tokenStore';
import type { AuthUser, LoginRequest, RegisterRequest } from '@/types';

type AuthStatus = 'loading' | 'authenticated' | 'unauthenticated';

interface AuthContextValue {
  user: AuthUser | null;
  status: AuthStatus;
  isAuthenticated: boolean;
  login: (credentials: LoginRequest) => Promise<AuthUser>;
  register: (details: RegisterRequest) => Promise<void>;
  logout: () => Promise<void>;
  setProfile: (profile: AuthUser) => void;
  clearSession: () => void;
}

const AuthContext = createContext<AuthContextValue | null>(null);

export function AuthProvider({ children }: { children: ReactNode }) {
  const queryClient = useQueryClient();
  const [user, setUser] = useState<AuthUser | null>(null);
  const [status, setStatus] = useState<AuthStatus>(() =>
    tokenStore.getAccessToken() ? 'loading' : 'unauthenticated',
  );

  useEffect(() => {
    let active = true;

    const handleUnauthorized = () => {
      queryClient.clear();
      setUser(null);
      setStatus('unauthenticated');
    };
    window.addEventListener(UNAUTHORIZED_EVENT, handleUnauthorized);

    // No in-memory token means there is nothing to restore.
    if (!tokenStore.getAccessToken()) {
      setStatus('unauthenticated');
    } else {
      authService
        .getCurrentUser()
        .then((profile) => {
          if (!active) return;
          setUser(profile);
          setStatus('authenticated');
        })
        .catch(() => {
          if (!active) return;
          queryClient.clear();
          tokenStore.clear();
          setUser(null);
          setStatus('unauthenticated');
        });
    }

    return () => {
      active = false;
      window.removeEventListener(UNAUTHORIZED_EVENT, handleUnauthorized);
    };
  }, [queryClient]);

  const login = useCallback(async (credentials: LoginRequest) => {
    const response = await authService.login(credentials);
    queryClient.clear();
    tokenStore.setAccessToken(response.accessToken);
    setUser(response.user);
    setStatus('authenticated');
    return response.user;
  }, [queryClient]);

  const register = useCallback(async (details: RegisterRequest) => {
    await authService.register(details);
  }, []);

  const logout = useCallback(async () => {
    try {
      await authService.logout();
    } finally {
      queryClient.clear();
      tokenStore.clear();
      setUser(null);
      setStatus('unauthenticated');
    }
  }, [queryClient]);

  const setProfile = useCallback((profile: AuthUser) => {
    setUser(profile);
  }, []);

  const clearSession = useCallback(() => {
    queryClient.clear();
    tokenStore.clear();
    setUser(null);
    setStatus('unauthenticated');
  }, [queryClient]);

  const value = useMemo<AuthContextValue>(
    () => ({
      user,
      status,
      isAuthenticated: status === 'authenticated',
      login,
      register,
      logout,
      setProfile,
      clearSession,
    }),
    [user, status, login, register, logout, setProfile, clearSession],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthContextValue {
  const context = useContext(AuthContext);
  if (!context) {
    throw new Error('useAuth must be used inside an AuthProvider.');
  }
  return context;
}
