import { useEffect } from 'react';
import { Link, Outlet, useNavigate } from 'react-router-dom';
import { useAuth } from '@/contexts/AuthContext';
import { logout } from '@/api/auth';
import { Button } from '@/components/ui/button';
import { LogOut } from 'lucide-react';

export function Layout() {
  const { isAuthenticated, logout: authLogout } = useAuth();
  const navigate = useNavigate();

  useEffect(() => {
    document.title = 'Admin | Episcovoto';
  }, []);

  async function handleLogout() {
    try {
      await logout();
    } catch {
      // best-effort server logout
    } finally {
      authLogout();
      navigate('/admin/login');
    }
  }

  return (
    <div className="min-h-screen flex flex-col">
      <header className="border-b bg-white sticky top-0 z-10">
        <div className="max-w-7xl mx-auto px-4 h-14 flex items-center justify-between">
          <Link to="/admin" className="flex items-center gap-2">
            <img src="/logo.svg" alt="Episcovoto" className="h-8 w-auto" />
            <span className="font-semibold text-lg">Episcovoto</span>
          </Link>
          {isAuthenticated && (
            <Button variant="ghost" size="sm" onClick={handleLogout}>
              <LogOut className="h-4 w-4 mr-1" />
              Salir
            </Button>
          )}
        </div>
      </header>
      <main className="flex-1 max-w-7xl mx-auto w-full px-4 py-6">
        <Outlet />
      </main>
    </div>
  );
}
