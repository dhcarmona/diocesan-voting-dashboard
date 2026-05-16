import { useQuery } from '@tanstack/react-query';
import { useCallback } from 'react';
import { getVoters, getQuorumStatus } from '@/api/gatherings';
import { useGatheringEvents } from '@/hooks/useGatheringEvents';
import { QuorumBar } from '@/components/QuorumBar';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import { Badge } from '@/components/ui/badge';

interface CheckInTabProps {
  gatheringId: number;
}

export function CheckInTab({ gatheringId }: CheckInTabProps) {
  const { data: voters = [], refetch: refetchVoters } = useQuery({
    queryKey: ['voters', gatheringId],
    queryFn: () => getVoters(gatheringId),
    refetchInterval: 10000,
  });

  const { data: quorum, refetch: refetchQuorum } = useQuery({
    queryKey: ['quorum', gatheringId],
    queryFn: () => getQuorumStatus(gatheringId),
    refetchInterval: 10000,
  });

  const handleEvent = useCallback(() => {
    refetchVoters();
    refetchQuorum();
  }, [refetchVoters, refetchQuorum]);

  useGatheringEvents(gatheringId, handleEvent);

  const present = voters.filter((v) => v.present);
  const absent = voters.filter((v) => !v.present);

  return (
    <div className="space-y-4 mt-4">
      {quorum && (
        <Card>
          <CardContent className="pt-6">
            <QuorumBar quorum={quorum} />
          </CardContent>
        </Card>
      )}

      <div className="grid grid-cols-2 gap-4">
        <Card>
          <CardHeader className="pb-2">
            <CardTitle className="text-sm flex items-center gap-2">
              <Badge variant="success">Presentes ({present.length})</Badge>
            </CardTitle>
          </CardHeader>
          <CardContent>
            <ul className="space-y-1 text-sm">
              {present.map((v) => (
                <li key={v.id} className="py-0.5">{v.fullName}</li>
              ))}
            </ul>
          </CardContent>
        </Card>

        <Card>
          <CardHeader className="pb-2">
            <CardTitle className="text-sm flex items-center gap-2">
              <Badge variant="secondary">Ausentes ({absent.length})</Badge>
            </CardTitle>
          </CardHeader>
          <CardContent>
            <ul className="space-y-1 text-sm text-muted-foreground">
              {absent.map((v) => (
                <li key={v.id} className="py-0.5">{v.fullName}</li>
              ))}
            </ul>
          </CardContent>
        </Card>
      </div>
    </div>
  );
}
