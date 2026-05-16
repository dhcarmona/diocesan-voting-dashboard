import { useState } from 'react';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { Link } from 'react-router-dom';
import { getVoters, addVoter, removeVoter, advanceToCheckIn } from '@/api/gatherings';
import type { Gathering } from '@/types';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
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
import { UserPlus, Trash2, Play, Printer } from 'lucide-react';

interface SetupTabProps {
  gathering: Gathering;
  onUpdate: () => void;
}

export function SetupTab({ gathering, onUpdate }: SetupTabProps) {
  const queryClient = useQueryClient();
  const [fullName, setFullName] = useState('');

  const { data: voters = [] } = useQuery({
    queryKey: ['voters', gathering.id],
    queryFn: () => getVoters(gathering.id),
  });

  const addMutation = useMutation({
    mutationFn: (name: string) => addVoter(gathering.id, name),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['voters', gathering.id] });
      setFullName('');
      toast({ title: 'Delegado agregado' });
    },
    onError: () => toast({ title: 'Error al agregar delegado', variant: 'destructive' }),
  });

  const removeMutation = useMutation({
    mutationFn: (voterId: number) => removeVoter(gathering.id, voterId),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['voters', gathering.id] });
      toast({ title: 'Delegado eliminado' });
    },
    onError: () => toast({ title: 'Error al eliminar delegado', variant: 'destructive' }),
  });

  async function handleAdvanceToCheckIn() {
    try {
      await advanceToCheckIn(gathering.id);
      toast({ title: 'Avanzado a check-in' });
      onUpdate();
    } catch {
      toast({ title: 'Error al avanzar a check-in', variant: 'destructive' });
    }
  }

  function handleAdd(e: React.FormEvent) {
    e.preventDefault();
    if (fullName.trim()) addMutation.mutate(fullName.trim());
  }

  return (
    <div className="space-y-6 mt-4">
      {gathering.status === 'SETUP' && (
        <Card>
          <CardHeader>
            <CardTitle className="text-base">Agregar delegado</CardTitle>
          </CardHeader>
          <CardContent>
            <form onSubmit={handleAdd} className="flex gap-2">
              <div className="flex-1">
                <Label htmlFor="fullName" className="sr-only">Nombre completo</Label>
                <Input
                  id="fullName"
                  placeholder="Nombre completo"
                  value={fullName}
                  onChange={(e) => setFullName(e.target.value)}
                  required
                />
              </div>
              <Button type="submit" disabled={addMutation.isPending}>
                <UserPlus className="h-4 w-4 mr-1" />
                Agregar
              </Button>
            </form>
          </CardContent>
        </Card>
      )}

      <Card>
        <CardHeader>
          <div className="flex items-center justify-between">
            <CardTitle className="text-base">Delegados registrados ({voters.length})</CardTitle>
            {voters.length > 0 && (
              <Link to={`/admin/gatherings/${gathering.id}/cards`}>
                <Button variant="outline" size="sm">
                  <Printer className="h-4 w-4 mr-1" />
                  Imprimir tarjetas
                </Button>
              </Link>
            )}
          </div>
        </CardHeader>
        <CardContent>
          {voters.length === 0 && (
            <p className="text-sm text-muted-foreground text-center py-4">Sin delegados registrados.</p>
          )}
          <ul className="space-y-2">
            {voters.map((v) => (
              <li key={v.id} className="flex items-center justify-between border rounded-md px-3 py-2 text-sm">
                <div>
                  <span className="font-medium">{v.fullName}</span>
                  <span className="ml-3 text-xs text-muted-foreground font-mono">
                    Token: {v.token} · Código: {v.backupCode}
                  </span>
                </div>
                {gathering.status === 'SETUP' && (
                  <AlertDialog>
                    <AlertDialogTrigger asChild>
                      <Button variant="ghost" size="icon" className="h-7 w-7">
                        <Trash2 className="h-4 w-4 text-destructive" />
                      </Button>
                    </AlertDialogTrigger>
                    <AlertDialogContent>
                      <AlertDialogHeader>
                        <AlertDialogTitle>¿Eliminar delegado?</AlertDialogTitle>
                        <AlertDialogDescription>
                          Se eliminará a {v.fullName} del registro. Esta acción no se puede deshacer.
                        </AlertDialogDescription>
                      </AlertDialogHeader>
                      <AlertDialogFooter>
                        <AlertDialogCancel>Cancelar</AlertDialogCancel>
                        <AlertDialogAction onClick={() => removeMutation.mutate(v.id)}>
                          Eliminar
                        </AlertDialogAction>
                      </AlertDialogFooter>
                    </AlertDialogContent>
                  </AlertDialog>
                )}
              </li>
            ))}
          </ul>
        </CardContent>
      </Card>

      {gathering.status === 'SETUP' && voters.length > 0 && (
        <AlertDialog>
          <AlertDialogTrigger asChild>
            <Button className="w-full">
              <Play className="h-4 w-4 mr-1" />
              Avanzar a check-in
            </Button>
          </AlertDialogTrigger>
          <AlertDialogContent>
            <AlertDialogHeader>
              <AlertDialogTitle>¿Avanzar a check-in?</AlertDialogTitle>
              <AlertDialogDescription>
                Se iniciará la fase de check-in con {voters.length} delegados registrados. Ya no se podrán agregar ni eliminar delegados.
              </AlertDialogDescription>
            </AlertDialogHeader>
            <AlertDialogFooter>
              <AlertDialogCancel>Cancelar</AlertDialogCancel>
              <AlertDialogAction onClick={handleAdvanceToCheckIn}>Avanzar a check-in</AlertDialogAction>
            </AlertDialogFooter>
          </AlertDialogContent>
        </AlertDialog>
      )}
    </div>
  );
}
