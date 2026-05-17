import { useState, useCallback } from 'react';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { getVotingItems, createVotingItem, openVotingItem, closeVotingItem, getVotingItemResult, updateVotingItem, deleteVotingItem, pinProjectorResult, restartVotingItem, declareResolutionResult } from '@/api/votingItems';
import { closeSession, getQuorumStatus } from '@/api/gatherings';
import { useGatheringEvents } from '@/hooks/useGatheringEvents';
import type { Gathering, CreateVotingItemRequest, TieBehavior } from '@/types';
import { getColor, getDefaultColor, RESOLUTION_COLORS, POSITION_COLORS, type OptionColor } from '@/lib/optionColors';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Textarea } from '@/components/ui/textarea';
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
import { Plus, Play, Square, XSquare, Pencil, Trash2, Monitor, RotateCcw } from 'lucide-react';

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
  const [tieBehavior, setTieBehavior] = useState<TieBehavior>('STRICT_MAJORITY');
  const [options, setOptions] = useState<{ label: string; color: OptionColor }[]>([
    { label: 'A favor', color: 'green' },
    { label: 'En contra', color: 'red' },
  ]);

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
      setTieBehavior('STRICT_MAJORITY');
      setOptions([{ label: 'A favor', color: 'green' }, { label: 'En contra', color: 'red' }]);
      toast({ title: 'Punto de votación creado' });
    },
    onError: () => toast({ title: 'Error al crear punto', variant: 'destructive' }),
  });

  function handleCreateItem(e: React.FormEvent) {
    e.preventDefault();
    const payload = options.map((opt, i) => ({
      label: opt.label,
      isAffirmative: i === 0,
      color: opt.color,
    }));
    createMutation.mutate({
      type,
      title,
      bodyText: bodyText || undefined,
      approvalThresholdPct: type === 'RESOLUTION' ? approvalThresholdPct : undefined,
      approvalDenominator: type === 'RESOLUTION' ? approvalDenominator : undefined,
      tieBehavior: type === 'RESOLUTION' ? tieBehavior : undefined,
      options: payload,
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

  async function handlePinItem(itemId: number) {
    try {
      await pinProjectorResult(gathering.id, itemId);
      toast({ title: 'Resultado enviado al proyector' });
    } catch {
      toast({ title: 'Error al enviar al proyector', variant: 'destructive' });
    }
  }

  async function handleRestartItem(itemId: number) {
    try {
      await restartVotingItem(gathering.id, itemId);
      refetchItems();
      toast({ title: 'Votación reiniciada' });
    } catch {
      toast({ title: 'Error al reiniciar votación', variant: 'destructive' });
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
          {(gathering.status === 'SETUP' || gathering.status === 'CHECK_IN' || gathering.status === 'IN_SESSION') && (
            <Dialog open={newItemOpen} onOpenChange={setNewItemOpen}>
              <DialogTrigger asChild>
                <Button variant="outline" size="sm">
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
                    <Select value={type} onValueChange={(v) => {
                        const t = v as 'RESOLUTION' | 'POSITION';
                        setType(t);
                        setOptions(
                          t === 'RESOLUTION'
                            ? [{ label: 'A favor', color: 'green' }, { label: 'En contra', color: 'red' }]
                            : [{ label: '', color: 'blue' }, { label: '', color: 'violet' }]
                        );
                      }}>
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
                    <Textarea id="bodyText" value={bodyText} onChange={(e) => setBodyText(e.target.value)} rows={4} />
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
                  {type === 'RESOLUTION' && (
                    <div className="space-y-2">
                      <Label htmlFor="tie-behavior">En caso de empate</Label>
                      <Select value={tieBehavior} onValueChange={(v) => setTieBehavior(v as TieBehavior)}>
                        <SelectTrigger id="tie-behavior">
                          <SelectValue />
                        </SelectTrigger>
                        <SelectContent>
                          <SelectItem value="STRICT_MAJORITY">El empate no aprueba (mayoría estricta)</SelectItem>
                          <SelectItem value="CHAIR_CASTING_VOTE">El presidente decide</SelectItem>
                          <SelectItem value="FORCE_REVOTE">Se repite la votación</SelectItem>
                          <SelectItem value="TABLE_MOTION">La moción queda postergada</SelectItem>
                        </SelectContent>
                      </Select>
                    </div>
                  )}
                  <div className="space-y-2">
                    <Label>Opciones</Label>
                    {options.map((opt, i) => (
                      <div key={i} className="flex gap-2 items-center">
                        <div className="flex gap-1 items-center">
                          {(type === 'RESOLUTION' ? RESOLUTION_COLORS : POSITION_COLORS).map((color) => (
                            <button
                              key={color}
                              type="button"
                              title={getColor(color).label}
                              onClick={() => {
                                const updated = [...options];
                                updated[i] = { ...updated[i], color };
                                setOptions(updated);
                              }}
                              className={`flex items-center justify-center rounded-full transition-all ${getColor(color).swatch} ${options[i].color === color ? 'w-6 h-6 ring-2 ring-white ring-offset-1 ring-offset-background' : 'w-5 h-5 opacity-50 hover:opacity-90'}`}
                            >
                              {options[i].color === color && (
                                <svg className="w-3 h-3 text-white drop-shadow" viewBox="0 0 12 12" fill="none">
                                  <path d="M2 6l3 3 5-5" stroke="currentColor" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round"/>
                                </svg>
                              )}
                            </button>
                          ))}
                        </div>
                        <Input
                          value={opt.label}
                          onChange={(e) => {
                            const updated = [...options];
                            updated[i] = { ...updated[i], label: e.target.value };
                            setOptions(updated);
                          }}
                          placeholder={`Opción ${i + 1}`}
                          required
                        />
                        {options.length > 2 && (
                          <Button
                            type="button"
                            variant="ghost"
                            size="icon"
                            onClick={() => setOptions(options.filter((_, j) => j !== i))}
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
                      onClick={() => setOptions([...options, { label: '', color: getDefaultColor(type, options.length) }])}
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
                <Button variant="destructive" size="sm" disabled={!!openItem}>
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
            onPin={() => handlePinItem(item.id)}
            onRestart={() => handleRestartItem(item.id)}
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
  onPin: () => void;
  onRestart: () => void;
  onEdit: () => void;
  onDelete: () => void;
}

function VotingItemCard({ item, gatheringId, gatheringStatus, hasOpenItem, onOpen, onClose, onPin, onRestart, onEdit, onDelete }: VotingItemCardProps) {
  const queryClient = useQueryClient();
  const [editOpen, setEditOpen] = useState(false);
  const [editTitle, setEditTitle] = useState('');
  const [editBodyText, setEditBodyText] = useState('');
  const [editType, setEditType] = useState<'RESOLUTION' | 'POSITION'>('RESOLUTION');
  const [editApprovalThresholdPct, setEditApprovalThresholdPct] = useState(50);
  const [editApprovalDenominator, setEditApprovalDenominator] = useState<'VOTES_CAST' | 'MEMBERS_PRESENT'>('VOTES_CAST');
  const [editTieBehavior, setEditTieBehavior] = useState<TieBehavior>('STRICT_MAJORITY');
  const [editOptions, setEditOptions] = useState<{ label: string; color: OptionColor }[]>([
    { label: 'A favor', color: 'green' },
    { label: 'En contra', color: 'red' },
  ]);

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
      setEditTieBehavior(item.tieBehavior ?? 'STRICT_MAJORITY');
      setEditOptions(item.options.map((o, i) => ({ label: o.label, color: (o.color as OptionColor) || getDefaultColor(item.type, i) })));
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
      tieBehavior: editType === 'RESOLUTION' ? editTieBehavior : undefined,
      options: editOptions.map((opt, i) => ({ label: opt.label, isAffirmative: i === 0, color: opt.color })),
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
                        <Textarea id={`edit-body-${item.id}`} value={editBodyText} onChange={(e) => setEditBodyText(e.target.value)} rows={4} />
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
                      {editType === 'RESOLUTION' && (
                        <div className="space-y-2">
                          <Label htmlFor={`edit-tie-${item.id}`}>En caso de empate</Label>
                          <Select value={editTieBehavior} onValueChange={(v) => setEditTieBehavior(v as TieBehavior)}>
                            <SelectTrigger id={`edit-tie-${item.id}`}>
                              <SelectValue />
                            </SelectTrigger>
                            <SelectContent>
                              <SelectItem value="STRICT_MAJORITY">El empate no aprueba (mayoría estricta)</SelectItem>
                              <SelectItem value="CHAIR_CASTING_VOTE">El presidente decide</SelectItem>
                              <SelectItem value="FORCE_REVOTE">Se repite la votación</SelectItem>
                              <SelectItem value="TABLE_MOTION">La moción queda postergada</SelectItem>
                            </SelectContent>
                          </Select>
                        </div>
                      )}
                      <div className="space-y-2">
                        <Label>Opciones</Label>
                        {editOptions.map((opt, i) => (
                          <div key={i} className="flex gap-2 items-center">
                            <div className="flex gap-1 items-center">
                              {(editType === 'RESOLUTION' ? RESOLUTION_COLORS : POSITION_COLORS).map((color) => (
                                <button
                                  key={color}
                                  type="button"
                                  title={getColor(color).label}
                                  onClick={() => {
                                    const updated = [...editOptions];
                                    updated[i] = { ...updated[i], color };
                                    setEditOptions(updated);
                                  }}
                                  className={`flex items-center justify-center rounded-full transition-all ${getColor(color).swatch} ${editOptions[i].color === color ? 'w-6 h-6 ring-2 ring-white ring-offset-1 ring-offset-background' : 'w-5 h-5 opacity-50 hover:opacity-90'}`}
                                >
                                  {editOptions[i].color === color && (
                                    <svg className="w-3 h-3 text-white drop-shadow" viewBox="0 0 12 12" fill="none">
                                      <path d="M2 6l3 3 5-5" stroke="currentColor" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round"/>
                                    </svg>
                                  )}
                                </button>
                              ))}
                            </div>
                            <Input
                              value={opt.label}
                              onChange={(e) => {
                                const updated = [...editOptions];
                                updated[i] = { ...updated[i], label: e.target.value };
                                setEditOptions(updated);
                              }}
                              placeholder={`Opción ${i + 1}`}
                              required
                            />
                            {editOptions.length > 2 && (
                              <Button
                                type="button"
                                variant="ghost"
                                size="icon"
                                onClick={() => setEditOptions(editOptions.filter((_, j) => j !== i))}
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
                          onClick={() => setEditOptions([...editOptions, { label: '', color: getDefaultColor(editType, editOptions.length) }])}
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
            {item.status === 'CLOSED' && (
              <>
                <Button size="sm" variant="outline" onClick={onPin} title="Mostrar en proyector">
                  <Monitor className="h-3 w-3 mr-1" />
                  Proyector
                </Button>
                {gatheringStatus === 'IN_SESSION' && !hasOpenItem && (
                  <AlertDialog>
                    <AlertDialogTrigger asChild>
                      <Button size="sm" variant="outline">
                        <RotateCcw className="h-3 w-3 mr-1" />
                        Reiniciar
                      </Button>
                    </AlertDialogTrigger>
                    <AlertDialogContent>
                      <AlertDialogHeader>
                        <AlertDialogTitle>¿Reiniciar votación?</AlertDialogTitle>
                        <AlertDialogDescription>
                          Se eliminarán todos los votos emitidos para "{item.title}" y la votación se abrirá nuevamente. Esta acción no se puede deshacer.
                        </AlertDialogDescription>
                      </AlertDialogHeader>
                      <AlertDialogFooter>
                        <AlertDialogCancel>Cancelar</AlertDialogCancel>
                        <AlertDialogAction onClick={onRestart}>Reiniciar votación</AlertDialogAction>
                      </AlertDialogFooter>
                    </AlertDialogContent>
                  </AlertDialog>
                )}
              </>
            )}
          </div>
        </div>
      </CardHeader>
      {item.status === 'CLOSED' && result && (
        <CardContent>
          <div className="space-y-1">
            {result.optionCounts.map((c) => {
              const barColor = item.type === 'POSITION'
                ? (c.optionId === result.winnerOptionId ? getColor(c.color).bar : 'bg-muted-foreground/30')
                : getColor(c.color).bar;
              return (
                <div key={c.optionId} className="flex items-center gap-2 text-sm">
                  <span className="w-24 truncate font-medium">{c.label}</span>
                  <div className="flex-1 bg-muted rounded-full h-2 overflow-hidden">
                    <div
                      className={`h-full rounded-full ${barColor}`}
                      style={{ width: `${c.percentage}%` }}
                    />
                  </div>
                  <span className="w-16 text-right text-muted-foreground">
                    {c.voteCount} ({c.percentage.toFixed(0)}%)
                  </span>
                </div>
              );
            })}
            <p className="text-xs text-muted-foreground mt-1">Total: {result.totalVotesCast} votos</p>
            {result.hasTie && result.tieBehavior === 'CHAIR_CASTING_VOTE' && !result.declaredWinnerId && (
              <div className="mt-3 p-3 rounded-md bg-yellow-50 border border-yellow-200 space-y-2">
                <p className="text-sm font-medium text-yellow-800">⚖️ Empate — El presidente debe decidir</p>
                <div className="flex gap-2">
                  <Button
                    size="sm"
                    variant="outline"
                    className="border-green-500 text-green-700 hover:bg-green-50"
                    onClick={async () => {
                      const affOption = result.optionCounts.find((c) => c.isAffirmative);
                      if (affOption) {
                        try {
                          await declareResolutionResult(gatheringId, item.id, affOption.optionId);
                          queryClient.invalidateQueries({ queryKey: ['item-result', gatheringId, item.id] });
                          toast({ title: 'Resolución declarada: Aprobada' });
                        } catch { toast({ title: 'Error al declarar resultado', variant: 'destructive' }); }
                      }
                    }}
                  >
                    Declarar aprobada
                  </Button>
                  <Button
                    size="sm"
                    variant="outline"
                    className="border-red-400 text-red-700 hover:bg-red-50"
                    onClick={async () => {
                      const negOption = result.optionCounts.find((c) => !c.isAffirmative);
                      if (negOption) {
                        try {
                          await declareResolutionResult(gatheringId, item.id, negOption.optionId);
                          queryClient.invalidateQueries({ queryKey: ['item-result', gatheringId, item.id] });
                          toast({ title: 'Resolución declarada: No aprobada' });
                        } catch { toast({ title: 'Error al declarar resultado', variant: 'destructive' }); }
                      }
                    }}
                  >
                    Declarar no aprobada
                  </Button>
                </div>
              </div>
            )}
            {result.hasTie && result.tieBehavior === 'FORCE_REVOTE' && (
              <p className="text-sm font-medium text-yellow-700 mt-2">⚖️ Empate — Se requiere nueva votación (usar "Reiniciar")</p>
            )}
            {result.hasTie && result.tieBehavior === 'TABLE_MOTION' && (
              <p className="text-sm font-medium text-muted-foreground mt-2">⚖️ Empate — Moción postergada</p>
            )}
          </div>
        </CardContent>
      )}
    </Card>
  );
}
