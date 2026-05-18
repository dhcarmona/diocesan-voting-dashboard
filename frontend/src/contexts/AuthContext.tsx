import { createContext, useContext, useState, useEffect, type ReactNode } from 'react';
import { checkAuth } from '@/api/auth';

interface AuthContextValue {
  isAuthenticated: boolean;
  authLoading: boolean;
  login: () => void;
  logout: () => void;
}

const AuthContext = createContext<AuthContextValue>({
  isAuthenticated: false,
  authLoading: true,
  login: () => {},
  logout: () => {},
});

export function AuthProvider({ children }: { children: ReactNode }) {
  const [isAuthenticated, setIsAuthenticated] = useState(false);
  const [authLoading, setAuthLoading] = useState(true);

  useEffect(() => {
    // Skip the auth check on non-admin routes (voter/projector pages don't need it)
    // and on the login page itself to avoid redirect loops on 401.
    const path = window.location.pathname;
    if (!path.startsWith('/admin') || path.endsWith('/login')) {
      setAuthLoading(false);
      return;
    }
    checkAuth()
      .then((ok) => setIsAuthenticated(ok))
      .finally(() => setAuthLoading(false));
  }, []);

  function login() {
    setIsAuthenticated(true);
  }

  function logout() {
    setIsAuthenticated(false);
  }

  return (
    <AuthContext.Provider value={{ isAuthenticated, authLoading, login, logout }}>
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth() {
  return useContext(AuthContext);
}
