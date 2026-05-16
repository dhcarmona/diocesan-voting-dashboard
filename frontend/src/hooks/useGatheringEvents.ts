import { useEffect, useCallback } from 'react';
import { useWebSocket } from '@/contexts/WebSocketContext';
import type { GatheringEvent } from '@/types';

export function useGatheringEvents(
  gatheringId: number | undefined,
  handler: (event: GatheringEvent) => void
) {
  const { subscribe } = useWebSocket();
  const stableHandler = useCallback(handler, [handler]);

  useEffect(() => {
    if (!gatheringId) return;
    const unsub = subscribe(gatheringId, stableHandler);
    return unsub;
  }, [gatheringId, subscribe, stableHandler]);
}
