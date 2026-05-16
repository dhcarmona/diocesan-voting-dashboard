import { Badge } from '@/components/ui/badge';
import type { Gathering, VotingItem } from '@/types';

type Status = Gathering['status'] | VotingItem['status'];

const labels: Record<Status, string> = {
  SETUP: 'Configuración',
  OPEN: 'Abierta',
  CLOSED: 'Cerrada',
  PENDING: 'Pendiente',
};

const variants: Record<Status, 'default' | 'success' | 'secondary' | 'warning'> = {
  SETUP: 'secondary',
  OPEN: 'success',
  CLOSED: 'secondary',
  PENDING: 'warning',
};

interface StatusBadgeProps {
  status: Status;
}

export function StatusBadge({ status }: StatusBadgeProps) {
  return <Badge variant={variants[status]}>{labels[status]}</Badge>;
}
