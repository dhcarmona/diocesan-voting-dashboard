import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { checkInWithCode } from '@/api/vote';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import { toast } from '@/components/ui/use-toast';
import { Vote } from 'lucide-react';

export function VoterEntryPage() {
  const navigate = useNavigate();
  const [mode, setMode] = useState<'token' | 'code'>('token');
  const [token, setToken] = useState('');
  const [code, setCode] = useState('');
  const [loading, setLoading] = useState(false);
  const [successMsg, setSuccessMsg] = useState<string | null>(null);

  async function handleTokenSubmit(e: React.FormEvent) {
    e.preventDefault();
    if (!token.trim()) return;
    navigate(`/vote/${token.trim()}`);
  }

  async function handleCodeSubmit(e: React.FormEvent) {
    e.preventDefault();
    setLoading(true);
    try {
      const voter = await checkInWithCode(code.trim());
      setSuccessMsg(`¡Has ingresado correctamente, ${voter.fullName}! Espera las instrucciones de la sesión.`);
    } catch {
      toast({ title: 'Código incorrecto o ya utilizado', variant: 'destructive' });
    } finally {
      setLoading(false);
    }
  }

  if (successMsg) {
    return (
      <div className="min-h-screen flex items-center justify-center bg-muted p-4">
        <Card className="w-full max-w-sm text-center">
          <CardContent className="pt-8 pb-8">
            <Vote className="h-12 w-12 text-green-500 mx-auto mb-4" />
            <p className="text-lg font-medium">{successMsg}</p>
          </CardContent>
        </Card>
      </div>
    );
  }

  return (
    <div className="min-h-screen flex items-center justify-center bg-muted p-4">
      <Card className="w-full max-w-sm">
        <CardHeader className="text-center">
          <Vote className="h-8 w-8 text-primary mx-auto mb-1" />
          <CardTitle>Ingreso a la sesión</CardTitle>
        </CardHeader>
        <CardContent className="space-y-4">
          <div className="flex gap-2">
            <Button
              variant={mode === 'token' ? 'default' : 'outline'}
              className="flex-1"
              onClick={() => setMode('token')}
            >
              Enlace/Token
            </Button>
            <Button
              variant={mode === 'code' ? 'default' : 'outline'}
              className="flex-1"
              onClick={() => setMode('code')}
            >
              Código de respaldo
            </Button>
          </div>

          {mode === 'token' ? (
            <form onSubmit={handleTokenSubmit} className="space-y-4">
              <div className="space-y-2">
                <Label htmlFor="token">Token de acceso</Label>
                <Input
                  id="token"
                  value={token}
                  onChange={(e) => setToken(e.target.value)}
                  placeholder="Ingresa tu token"
                  required
                  autoFocus
                />
              </div>
              <Button type="submit" className="w-full">Ingresar</Button>
            </form>
          ) : (
            <form onSubmit={handleCodeSubmit} className="space-y-4">
              <div className="space-y-2">
                <Label htmlFor="code">Código de respaldo</Label>
                <Input
                  id="code"
                  value={code}
                  onChange={(e) => setCode(e.target.value)}
                  placeholder="Ingresa tu código"
                  required
                  autoFocus
                />
              </div>
              <Button type="submit" className="w-full" disabled={loading}>
                {loading ? 'Verificando...' : 'Ingresar'}
              </Button>
            </form>
          )}
        </CardContent>
      </Card>
    </div>
  );
}
