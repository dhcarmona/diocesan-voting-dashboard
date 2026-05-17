import { useEffect, useState, useRef } from 'react';
import { useParams } from 'react-router-dom';
import { checkInWithToken, getCurrentItem, castVote } from '@/api/vote';
import type { VoterSummaryResponse, VotingItem } from '@/types';
import { Button } from '@/components/ui/button';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import { toast } from '@/components/ui/use-toast';
import { CheckCircle, Clock } from 'lucide-react';
import { getColor, getDefaultColor } from '@/lib/optionColors';
import axios from 'axios';

type VoterState = 'LOADING' | 'WAITING' | 'VOTING' | 'VOTED' | 'ERROR';

export function VoterPage() {
  const { token } = useParams<{ token: string }>();
  const [voterState, setVoterState] = useState<VoterState>('LOADING');
  const [voter, setVoter] = useState<VoterSummaryResponse | null>(null);
  const [currentItem, setCurrentItem] = useState<VotingItem | null>(null);
  const [hasVoted, setHasVoted] = useState(false);
  const [selectedOption, setSelectedOption] = useState<number | null>(null);
  const [submitting, setSubmitting] = useState(false);
  const pollingRef = useRef<ReturnType<typeof setInterval> | null>(null);
  const votedItemIdRef = useRef<number | null>(null);
  const currentItemIdRef = useRef<number | null>(null);

  useEffect(() => {
    if (!token) {
      setVoterState('ERROR');
      return;
    }

    async function doCheckIn() {
      try {
        const v = await checkInWithToken(token!);
        setVoter(v);
        document.title = `${v.fullName} | Episcovoto`;
        setVoterState('WAITING');
        startPolling();
      } catch (err) {
        if (axios.isAxiosError(err) && err.response?.status === 409) {
          // Already checked in — treat as success
          setVoterState('WAITING');
          startPolling();
        } else {
          setVoterState('ERROR');
        }
      }
    }

    doCheckIn();

    return () => {
      if (pollingRef.current) clearInterval(pollingRef.current);
    };
  }, [token]);

  function startPolling() {
    pollingRef.current = setInterval(async () => {
      if (!token) return;
      try {
        const item = await getCurrentItem(token);
        if (item) {
          setCurrentItem(item);
          if (item.status === 'OPEN') {
            const isNewItem = item.id !== currentItemIdRef.current;
            currentItemIdRef.current = item.id;
            if (isNewItem) {
              // Fresh item — reset selection and voted state
              setHasVoted(false);
              setSelectedOption(null);
              votedItemIdRef.current = null;
              setVoterState('VOTING');
            } else if (item.id !== votedItemIdRef.current) {
              // Same item, still open, not yet voted — stay in VOTING without clearing selection
              setVoterState('VOTING');
            }
            // else: same item, already voted — stay in VOTED state
          } else {
            setVoterState('WAITING');
          }
        } else {
          setCurrentItem(null);
          setVoterState('WAITING');
        }
      } catch {
        // ignore polling errors
      }
    }, 3000);
  }

  async function handleVote() {
    if (!token || selectedOption === null) return;
    setSubmitting(true);
    try {
      await castVote(token, selectedOption);
      setHasVoted(true);
      votedItemIdRef.current = currentItem?.id ?? null;
      setVoterState('VOTED');
      toast({ title: 'Voto registrado exitosamente' });
    } catch {
      toast({ title: 'Error al registrar voto', variant: 'destructive' });
    } finally {
      setSubmitting(false);
    }
  }

  if (voterState === 'LOADING') {
    return (
      <div className="min-h-screen flex items-center justify-center bg-muted">
        <div className="text-center">
          <img src="/logo.svg" alt="Episcovoto" className="h-12 w-auto mx-auto mb-4 animate-pulse" />
          <p className="text-muted-foreground">Verificando acceso...</p>
        </div>
      </div>
    );
  }

  if (voterState === 'ERROR') {
    return (
      <div className="min-h-screen flex items-center justify-center bg-muted p-4">
        <Card className="w-full max-w-sm text-center">
          <CardContent className="pt-8 pb-8">
            <p className="text-lg font-medium text-destructive">Token inválido o expirado.</p>
            <p className="text-sm text-muted-foreground mt-2">Contacta al administrador de la sesión.</p>
          </CardContent>
        </Card>
      </div>
    );
  }

  return (
    <div className="min-h-screen flex items-center justify-center bg-muted p-4">
      <Card className="w-full max-w-md">
        <CardHeader className="text-center">
          <img src="/logo.svg" alt="Episcovoto" className="h-8 w-auto mx-auto mb-1" />
          {voter && <CardTitle className="text-base">Bienvenido, {voter.fullName}</CardTitle>}
        </CardHeader>
        <CardContent>
          {voterState === 'WAITING' && (
            <div className="text-center py-6">
              <Clock className="h-10 w-10 text-muted-foreground mx-auto mb-3" />
              <p className="text-muted-foreground">Esperando apertura de votación...</p>
            </div>
          )}

          {(voterState === 'VOTING' || voterState === 'VOTED') && currentItem && (
            <div className="space-y-4">
              <div>
                <h2 className="font-semibold text-lg">{currentItem.title}</h2>
                {currentItem.bodyText && (
                  <div className="mt-1">
                    <p className="text-sm text-muted-foreground line-clamp-2">{currentItem.bodyText}</p>
                    <p className="text-xs text-muted-foreground/70 italic mt-0.5">Ver texto completo en la pantalla del proyector.</p>
                  </div>
                )}
              </div>

              {voterState === 'VOTED' || hasVoted ? (
                <div className="text-center py-4">
                  <CheckCircle className="h-10 w-10 text-green-500 mx-auto mb-2" />
                  <p className="font-medium text-green-600">Voto registrado</p>
                </div>
              ) : (
                <div className="space-y-3">
                  {currentItem.options.map((opt, i) => {
                    const colorDef = getColor(opt.color ?? getDefaultColor(currentItem.type, i));
                    const isSelected = selectedOption === opt.id;
                    return (
                      <button
                        key={opt.id}
                        onClick={() => setSelectedOption(opt.id)}
                        className={`w-full text-left px-4 py-3 rounded-lg border-2 transition-colors flex items-center gap-3 ${
                          isSelected
                            ? `${colorDef.lightTile} font-medium`
                            : 'border-muted-foreground/20 hover:border-primary/50'
                        }`}
                      >
                        <span className={`w-3 h-3 rounded-full flex-shrink-0 ${colorDef.swatch}`} />
                        {opt.label}
                      </button>
                    );
                  })}
                  <Button
                    className="w-full mt-2"
                    disabled={selectedOption === null || submitting}
                    onClick={handleVote}
                  >
                    {submitting ? 'Enviando...' : 'Confirmar voto'}
                  </Button>
                </div>
              )}
            </div>
          )}
        </CardContent>
      </Card>
    </div>
  );
}
