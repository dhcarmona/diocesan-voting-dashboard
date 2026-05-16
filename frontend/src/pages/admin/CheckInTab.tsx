import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { useCallback } from 'react';
import { getVoters, getQuorumStatus, openSession } from '@/api/gatherings';
import { useGatheringEvents } from '@/hooks/useGatheringEvents';
import { QuorumBar } from '@/components/QuorumBar';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import {
  AlertDialog,
  AlertDialogAction,
  AlertDialogCancel,
  AlertDialogContent,
  AlertDialogDescription,
  AlertDialogFooter,
  AlertDialogHeader,
  AlertDialogTitle,
  AlertDialogTrigger,
} from '@/components/ui/alert-dialog';
import { toast } from '@/components/ui/use-toast';
import { Play } from 'lucide-react';

interface CheckInTabProps {
  gatheringId: number;
  onUpdate: () => void;
}

export function CheckInTab({ gatheringId, onUpdate }: CheckInTabProps) {
  const queryClient = useQueryClient();
  const { data: voters = [], refetch: refetchVoters } = useQuery({
    queryKey: ['voters', gatheringId],
    queryFn: () => getVoters(gatheringId),
    refetchInterval: 10000,
  });

  const { data: quorum, refetch: refetchQuorum } = useQuery({
    queryKey: ['quorum', gatheringId],
    queryFn: () => getQuorumStatus(gatheringId),
    refetchInterval: 10000,
  });

  const handleEvent = useCallback(() => {
    refetchVoters();
    refetchQuorum();
  }, [refetchVoters, refetchQuorum]);

  useGatheringEvents(gatheringId, handleEvent);

  const openMutation = useMutation({
    mutationFn: () => openSession(gatheringId),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['gathering', gatheringId] });
      toast({ title: 'Sesión abierta' });
      onUpdate();
    },
    onError: (err: any) => {
      const msg = err?.response?.data?.message ?? 'Error al abrir sesión';
      toast({ title: msg, variant: 'destructive' });
    },
  });

  const present = voters.filter((v) => v.present);
  const absent = voters.filter((v) => !v.present);

  return (
    <div className="space-y-4 mt-4">
      {quorum && (
        <Card>
          <CardContent className="pt-6">
            <QuorumBar quorum={quorum} />
          </CardContent>
        </Card>
      )}

      <div className="grid grid-cols-2 gap-4">
        <Card>
          <CardHeader className="pb-2">
            <CardTitle className="text-sm flex items-center gap-2">
              <Badge variant="success">Presentes ({present.length})</Badge>
            </CardTitle>
          </CardHeader>
          <CardContent>
            <ul className="space-y-1 text-sm">
              {present.map((v) => (
                <li key={v.id} className="py-0.5">{v.fullName}</li>
              ))}
            </ul>
          </CardContent>
        </Card>

        <Card>
          <CardHeader className="pb-2">
            <CardTitle className="text-sm flex items-center gap-2">
              <Badge variant="secondary">Ausentes ({absent.length})</Badge>
            </CardTitle>
          </CardHeader>
          <CardContent>
            <ul className="space-y-1 text-sm text-muted-foreground">
              {absent.map((v) => (
                <li key={v.id} className="py-0.5">{v.fullName}</li>
              ))}
            </ul>
          </CardContent>
        </Card>
      </div>

      {quorum?.quorumReached && (
        <AlertDialog>
          <AlertDialogTrigger asChild>
            <Button className="w-full" disabled={openMutation.isPending}>
              <Play className="h-4 w-4 mr-1" />
              Abrir sesión
            </Button>
          </AlertDialogTrigger>
          <AlertDialogContent>
            <AlertDialogHeader>
              <AlertDialogTitle>¿Abrir sesión?</AlertDialogTitle>
              <AlertDialogDescription>
                Se abrirá la sesión con {present.length} delegados presentes. Los delegados podrán votar en los temas de la agenda.
              </AlertDialogDescription>
            </AlertDialogHeader>
            <AlertDialogFooter>
              <AlertDialogCancel>Cancelar</AlertDialogCancel>
              <AlertDialogAction onClick={() => openMutation.mutate()}>Abrir sesión</AlertDialogAction>
            </AlertDialogFooter>
          </AlertDialogContent>
        </AlertDialog>
      )}
    </div>
  );
}
