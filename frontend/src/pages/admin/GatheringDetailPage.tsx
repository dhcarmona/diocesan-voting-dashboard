import { useParams, Link } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { getGathering } from '@/api/gatherings';
import { Tabs, TabsList, TabsTrigger, TabsContent } from '@/components/ui/tabs';
import { StatusBadge } from '@/components/StatusBadge';
import { Button } from '@/components/ui/button';
import { Monitor, ChevronLeft } from 'lucide-react';
import { SetupTab } from './SetupTab';
import { CheckInTab } from './CheckInTab';
import { SessionTab } from './SessionTab';

export function GatheringDetailPage() {
  const { id } = useParams<{ id: string }>();
  const gatheringId = Number(id);

  const { data: gathering, isLoading, refetch } = useQuery({
    queryKey: ['gathering', gatheringId],
    queryFn: () => getGathering(gatheringId),
    enabled: !!gatheringId,
  });

  if (isLoading) return <div className="text-center py-8">Cargando...</div>;
  if (!gathering) return <div className="text-center py-8 text-muted-foreground">Asamblea no encontrada.</div>;

  return (
    <div className="space-y-4">
      <div className="flex items-center gap-3">
        <Link to="/admin">
          <Button variant="ghost" size="sm">
            <ChevronLeft className="h-4 w-4 mr-1" />
            Asambleas
          </Button>
        </Link>
        <div className="flex-1">
          <div className="flex items-center gap-2">
            <h1 className="text-xl font-bold">{gathering.name}</h1>
            <StatusBadge status={gathering.status} />
          </div>
          <p className="text-sm text-muted-foreground">{gathering.date}</p>
        </div>
        <a href={`/projector/${gatheringId}`} target="_blank" rel="noreferrer">
          <Button variant="outline" size="sm">
            <Monitor className="h-4 w-4 mr-1" />
            Proyector
          </Button>
        </a>
      </div>

      <Tabs defaultValue={gathering.status === 'SETUP' ? 'setup' : gathering.status === 'CHECK_IN' ? 'checkin' : 'session'}>
        <TabsList>
          <TabsTrigger value="setup">Configuración</TabsTrigger>
          <TabsTrigger value="checkin" disabled={gathering.status === 'SETUP'}>
            Check-in
          </TabsTrigger>
          <TabsTrigger value="session" disabled={gathering.status === 'SETUP'}>
            Sesión
          </TabsTrigger>
        </TabsList>
        <TabsContent value="setup">
          <SetupTab gathering={gathering} onUpdate={refetch} />
        </TabsContent>
        <TabsContent value="checkin">
          <CheckInTab gatheringId={gatheringId} onUpdate={refetch} />
        </TabsContent>
        <TabsContent value="session">
          <SessionTab gathering={gathering} onUpdate={refetch} />
        </TabsContent>
      </Tabs>
    </div>
  );
}
