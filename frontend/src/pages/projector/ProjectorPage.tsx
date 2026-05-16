import { useEffect, useState, useCallback } from 'react';
import { useParams } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { getProjectorState } from '@/api/gatherings';
import { useGatheringEvents } from '@/hooks/useGatheringEvents';
import type { ProjectorState, VotingItemResult } from '@/types';
import { Progress } from '@/components/ui/progress';

export function ProjectorPage() {
  const { id } = useParams<{ id: string }>();
  const gatheringId = Number(id);
  const [projector, setProjector] = useState<ProjectorState | null>(null);
  const [lastResult, setLastResult] = useState<VotingItemResult | null>(null);

  const { data, refetch } = useQuery({
    queryKey: ['projector', gatheringId],
    queryFn: () => getProjectorState(gatheringId),
    enabled: !!gatheringId,
    refetchInterval: 10000,
  });

  useEffect(() => {
    if (data) setProjector(data as ProjectorState);
  }, [data]);

  const handleEvent = useCallback(async () => {
    const result = await refetch();
    if (result.data) setProjector(result.data as ProjectorState);
  }, [refetch]);

  useGatheringEvents(gatheringId, handleEvent);

  useEffect(() => {
    document.title = 'Proyector | Episcovoto';
  }, []);

  useEffect(() => {
    if (projector?.lastClosedResult) {
      setLastResult(projector.lastClosedResult);
    }
  }, [projector?.lastClosedResult]);

  if (!projector) {
    return (
      <div className="min-h-screen flex items-center justify-center bg-black text-white">
        <img src="/logo.svg" alt="Episcovoto" className="h-12 w-auto mx-auto mb-4 animate-pulse" />
      </div>
    );
  }

  const { gathering, quorumStatus, currentOpenItem } = projector;
  const attendancePct = quorumStatus.registered > 0
    ? Math.round((quorumStatus.present / quorumStatus.registered) * 100)
    : 0;

  return (
    <div className="min-h-screen bg-gray-950 text-white p-8 flex flex-col gap-8">
      {/* Header */}
      <div className="flex items-center justify-between">
        <div>
          <h1 className="text-3xl font-bold">{gathering.name}</h1>
          <p className="text-gray-400 text-lg">{gathering.date}</p>
        </div>
        <div className="flex items-center gap-2">
          <img src="/logo.svg" alt="Episcovoto" className="h-10 w-auto" />
          <span className="text-2xl font-semibold text-blue-400">Episcovoto</span>
        </div>
      </div>

      {/* Quorum */}
      <div className="bg-gray-900 rounded-2xl p-6 space-y-3">
        <div className="flex justify-between items-baseline">
          <span className="text-xl font-semibold">Quórum</span>
          <span className={`text-2xl font-bold ${quorumStatus.quorumReached ? 'text-green-400' : 'text-red-400'}`}>
            {quorumStatus.present} / {quorumStatus.registered} ({attendancePct}%)
          </span>
        </div>
        <Progress
          value={attendancePct}
          className={`h-4 ${quorumStatus.quorumReached ? '[&>div]:bg-green-400' : '[&>div]:bg-red-400'}`}
        />
        <p className="text-center text-sm text-gray-400">
          {quorumStatus.quorumReached ? '✓ Quórum alcanzado' : 'Quórum no alcanzado'}
        </p>
      </div>

      {/* Active vote */}
      {currentOpenItem ? (
        <div className="bg-gray-900 rounded-2xl p-6 flex-1">
          <p className="text-sm text-blue-400 uppercase tracking-wider mb-2">Votación en curso</p>
          <h2 className="text-3xl font-bold mb-2">{currentOpenItem.title}</h2>
          {currentOpenItem.bodyText && (
            <p className="text-gray-400 text-lg">{currentOpenItem.bodyText}</p>
          )}
          <div className="mt-6 grid grid-cols-2 gap-4">
            {currentOpenItem.options.map((opt) => (
              <div key={opt.id} className={`rounded-xl p-4 text-center text-xl font-semibold ${opt.isAffirmative ? 'bg-green-900/50 border border-green-600' : 'bg-red-900/50 border border-red-600'}`}>
                {opt.label}
              </div>
            ))}
          </div>
        </div>
      ) : lastResult ? (
        <ResultPanel result={lastResult} />
      ) : (
        <div className="flex-1 flex items-center justify-center bg-gray-900 rounded-2xl">
          <p className="text-gray-500 text-2xl">Esperando siguiente votación...</p>
        </div>
      )}
    </div>
  );
}

function ResultPanel({ result }: { result: VotingItemResult }) {
  return (
    <div className="bg-gray-900 rounded-2xl p-6 flex-1">
      <p className="text-sm text-gray-400 uppercase tracking-wider mb-2">Resultado</p>
      <h2 className="text-2xl font-bold mb-1">{result.title}</h2>
      <p className={`text-lg font-semibold mb-4 ${result.passed ? 'text-green-400' : 'text-red-400'}`}>
        {result.passed ? '✓ Aprobado' : '✗ No aprobado'} — {result.totalVotesCast} votos
      </p>
      <div className="space-y-3">
        {result.optionCounts.map((c) => (
          <div key={c.optionId}>
            <div className="flex justify-between mb-1">
              <span className="text-lg">{c.label}</span>
              <span className="text-lg font-semibold">{c.voteCount} ({c.percentage.toFixed(0)}%)</span>
            </div>
            <div className="h-6 bg-gray-800 rounded-full overflow-hidden">
              <div
                className={`h-full rounded-full transition-all duration-700 ${c.isAffirmative ? 'bg-green-500' : 'bg-red-500'}`}
                style={{ width: `${c.percentage}%` }}
              />
            </div>
          </div>
        ))}
      </div>
    </div>
  );
}
