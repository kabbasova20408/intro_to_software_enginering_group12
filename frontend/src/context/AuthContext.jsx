import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import { loginRequest, registerRequest } from '../api/auth';
import {
  SESSION_EXPIRED_EVENT,
  clearSession,
  loadSession,
  saveSession
} from '../api/session';

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [session, setSession] = useState(() => loadSession());
  const [modalMode, setModalMode] = useState(null);
  const [notice, setNotice] = useState(null);

  const notify = useCallback((text, tone = 'success') => {
    setNotice({ id: Date.now(), text, tone });
  }, []);

  const dismissNotice = useCallback(() => setNotice(null), []);

  const expire = useCallback(() => {
    clearSession();
    setSession(null);
    notify('Your session has expired. Please log in again.', 'warning');
  }, [notify]);

  useEffect(() => {
    window.addEventListener(SESSION_EXPIRED_EVENT, expire);
    return () => window.removeEventListener(SESSION_EXPIRED_EVENT, expire);
  }, [expire]);

  useEffect(() => {
    if (!session) return undefined;
    const wait = Math.max(session.expiresAt - Date.now(), 0);
    const timer = setTimeout(expire, wait);
    return () => clearTimeout(timer);
  }, [session, expire]);

  const login = useCallback(
    async (email, password) => {
      const data = await loginRequest(email, password);
      const next = {
        token: data.accessToken,
        user: data.user,
        expiresAt: Date.now() + data.expiresIn * 1000
      };
      saveSession(next);
      setSession(next);
      notify(`Welcome back, ${data.user.username}!`);
      return next;
    },
    [notify]
  );

  const register = useCallback(
    async (username, email, password) => {
      await registerRequest(username, email, password);
      return login(email, password);
    },
    [login]
  );

  const logout = useCallback(() => {
    clearSession();
    setSession(null);
    notify('You have been logged out.', 'info');
  }, [notify]);

  const value = useMemo(
    () => ({
      user: session?.user ?? null,
      isAuthenticated: Boolean(session),
      login,
      register,
      logout,
      modalMode,
      openAuth: (mode = 'login') => setModalMode(mode),
      closeAuth: () => setModalMode(null),
      notice,
      notify,
      dismissNotice
    }),
    [session, login, register, logout, modalMode, notice, notify, dismissNotice]
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  const context = useContext(AuthContext);
  if (!context) {
    throw new Error('useAuth must be used inside AuthProvider');
  }
  return context;
}
