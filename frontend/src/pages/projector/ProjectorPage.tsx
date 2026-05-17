import { useEffect, useState, useCallback } from 'react';
import { useParams } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { getProjectorState } from '@/api/gatherings';
import { useGatheringEvents } from '@/hooks/useGatheringEvents';
import type { ProjectorState, VotingItemResult } from '@/types';
import { getOptionTileColor, getOptionBarColor, getOptionTextColor, getColor } from '@/lib/optionColors';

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

  const { gathering, quorumStatus, currentOpenItem, closedResults } = projector;
  const attendancePct = quorumStatus.registered > 0
    ? Math.round((quorumStatus.present / quorumStatus.registered) * 100)
    : 0;

  return (
    <div className="min-h-screen bg-gray-950 text-white p-8 flex flex-col gap-6">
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

      {/* Main area: left sidebar + main content */}
      <div className="flex gap-6 flex-1 min-h-0">
        {/* Left sidebar: quorum + history */}
        <div className="w-56 shrink-0 flex flex-col gap-4">
          {/* Quorum compact card */}
          <div className={`rounded-2xl p-4 border ${quorumStatus.quorumReached ? 'bg-green-950 border-green-700' : 'bg-red-950 border-red-700'}`}>
            <p className="text-xs text-gray-400 uppercase tracking-wider mb-1">Quórum</p>
            <p className={`text-2xl font-bold ${quorumStatus.quorumReached ? 'text-green-400' : 'text-red-400'}`}>
              {quorumStatus.quorumReached ? '✓ Alcanzado' : '✗ No alcanzado'}
            </p>
            <p className="text-sm text-gray-300 mt-1">
              {quorumStatus.present} / {quorumStatus.registered} ({attendancePct}%)
            </p>
          </div>

          {/* History */}
          {closedResults.length > 0 && (
            <div className="bg-gray-900 rounded-2xl px-4 py-4 flex flex-col gap-1 overflow-y-auto flex-1">
              <p className="text-xs text-gray-500 uppercase tracking-wider mb-2">Historial</p>
              {closedResults.map((r) => {
                const outcome = getOutcome(r);
                return (
                  <div key={r.itemId} className="border-t border-gray-800 first:border-0 pt-2 first:pt-0">
                    <p className="text-sm text-gray-300 leading-tight">{r.title}</p>
                    <span className={`text-sm font-semibold ${outcome.color}`}>{outcome.label}</span>
                  </div>
                );
              })}
            </div>
          )}
        </div>

        {/* Active vote or last result */}
        {currentOpenItem ? (
          <div className="bg-gray-900 rounded-2xl p-6 flex-1">
            <p className="text-sm text-blue-400 uppercase tracking-wider mb-2 text-center">Votación en curso</p>
            <h2 className="text-3xl font-bold mb-2 text-center">{currentOpenItem.title}</h2>
            {currentOpenItem.bodyText && (
              <p className="text-gray-400 text-lg text-center whitespace-pre-wrap">{currentOpenItem.bodyText}</p>
            )}
            <div className="mt-6 grid grid-cols-2 gap-4">
              {currentOpenItem.options.map((opt, i) => (
                <div key={opt.id} className={`rounded-xl p-4 text-center text-xl font-semibold ${opt.color ? getColor(opt.color).tile : getOptionTileColor(currentOpenItem.type, i)}`}>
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
    </div>
  );
}

function getWinnerIndex(result: VotingItemResult): number {
  if (result.hasTie) return -1;
  // Use the option with the most votes as the winner for all types
  let maxVotes = -1;
  let idx = -1;
  result.optionCounts.forEach((c, i) => {
    if (c.voteCount > maxVotes) { maxVotes = c.voteCount; idx = i; }
  });
  return idx;
}

function getOutcome(result: VotingItemResult): { label: string; color: string } {
  if (result.hasTie) {
    if (result.tieBehavior === 'TABLE_MOTION') return { label: '— Postergado', color: 'text-gray-400' };
    return { label: '— Empate', color: 'text-yellow-400' };
  }
  const winnerIndex = getWinnerIndex(result);
  if (winnerIndex === -1) return { label: '—', color: 'text-gray-400' };
  return {
    label: result.optionCounts[winnerIndex].label,
    color: result.optionCounts[winnerIndex].color
      ? getColor(result.optionCounts[winnerIndex].color).text
      : getOptionTextColor(result.type, winnerIndex),
  };
}

function ResultPanel({ result }: { result: VotingItemResult }) {
  const winnerIndex = getWinnerIndex(result);
  const winner = winnerIndex >= 0 ? result.optionCounts[winnerIndex] : null;

  return (
    <div className="bg-gray-900 rounded-2xl p-6 flex-1">
      <p className="text-sm text-gray-400 uppercase tracking-wider mb-2 text-center">Resultado</p>
      <h2 className="text-2xl font-bold mb-1 text-center">{result.title}</h2>
      {result.bodyText && (
        <p className="text-gray-400 text-base mb-2 text-center whitespace-pre-wrap">{result.bodyText}</p>
      )}
      {result.hasTie ? (
        <p className="text-lg font-semibold mb-4 text-center text-yellow-400">
          — Empate{result.tieBehavior === 'TABLE_MOTION' ? ' · Postergado' : ''} — {result.totalVotesCast} votos
        </p>
      ) : winner ? (
        <p className={`text-lg font-semibold mb-4 text-center ${winner.color ? getColor(winner.color).text : getOptionTextColor(result.type, winnerIndex)}`}>
          {winner.label} — {result.totalVotesCast} votos
        </p>
      ) : (
        <p className="text-lg font-semibold mb-4 text-center text-gray-400">{result.totalVotesCast} votos</p>
      )}
      <div className="space-y-3">
        {result.optionCounts.map((c, i) => (
          <div key={c.optionId}>
            <div className="flex justify-between mb-1">
              <span className={`text-lg ${i === winnerIndex ? `font-bold ${c.color ? getColor(c.color).text : getOptionTextColor(result.type, i)}` : 'text-gray-300'}`}>{c.label}</span>
              <span className="text-lg font-semibold">{c.voteCount} ({c.percentage.toFixed(0)}%)</span>
            </div>
            <div className="h-6 bg-gray-800 rounded-full overflow-hidden">
              <div
                className={`h-full rounded-full transition-all duration-700 ${i === winnerIndex ? (c.color ? getColor(c.color).bar : getOptionBarColor(result.type, i)) : 'bg-gray-600'}`}
                style={{ width: `${c.percentage}%` }}
              />
            </div>
          </div>
        ))}
      </div>
    </div>
  );
}
