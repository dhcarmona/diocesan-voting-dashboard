import { useState, useCallback } from 'react';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { getVotingItems, createVotingItem, openVotingItem, closeVotingItem, getVotingItemResult, updateVotingItem, deleteVotingItem } from '@/api/votingItems';
import { closeSession, getQuorumStatus } from '@/api/gatherings';
import { useGatheringEvents } from '@/hooks/useGatheringEvents';
import type { Gathering, CreateVotingItemRequest } from '@/types';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select';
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
import { Plus, Play, Square, XSquare, Pencil, Trash2 } from 'lucide-react';

interface SessionTabProps {
  gathering: Gathering;
  onUpdate: () => void;
}

export function SessionTab({ gathering, onUpdate }: SessionTabProps) {
  const queryClient = useQueryClient();
  const [newItemOpen, setNewItemOpen] = useState(false);
  const [title, setTitle] = useState('');
  const [bodyText, setBodyText] = useState('');
  const [type, setType] = useState<'RESOLUTION' | 'POSITION'>('RESOLUTION');
  const [approvalThresholdPct, setApprovalThresholdPct] = useState(50);
  const [approvalDenominator, setApprovalDenominator] = useState<'VOTES_CAST' | 'MEMBERS_PRESENT'>('VOTES_CAST');
  const [optionLabels, setOptionLabels] = useState(['A favor', 'En contra']);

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
      setBodyText('');
      setType('RESOLUTION');
      setApprovalThresholdPct(50);
      setApprovalDenominator('VOTES_CAST');
      setOptionLabels(['A favor', 'En contra']);
      toast({ title: 'Punto de votación creado' });
    },
    onError: () => toast({ title: 'Error al crear punto', variant: 'destructive' }),
  });

  function handleCreateItem(e: React.FormEvent) {
    e.preventDefault();
    const options = optionLabels.map((label, i) => ({
      label,
      isAffirmative: i === 0,
    }));
    createMutation.mutate({
      type,
      title,
      bodyText: bodyText || undefined,
      approvalThresholdPct: type === 'RESOLUTION' ? approvalThresholdPct : undefined,
      approvalDenominator: type === 'RESOLUTION' ? approvalDenominator : undefined,
      options,
    });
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
      {quorum && gathering.status !== 'SETUP' && (
        <Card>
          <CardContent className="pt-6">
            <QuorumBar quorum={quorum} />
          </CardContent>
        </Card>
      )}

      <div className="flex items-center justify-between">
        <h2 className="font-semibold">Puntos de votación</h2>
        <div className="flex gap-2">
          {(gathering.status === 'SETUP' || gathering.status === 'IN_SESSION') && (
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
                    <Label htmlFor="item-type">Tipo</Label>
                    <Select value={type} onValueChange={(v) => setType(v as 'RESOLUTION' | 'POSITION')}>
                      <SelectTrigger id="item-type">
                        <SelectValue />
                      </SelectTrigger>
                      <SelectContent>
                        <SelectItem value="RESOLUTION">Resolución</SelectItem>
                        <SelectItem value="POSITION">Posición / Cargo</SelectItem>
                      </SelectContent>
                    </Select>
                  </div>
                  <div className="space-y-2">
                    <Label htmlFor="title">Título</Label>
                    <Input id="title" value={title} onChange={(e) => setTitle(e.target.value)} required />
                  </div>
                  <div className="space-y-2">
                    <Label htmlFor="bodyText">Texto del punto <span className="text-muted-foreground text-xs">(opcional)</span></Label>
                    <Input id="bodyText" value={bodyText} onChange={(e) => setBodyText(e.target.value)} />
                  </div>
                  {type === 'RESOLUTION' && (
                    <div className="grid grid-cols-2 gap-3">
                      <div className="space-y-2">
                        <Label htmlFor="threshold">Aprobación mínima (%)</Label>
                        <Input
                          id="threshold"
                          type="number"
                          min={1}
                          max={100}
                          value={approvalThresholdPct}
                          onChange={(e) => setApprovalThresholdPct(Number(e.target.value))}
                          required
                        />
                      </div>
                      <div className="space-y-2">
                        <Label htmlFor="denominator">Calculado sobre</Label>
                        <Select value={approvalDenominator} onValueChange={(v) => setApprovalDenominator(v as 'VOTES_CAST' | 'MEMBERS_PRESENT')}>
                          <SelectTrigger id="denominator">
                            <SelectValue />
                          </SelectTrigger>
                          <SelectContent>
                            <SelectItem value="VOTES_CAST">Votos emitidos</SelectItem>
                            <SelectItem value="MEMBERS_PRESENT">Miembros presentes</SelectItem>
                          </SelectContent>
                        </Select>
                      </div>
                    </div>
                  )}
                  <div className="space-y-2">
                    <Label>Opciones</Label>
                    {optionLabels.map((opt, i) => (
                      <div key={i} className="flex gap-2">
                        <Input
                          value={opt}
                          onChange={(e) => {
                            const updated = [...optionLabels];
                            updated[i] = e.target.value;
                            setOptionLabels(updated);
                          }}
                          placeholder={`Opción ${i + 1}`}
                          required
                        />
                        {optionLabels.length > 2 && (
                          <Button
                            type="button"
                            variant="ghost"
                            size="icon"
                            onClick={() => setOptionLabels(optionLabels.filter((_, j) => j !== i))}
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
                      onClick={() => setOptionLabels([...optionLabels, ''])}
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
          )}
          {gathering.status === 'IN_SESSION' && (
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
            gatheringStatus={gathering.status}
            sessionOpen={gathering.status === 'IN_SESSION'}
            hasOpenItem={!!openItem && openItem.id !== item.id}
            onOpen={() => handleOpenItem(item.id)}
            onClose={() => handleCloseItem(item.id)}
            onEdit={refetchItems}
            onDelete={refetchItems}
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
  gatheringStatus: string;
  sessionOpen: boolean;
  hasOpenItem: boolean;
  onOpen: () => void;
  onClose: () => void;
  onEdit: () => void;
  onDelete: () => void;
}

function VotingItemCard({ item, gatheringId, gatheringStatus, hasOpenItem, onOpen, onClose, onEdit, onDelete }: VotingItemCardProps) {
  const queryClient = useQueryClient();
  const [editOpen, setEditOpen] = useState(false);
  const [editTitle, setEditTitle] = useState('');
  const [editBodyText, setEditBodyText] = useState('');
  const [editType, setEditType] = useState<'RESOLUTION' | 'POSITION'>('RESOLUTION');
  const [editApprovalThresholdPct, setEditApprovalThresholdPct] = useState(50);
  const [editApprovalDenominator, setEditApprovalDenominator] = useState<'VOTES_CAST' | 'MEMBERS_PRESENT'>('VOTES_CAST');
  const [editOptionLabels, setEditOptionLabels] = useState<string[]>(['A favor', 'En contra']);

  const { data: result } = useQuery({
    queryKey: ['item-result', gatheringId, item.id],
    queryFn: () => getVotingItemResult(gatheringId, item.id),
    enabled: item.status === 'CLOSED',
  });

  const updateMutation = useMutation({
    mutationFn: (data: CreateVotingItemRequest) => updateVotingItem(gatheringId, item.id, data),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['voting-items', gatheringId] });
      setEditOpen(false);
      toast({ title: 'Punto actualizado' });
      onEdit();
    },
    onError: () => toast({ title: 'Error al actualizar punto', variant: 'destructive' }),
  });

  const deleteMutation = useMutation({
    mutationFn: () => deleteVotingItem(gatheringId, item.id),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['voting-items', gatheringId] });
      toast({ title: 'Punto eliminado' });
      onDelete();
    },
    onError: () => toast({ title: 'Error al eliminar punto', variant: 'destructive' }),
  });

  function handleEditOpen(open: boolean) {
    if (open) {
      setEditType(item.type);
      setEditTitle(item.title);
      setEditBodyText(item.bodyText || '');
      setEditApprovalThresholdPct(item.approvalThresholdPct ?? 50);
      setEditApprovalDenominator(item.approvalDenominator ?? 'VOTES_CAST');
      setEditOptionLabels(item.options.map((o) => o.label));
    }
    setEditOpen(open);
  }

  function handleEditSubmit(e: React.FormEvent) {
    e.preventDefault();
    updateMutation.mutate({
      type: editType,
      title: editTitle,
      bodyText: editBodyText || undefined,
      approvalThresholdPct: editType === 'RESOLUTION' ? editApprovalThresholdPct : undefined,
      approvalDenominator: editType === 'RESOLUTION' ? editApprovalDenominator : undefined,
      options: editOptionLabels.map((label, i) => ({ label, isAffirmative: i === 0 })),
    });
  }

  return (
    <Card>
      <CardHeader className="pb-2">
        <div className="flex items-center justify-between">
          <CardTitle className="text-sm font-semibold">{item.title}</CardTitle>
          <div className="flex items-center gap-2">
            <StatusBadge status={item.status} />
            {item.status === 'PENDING' && (
              <>
                <Dialog open={editOpen} onOpenChange={handleEditOpen}>
                  <DialogTrigger asChild>
                    <Button size="sm" variant="ghost">
                      <Pencil className="h-3 w-3" />
                    </Button>
                  </DialogTrigger>
                  <DialogContent>
                    <DialogHeader>
                      <DialogTitle>Editar punto de votación</DialogTitle>
                    </DialogHeader>
                    <form onSubmit={handleEditSubmit} className="space-y-4">
                      <div className="space-y-2">
                        <Label htmlFor={`edit-type-${item.id}`}>Tipo</Label>
                        <Select value={editType} onValueChange={(v) => setEditType(v as 'RESOLUTION' | 'POSITION')}>
                          <SelectTrigger id={`edit-type-${item.id}`}>
                            <SelectValue />
                          </SelectTrigger>
                          <SelectContent>
                            <SelectItem value="RESOLUTION">Resolución</SelectItem>
                            <SelectItem value="POSITION">Posición / Cargo</SelectItem>
                          </SelectContent>
                        </Select>
                      </div>
                      <div className="space-y-2">
                        <Label htmlFor={`edit-title-${item.id}`}>Título</Label>
                        <Input id={`edit-title-${item.id}`} value={editTitle} onChange={(e) => setEditTitle(e.target.value)} required />
                      </div>
                      <div className="space-y-2">
                        <Label htmlFor={`edit-body-${item.id}`}>Texto del punto <span className="text-muted-foreground text-xs">(opcional)</span></Label>
                        <Input id={`edit-body-${item.id}`} value={editBodyText} onChange={(e) => setEditBodyText(e.target.value)} />
                      </div>
                      {editType === 'RESOLUTION' && (
                        <div className="grid grid-cols-2 gap-3">
                          <div className="space-y-2">
                            <Label htmlFor={`edit-threshold-${item.id}`}>Aprobación mínima (%)</Label>
                            <Input
                              id={`edit-threshold-${item.id}`}
                              type="number"
                              min={1}
                              max={100}
                              value={editApprovalThresholdPct}
                              onChange={(e) => setEditApprovalThresholdPct(Number(e.target.value))}
                              required
                            />
                          </div>
                          <div className="space-y-2">
                            <Label htmlFor={`edit-denom-${item.id}`}>Calculado sobre</Label>
                            <Select value={editApprovalDenominator} onValueChange={(v) => setEditApprovalDenominator(v as 'VOTES_CAST' | 'MEMBERS_PRESENT')}>
                              <SelectTrigger id={`edit-denom-${item.id}`}>
                                <SelectValue />
                              </SelectTrigger>
                              <SelectContent>
                                <SelectItem value="VOTES_CAST">Votos emitidos</SelectItem>
                                <SelectItem value="MEMBERS_PRESENT">Miembros presentes</SelectItem>
                              </SelectContent>
                            </Select>
                          </div>
                        </div>
                      )}
                      <div className="space-y-2">
                        <Label>Opciones</Label>
                        {editOptionLabels.map((opt, i) => (
                          <div key={i} className="flex gap-2">
                            <Input
                              value={opt}
                              onChange={(e) => {
                                const updated = [...editOptionLabels];
                                updated[i] = e.target.value;
                                setEditOptionLabels(updated);
                              }}
                              placeholder={`Opción ${i + 1}`}
                              required
                            />
                            {editOptionLabels.length > 2 && (
                              <Button
                                type="button"
                                variant="ghost"
                                size="icon"
                                onClick={() => setEditOptionLabels(editOptionLabels.filter((_, j) => j !== i))}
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
                          onClick={() => setEditOptionLabels([...editOptionLabels, ''])}
                        >
                          + Agregar opción
                        </Button>
                      </div>
                      <Button type="submit" className="w-full" disabled={updateMutation.isPending}>
                        Guardar cambios
                      </Button>
                    </form>
                  </DialogContent>
                </Dialog>

                <AlertDialog>
                  <AlertDialogTrigger asChild>
                    <Button size="sm" variant="ghost" className="text-destructive hover:text-destructive">
                      <Trash2 className="h-3 w-3" />
                    </Button>
                  </AlertDialogTrigger>
                  <AlertDialogContent>
                    <AlertDialogHeader>
                      <AlertDialogTitle>¿Eliminar punto?</AlertDialogTitle>
                      <AlertDialogDescription>
                        Se eliminará "{item.title}". Esta acción no se puede deshacer.
                      </AlertDialogDescription>
                    </AlertDialogHeader>
                    <AlertDialogFooter>
                      <AlertDialogCancel>Cancelar</AlertDialogCancel>
                      <AlertDialogAction onClick={() => deleteMutation.mutate()}>Eliminar</AlertDialogAction>
                    </AlertDialogFooter>
                  </AlertDialogContent>
                </AlertDialog>
              </>
            )}
            {gatheringStatus === 'IN_SESSION' && item.status === 'PENDING' && !hasOpenItem && (
              <Button size="sm" onClick={onOpen}>
                <Play className="h-3 w-3 mr-1" />
                Abrir
              </Button>
            )}
            {gatheringStatus === 'IN_SESSION' && item.status === 'OPEN' && (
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
            {result.optionCounts.map((c) => (
              <div key={c.optionId} className="flex items-center gap-2 text-sm">
                <span className="w-24 truncate font-medium">{c.label}</span>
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
            <p className="text-xs text-muted-foreground mt-1">Total: {result.totalVotesCast} votos</p>
          </div>
        </CardContent>
      )}
    </Card>
  );
}
