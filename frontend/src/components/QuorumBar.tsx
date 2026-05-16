import { Progress } from '@/components/ui/progress';
import type { QuorumStatus } from '@/types';

interface QuorumBarProps {
  quorum: QuorumStatus;
}

export function QuorumBar({ quorum }: QuorumBarProps) {
  const pct = Math.round(quorum.quorumPct * 100);
  const threshold = 50;

  return (
    <div className="space-y-1">
      <div className="flex justify-between text-sm">
        <span className="text-muted-foreground">
          Presentes: {quorum.present} / {quorum.registered}
        </span>
        <span className={quorum.quorumReached ? 'text-green-600 font-medium' : 'text-red-500 font-medium'}>
          {pct}% {quorum.quorumReached ? '✓ Quórum alcanzado' : `(mínimo ${threshold}%)`}
        </span>
      </div>
      <Progress
        value={pct}
        className={quorum.quorumReached ? '[&>div]:bg-green-500' : '[&>div]:bg-red-400'}
      />
    </div>
  );
}
