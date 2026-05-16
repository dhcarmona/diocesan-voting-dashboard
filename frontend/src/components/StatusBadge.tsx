import { Badge } from '@/components/ui/badge';
import type { Gathering, VotingItem } from '@/types';

type Status = Gathering['status'] | VotingItem['status'];

const labels: Record<Status, string> = {
  SETUP: 'Configuración',
  CHECK_IN: 'Check-in',
  IN_SESSION: 'En sesión',
  OPEN: 'Abierto',
  CLOSED: 'Cerrado',
  PENDING: 'Pendiente',
};

const variants: Record<Status, 'default' | 'success' | 'secondary' | 'warning'> = {
  SETUP: 'secondary',
  CHECK_IN: 'warning',
  IN_SESSION: 'success',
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
