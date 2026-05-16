import { Link, Outlet, useNavigate } from 'react-router-dom';
import { useAuth } from '@/contexts/AuthContext';
import { logout } from '@/api/auth';
import { Button } from '@/components/ui/button';
import { toast } from '@/components/ui/use-toast';
import { Vote, LogOut } from 'lucide-react';

export function Layout() {
  const { username, setUsername } = useAuth();
  const navigate = useNavigate();

  async function handleLogout() {
    try {
      await logout();
      setUsername(null);
      navigate('/admin/login');
    } catch {
      toast({ title: 'Error al cerrar sesión', variant: 'destructive' });
    }
  }

  return (
    <div className="min-h-screen flex flex-col">
      <header className="border-b bg-white sticky top-0 z-10">
        <div className="max-w-7xl mx-auto px-4 h-14 flex items-center justify-between">
          <Link to="/admin" className="flex items-center gap-2 font-semibold text-lg">
            <Vote className="h-5 w-5 text-primary" />
            <span>Quorulet</span>
          </Link>
          {username && (
            <div className="flex items-center gap-4">
              <span className="text-sm text-muted-foreground">{username}</span>
              <Button variant="ghost" size="sm" onClick={handleLogout}>
                <LogOut className="h-4 w-4 mr-1" />
                Salir
              </Button>
            </div>
          )}
        </div>
      </header>
      <main className="flex-1 max-w-7xl mx-auto w-full px-4 py-6">
        <Outlet />
      </main>
    </div>
  );
}
