import {
  createContext,
  useContext,
  useEffect,
  useRef,
  useState,
  type ReactNode,
} from 'react';
import { Client } from '@stomp/stompjs';
import SockJS from 'sockjs-client';
import type { GatheringEvent } from '@/types';
import { useAuth } from '@/contexts/AuthContext';

interface WebSocketContextValue {
  subscribe: (gatheringId: number, handler: (event: GatheringEvent) => void) => () => void;
}

const WebSocketContext = createContext<WebSocketContextValue>({
  subscribe: () => () => {},
});

export function WebSocketProvider({ children }: { children: ReactNode }) {
  const { isAuthenticated } = useAuth();
  const clientRef = useRef<Client | null>(null);
  const handlersRef = useRef<Map<number, Set<(e: GatheringEvent) => void>>>(new Map());
  const [connected, setConnected] = useState(false);

  useEffect(() => {
    if (!isAuthenticated) {
      clientRef.current?.deactivate();
      clientRef.current = null;
      setConnected(false);
      return;
    }

    const stompClient = new Client({
      webSocketFactory: () => new SockJS('/ws'),
      reconnectDelay: 5000,
      onConnect: () => setConnected(true),
      onDisconnect: () => setConnected(false),
    });

    stompClient.activate();
    clientRef.current = stompClient;

    return () => {
      stompClient.deactivate();
    };
  }, [isAuthenticated]);

  const subscribe = (gatheringId: number, handler: (event: GatheringEvent) => void) => {
    if (!handlersRef.current.has(gatheringId)) {
      handlersRef.current.set(gatheringId, new Set());
    }
    handlersRef.current.get(gatheringId)!.add(handler);

    let stompSub: { unsubscribe: () => void } | null = null;

    const setupSub = () => {
      if (clientRef.current?.connected) {
        stompSub = clientRef.current.subscribe(
          `/topic/gathering/${gatheringId}`,
          (msg) => {
            const event: GatheringEvent = JSON.parse(msg.body);
            handlersRef.current.get(gatheringId)?.forEach((h) => h(event));
          }
        );
      }
    };

    if (connected) {
      setupSub();
    } else {
      const prevOnConnect = clientRef.current?.onConnect;
      if (clientRef.current) {
        clientRef.current.onConnect = (frame) => {
          prevOnConnect?.(frame);
          setupSub();
        };
      }
    }

    return () => {
      handlersRef.current.get(gatheringId)?.delete(handler);
      stompSub?.unsubscribe();
    };
  };

  return (
    <WebSocketContext.Provider value={{ subscribe }}>
      {children}
    </WebSocketContext.Provider>
  );
}

export function useWebSocket() {
  return useContext(WebSocketContext);
}
