import { useQuery } from '@tanstack/react-query';
import { Link } from 'react-router-dom';
import { getGatherings } from '@/api/gatherings';
import { Button } from '@/components/ui/button';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import { StatusBadge } from '@/components/StatusBadge';
import { Plus, ChevronRight } from 'lucide-react';
import { useState } from 'react';
import { createGathering } from '@/api/gatherings';
import { Dialog, DialogContent, DialogHeader, DialogTitle, DialogTrigger } from '@/components/ui/dialog';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import { toast } from '@/components/ui/use-toast';

export function GatheringsListPage() {
  const { data: gatherings = [], refetch } = useQuery({
    queryKey: ['gatherings'],
    queryFn: getGatherings,
  });

  const [open, setOpen] = useState(false);
  const [name, setName] = useState('');
  const [date, setDate] = useState('');
  const [threshold, setThreshold] = useState(50);
  const [creating, setCreating] = useState(false);

  async function handleCreate(e: React.FormEvent) {
    e.preventDefault();
    setCreating(true);
    try {
      await createGathering({ name, date, attendanceQuorumPct: threshold });
      toast({ title: 'Asamblea creada' });
      setOpen(false);
      setName('');
      setDate('');
      setThreshold(50);
      refetch();
    } catch (err) {
      console.error('Error al crear asamblea:', err);
      toast({ title: 'Error al crear asamblea', variant: 'destructive' });
    } finally {
      setCreating(false);
    }
  }

  return (
    <div className="space-y-4">
      <div className="flex items-center justify-between">
        <h1 className="text-2xl font-bold">Asambleas</h1>
        <Dialog open={open} onOpenChange={setOpen}>
          <DialogTrigger asChild>
            <Button>
              <Plus className="h-4 w-4 mr-1" />
              Nueva asamblea
            </Button>
          </DialogTrigger>
          <DialogContent>
            <DialogHeader>
              <DialogTitle>Nueva asamblea</DialogTitle>
            </DialogHeader>
            <form onSubmit={handleCreate} className="space-y-4">
              <div className="space-y-2">
                <Label htmlFor="name">Nombre</Label>
                <Input id="name" value={name} onChange={(e) => setName(e.target.value)} required />
              </div>
              <div className="space-y-2">
                <Label htmlFor="date">Fecha</Label>
                <Input id="date" type="date" value={date} onChange={(e) => setDate(e.target.value)} required />
              </div>
              <div className="space-y-2">
                <Label htmlFor="threshold">Umbral de quórum (%)</Label>
                <Input
                  id="threshold"
                  type="number"
                  min={1}
                  max={100}
                  value={threshold}
                  onChange={(e) => setThreshold(Number(e.target.value))}
                  required
                />
              </div>
              <Button type="submit" className="w-full" disabled={creating}>
                {creating ? 'Creando...' : 'Crear'}
              </Button>
            </form>
          </DialogContent>
        </Dialog>
      </div>

      {gatherings.length === 0 && (
        <p className="text-muted-foreground text-center py-8">No hay asambleas registradas.</p>
      )}

      <div className="grid gap-3">
        {gatherings.map((g) => (
          <Link key={g.id} to={`/admin/gatherings/${g.id}`}>
            <Card className="hover:shadow-md transition-shadow cursor-pointer">
              <CardHeader className="pb-2">
                <div className="flex items-center justify-between">
                  <CardTitle className="text-base">{g.name}</CardTitle>
                  <div className="flex items-center gap-2">
                    <StatusBadge status={g.status} />
                    <ChevronRight className="h-4 w-4 text-muted-foreground" />
                  </div>
                </div>
              </CardHeader>
              <CardContent>
                <p className="text-sm text-muted-foreground">{g.date}</p>
              </CardContent>
            </Card>
          </Link>
        ))}
      </div>
    </div>
  );
}
