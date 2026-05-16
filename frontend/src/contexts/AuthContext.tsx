import { createContext, useContext, useState, useEffect, type ReactNode } from 'react';
import { getMe } from '@/api/auth';

interface AuthContextValue {
  username: string | null;
  loading: boolean;
  setUsername: (u: string | null) => void;
}

const AuthContext = createContext<AuthContextValue>({
  username: null,
  loading: true,
  setUsername: () => {},
});

export function AuthProvider({ children }: { children: ReactNode }) {
  const [username, setUsername] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    getMe()
      .then((u) => setUsername(u.username))
      .catch(() => setUsername(null))
      .finally(() => setLoading(false));
  }, []);

  return (
    <AuthContext.Provider value={{ username, loading, setUsername }}>
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth() {
  return useContext(AuthContext);
}
