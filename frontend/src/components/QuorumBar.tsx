import { Progress } from '@/components/ui/progress';
import type { QuorumStatus } from '@/types';

interface QuorumBarProps {
  quorum: QuorumStatus;
}

export function QuorumBar({ quorum }: QuorumBarProps) {
  const presentPct = quorum.registered > 0
    ? Math.round((quorum.present / quorum.registered) * 100)
    : 0;

  return (
    <div className="space-y-1">
      <div className="flex justify-between text-sm">
        <span className="text-muted-foreground">
          Presentes: {quorum.present} / {quorum.registered}
        </span>
        <span className={quorum.quorumReached ? 'text-green-600 font-medium' : 'text-red-500 font-medium'}>
          {presentPct}% {quorum.quorumReached ? '✓ Quórum alcanzado' : `(mínimo ${quorum.quorumPct}%)`}
        </span>
      </div>
      <Progress
        value={presentPct}
        className={quorum.quorumReached ? '[&>div]:bg-green-500' : '[&>div]:bg-red-400'}
      />
    </div>
  );
}
