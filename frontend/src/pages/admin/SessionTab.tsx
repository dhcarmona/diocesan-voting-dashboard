import { useState, useCallback } from 'react';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { getVotingItems, createVotingItem, openVotingItem, closeVotingItem, getVotingItemResult } from '@/api/votingItems';
import { closeSession, getQuorumStatus } from '@/api/gatherings';
import { useGatheringEvents } from '@/hooks/useGatheringEvents';
import type { Gathering, CreateVotingItemRequest } from '@/types';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import { StatusBadge } from '@/components/StatusBadge';
import { QuorumBar } from '@/components/QuorumBar';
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
import { Dialog, DialogContent, DialogHeader, DialogTitle, DialogTrigger } from '@/components/ui/dialog';
import { toast } from '@/components/ui/use-toast';
import { Plus, Play, Square, XSquare } from 'lucide-react';

interface SessionTabProps {
  gathering: Gathering;
  onUpdate: () => void;
}

export function SessionTab({ gathering, onUpdate }: SessionTabProps) {
  const queryClient = useQueryClient();
  const [newItemOpen, setNewItemOpen] = useState(false);
  const [title, setTitle] = useState('');
  const [description, setDescription] = useState('');
  const [optionTexts, setOptionTexts] = useState(['A favor', 'En contra']);

  const { data: items = [], refetch: refetchItems } = useQuery({
    queryKey: ['voting-items', gathering.id],
    queryFn: () => getVotingItems(gathering.id),
  });

  const { data: quorum, refetch: refetchQuorum } = useQuery({
    queryKey: ['quorum', gathering.id],
    queryFn: () => getQuorumStatus(gathering.id),
    refetchInterval: 15000,
  });

  const handleEvent = useCallback(() => {
    refetchItems();
    refetchQuorum();
  }, [refetchItems, refetchQuorum]);

  useGatheringEvents(gathering.id, handleEvent);

  const createMutation = useMutation({
    mutationFn: (data: CreateVotingItemRequest) => createVotingItem(gathering.id, data),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['voting-items', gathering.id] });
      setNewItemOpen(false);
      setTitle('');
      setDescription('');
      setOptionTexts(['A favor', 'En contra']);
      toast({ title: 'Punto de votación creado' });
    },
    onError: () => toast({ title: 'Error al crear punto', variant: 'destructive' }),
  });

  function handleCreateItem(e: React.FormEvent) {
    e.preventDefault();
    const options = optionTexts.map((text, i) => ({
      text,
      isAffirmative: i === 0,
    }));
    createMutation.mutate({ title, description, options });
  }

  async function handleOpenItem(itemId: number) {
    try {
      await openVotingItem(gathering.id, itemId);
      refetchItems();
      toast({ title: 'Votación abierta' });
    } catch {
      toast({ title: 'Error al abrir votación', variant: 'destructive' });
    }
  }

  async function handleCloseItem(itemId: number) {
    try {
      await closeVotingItem(gathering.id, itemId);
      refetchItems();
      toast({ title: 'Votación cerrada' });
    } catch {
      toast({ title: 'Error al cerrar votación', variant: 'destructive' });
    }
  }

  async function handleCloseSession() {
    try {
      await closeSession(gathering.id);
      toast({ title: 'Sesión cerrada' });
      onUpdate();
    } catch {
      toast({ title: 'Error al cerrar sesión', variant: 'destructive' });
    }
  }

  const openItem = items.find((i) => i.status === 'OPEN');

  return (
    <div className="space-y-4 mt-4">
      {quorum && (
        <Card>
          <CardContent className="pt-6">
            <QuorumBar quorum={quorum} />
          </CardContent>
        </Card>
      )}

      <div className="flex items-center justify-between">
        <h2 className="font-semibold">Puntos de votación</h2>
        <div className="flex gap-2">
          {gathering.status === 'OPEN' && (
            <>
              <Dialog open={newItemOpen} onOpenChange={setNewItemOpen}>
                <DialogTrigger asChild>
                  <Button variant="outline" size="sm" disabled={!!openItem}>
                    <Plus className="h-4 w-4 mr-1" />
                    Nuevo punto
                  </Button>
                </DialogTrigger>
                <DialogContent>
                  <DialogHeader>
                    <DialogTitle>Nuevo punto de votación</DialogTitle>
                  </DialogHeader>
                  <form onSubmit={handleCreateItem} className="space-y-4">
                    <div className="space-y-2">
                      <Label htmlFor="title">Título</Label>
                      <Input id="title" value={title} onChange={(e) => setTitle(e.target.value)} required />
                    </div>
                    <div className="space-y-2">
                      <Label htmlFor="desc">Descripción</Label>
                      <Input id="desc" value={description} onChange={(e) => setDescription(e.target.value)} />
                    </div>
                    <div className="space-y-2">
                      <Label>Opciones</Label>
                      {optionTexts.map((opt, i) => (
                        <div key={i} className="flex gap-2">
                          <Input
                            value={opt}
                            onChange={(e) => {
                              const updated = [...optionTexts];
                              updated[i] = e.target.value;
                              setOptionTexts(updated);
                            }}
                            placeholder={`Opción ${i + 1}`}
                            required
                          />
                          {optionTexts.length > 2 && (
                            <Button
                              type="button"
                              variant="ghost"
                              size="icon"
                              onClick={() => setOptionTexts(optionTexts.filter((_, j) => j !== i))}
                            >
                              ×
                            </Button>
                          )}
                        </div>
                      ))}
                      <Button
                        type="button"
                        variant="outline"
                        size="sm"
                        onClick={() => setOptionTexts([...optionTexts, ''])}
                      >
                        + Agregar opción
                      </Button>
                    </div>
                    <Button type="submit" className="w-full" disabled={createMutation.isPending}>
                      Crear punto
                    </Button>
                  </form>
                </DialogContent>
              </Dialog>

              <AlertDialog>
                <AlertDialogTrigger asChild>
                  <Button variant="destructive" size="sm">
                    <XSquare className="h-4 w-4 mr-1" />
                    Cerrar sesión
                  </Button>
                </AlertDialogTrigger>
                <AlertDialogContent>
                  <AlertDialogHeader>
                    <AlertDialogTitle>¿Cerrar la sesión?</AlertDialogTitle>
                    <AlertDialogDescription>
                      Se cerrará la sesión de la asamblea. Esta acción no se puede deshacer.
                    </AlertDialogDescription>
                  </AlertDialogHeader>
                  <AlertDialogFooter>
                    <AlertDialogCancel>Cancelar</AlertDialogCancel>
                    <AlertDialogAction onClick={handleCloseSession}>Cerrar sesión</AlertDialogAction>
                  </AlertDialogFooter>
                </AlertDialogContent>
              </AlertDialog>
            </>
          )}
        </div>
      </div>

      <div className="space-y-3">
        {items.length === 0 && (
          <p className="text-sm text-muted-foreground text-center py-6">Sin puntos de votación.</p>
        )}
        {items.map((item) => (
          <VotingItemCard
            key={item.id}
            item={item}
            gatheringId={gathering.id}
            sessionOpen={gathering.status === 'OPEN'}
            hasOpenItem={!!openItem && openItem.id !== item.id}
            onOpen={() => handleOpenItem(item.id)}
            onClose={() => handleCloseItem(item.id)}
          />
        ))}
      </div>
    </div>
  );
}

import type { VotingItem } from '@/types';

interface VotingItemCardProps {
  item: VotingItem;
  gatheringId: number;
  sessionOpen: boolean;
  hasOpenItem: boolean;
  onOpen: () => void;
  onClose: () => void;
}

function VotingItemCard({ item, gatheringId, sessionOpen, hasOpenItem, onOpen, onClose }: VotingItemCardProps) {
  const { data: result } = useQuery({
    queryKey: ['item-result', gatheringId, item.id],
    queryFn: () => getVotingItemResult(gatheringId, item.id),
    enabled: item.status === 'CLOSED',
  });

  return (
    <Card>
      <CardHeader className="pb-2">
        <div className="flex items-center justify-between">
          <CardTitle className="text-sm font-semibold">{item.title}</CardTitle>
          <div className="flex items-center gap-2">
            <StatusBadge status={item.status} />
            {sessionOpen && item.status === 'PENDING' && !hasOpenItem && (
              <Button size="sm" onClick={onOpen}>
                <Play className="h-3 w-3 mr-1" />
                Abrir
              </Button>
            )}
            {sessionOpen && item.status === 'OPEN' && (
              <AlertDialog>
                <AlertDialogTrigger asChild>
                  <Button size="sm" variant="destructive">
                    <Square className="h-3 w-3 mr-1" />
                    Cerrar
                  </Button>
                </AlertDialogTrigger>
                <AlertDialogContent>
                  <AlertDialogHeader>
                    <AlertDialogTitle>¿Cerrar votación?</AlertDialogTitle>
                    <AlertDialogDescription>
                      Se cerrará la votación "{item.title}" y se calcularán los resultados.
                    </AlertDialogDescription>
                  </AlertDialogHeader>
                  <AlertDialogFooter>
                    <AlertDialogCancel>Cancelar</AlertDialogCancel>
                    <AlertDialogAction onClick={onClose}>Cerrar votación</AlertDialogAction>
                  </AlertDialogFooter>
                </AlertDialogContent>
              </AlertDialog>
            )}
          </div>
        </div>
      </CardHeader>
      {item.status === 'CLOSED' && result && (
        <CardContent>
          <div className="space-y-1">
            {result.counts.map((c) => (
              <div key={c.optionId} className="flex items-center gap-2 text-sm">
                <span className="w-24 truncate font-medium">{c.text}</span>
                <div className="flex-1 bg-muted rounded-full h-2 overflow-hidden">
                  <div
                    className={`h-full rounded-full ${c.isAffirmative ? 'bg-green-500' : 'bg-red-400'}`}
                    style={{ width: `${c.percentage}%` }}
                  />
                </div>
                <span className="w-16 text-right text-muted-foreground">
                  {c.voteCount} ({c.percentage.toFixed(0)}%)
                </span>
              </div>
            ))}
            <p className="text-xs text-muted-foreground mt-1">Total: {result.totalVotes} votos</p>
          </div>
        </CardContent>
      )}
    </Card>
  );
}
