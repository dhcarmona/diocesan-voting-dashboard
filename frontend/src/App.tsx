import { BrowserRouter, Routes, Route, Navigate } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { AuthProvider, useAuth } from '@/contexts/AuthContext';
import { WebSocketProvider } from '@/contexts/WebSocketContext';
import { Toaster } from '@/components/ui/toaster';
import { Layout } from '@/components/Layout';
import { LoginPage } from '@/pages/admin/LoginPage';
import { GatheringsListPage } from '@/pages/admin/GatheringsListPage';
import { GatheringDetailPage } from '@/pages/admin/GatheringDetailPage';
import { VoterCardsPage } from '@/pages/admin/VoterCardsPage';
import { VoterEntryPage } from '@/pages/voter/VoterEntryPage';
import { VoterPage } from '@/pages/voter/VoterPage';
import { ProjectorPage } from '@/pages/projector/ProjectorPage';

const queryClient = new QueryClient();

function ProtectedRoute({ children }: { children: React.ReactNode }) {
  const { isAuthenticated, authLoading } = useAuth();
  if (authLoading) return null;
  if (!isAuthenticated) return <Navigate to="/admin/login" replace />;
  return <>{children}</>;
}

export default function App() {
  return (
    <QueryClientProvider client={queryClient}>
      <AuthProvider>
        <WebSocketProvider>
          <BrowserRouter>
            <Routes>
              <Route path="/admin/login" element={<LoginPage />} />
              <Route
                path="/admin"
                element={
                  <ProtectedRoute>
                    <Layout />
                  </ProtectedRoute>
                }
              >
                <Route index element={<GatheringsListPage />} />
                <Route path="gatherings/:id" element={<GatheringDetailPage />} />
                <Route path="gatherings/:id/cards" element={<VoterCardsPage />} />
              </Route>
              <Route path="/vote" element={<VoterEntryPage />} />
              <Route path="/vote/:token" element={<VoterPage />} />
              <Route path="/projector/:id" element={<ProjectorPage />} />
              <Route path="/" element={<Navigate to="/admin" replace />} />
            </Routes>
          </BrowserRouter>
          <Toaster />
        </WebSocketProvider>
      </AuthProvider>
    </QueryClientProvider>
  );
}
