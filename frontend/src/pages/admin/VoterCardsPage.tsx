import { useParams, Link } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { getGathering, getVoters } from '@/api/gatherings';
import { getPublicBaseUrl } from '@/api/config';
import { QRCodeSVG } from 'qrcode.react';
import { Button } from '@/components/ui/button';
import { ChevronLeft, Printer } from 'lucide-react';

export function VoterCardsPage() {
  const { id } = useParams<{ id: string }>();
  const gatheringId = Number(id);

  const { data: gathering, isLoading: loadingGathering } = useQuery({
    queryKey: ['gathering', gatheringId],
    queryFn: () => getGathering(gatheringId),
    enabled: !!gatheringId,
  });

  const { data: voters = [], isLoading: loadingVoters } = useQuery({
    queryKey: ['voters', gatheringId],
    queryFn: () => getVoters(gatheringId),
    enabled: !!gatheringId,
  });

  const { data: baseUrl = window.location.origin } = useQuery({
    queryKey: ['publicBaseUrl'],
    queryFn: getPublicBaseUrl,
    staleTime: Infinity,
  });

  if (loadingGathering || loadingVoters) {
    return <div className="text-center py-8">Cargando...</div>;
  }

  if (!gathering) {
    return <div className="text-center py-8 text-muted-foreground">Asamblea no encontrada.</div>;
  }

  if (gathering.status !== 'SETUP') {
    return (
      <div className="text-center py-8 text-muted-foreground">
        <p>Las tarjetas solo se pueden imprimir durante la fase de configuración.</p>
        <Link to={`/admin/gatherings/${gatheringId}`}>
          <Button variant="outline" className="mt-4">Volver</Button>
        </Link>
      </div>
    );
  }

  if (voters.length === 0) {
    return (
      <div className="text-center py-8 text-muted-foreground">
        <p>No hay delegados registrados aún.</p>
        <Link to={`/admin/gatherings/${gatheringId}`}>
          <Button variant="outline" className="mt-4">Volver</Button>
        </Link>
      </div>
    );
  }

  return (
    <>
      {/* Toolbar — hidden when printing */}
      <div className="print:hidden flex items-center gap-3 p-4 border-b bg-background">
        <Link to={`/admin/gatherings/${gatheringId}`}>
          <Button variant="ghost" size="sm">
            <ChevronLeft className="h-4 w-4 mr-1" />
            Volver
          </Button>
        </Link>
        <div className="flex-1">
          <h1 className="font-semibold">{gathering.name}</h1>
          <p className="text-sm text-muted-foreground">{voters.length} tarjetas</p>
        </div>
        <Button onClick={() => window.print()}>
          <Printer className="h-4 w-4 mr-1" />
          Imprimir
        </Button>
      </div>

      {/* Cards grid */}
      <div className="cards-grid p-4 print:p-0">
        {voters.map((voter) => {
          const voteUrl = `${baseUrl}/vote/${voter.token}`;
          return (
            <div key={voter.id} className="voter-card">
              <div className="voter-card-header">
                <span className="gathering-name">{gathering.name}</span>
                <span className="gathering-date">{gathering.date}</span>
              </div>
              <div className="voter-card-body">
                <QRCodeSVG value={voteUrl} size={120} level="M" />
                <div className="voter-card-info">
                  <p className="voter-name">{voter.fullName}</p>
                  <p className="backup-label">Código de respaldo</p>
                  <p className="backup-code">{voter.backupCode}</p>
                </div>
              </div>
            </div>
          );
        })}
      </div>

      <style>{`
        .cards-grid {
          display: grid;
          grid-template-columns: repeat(2, 1fr);
          gap: 16px;
        }

        .voter-card {
          border: 1px solid #d1d5db;
          border-radius: 8px;
          padding: 16px;
          font-family: sans-serif;
          break-inside: avoid;
          page-break-inside: avoid;
        }

        .voter-card-header {
          display: flex;
          justify-content: space-between;
          align-items: baseline;
          margin-bottom: 12px;
          padding-bottom: 8px;
          border-bottom: 1px solid #e5e7eb;
        }

        .gathering-name {
          font-size: 13px;
          font-weight: 600;
          color: #111827;
        }

        .gathering-date {
          font-size: 11px;
          color: #6b7280;
        }

        .voter-card-body {
          display: flex;
          gap: 16px;
          align-items: center;
        }

        .voter-card-info {
          flex: 1;
        }

        .voter-name {
          font-size: 15px;
          font-weight: 700;
          color: #111827;
          margin-bottom: 12px;
          line-height: 1.3;
        }

        .backup-label {
          font-size: 10px;
          text-transform: uppercase;
          letter-spacing: 0.05em;
          color: #6b7280;
          margin-bottom: 2px;
        }

        .backup-code {
          font-size: 18px;
          font-weight: 700;
          font-family: monospace;
          color: #111827;
          letter-spacing: 0.1em;
        }

        @media print {
          .cards-grid {
            gap: 8px;
            padding: 0;
          }

          .voter-card {
            border: 1px solid #000;
            border-radius: 4px;
            padding: 12px;
          }
        }
      `}</style>
    </>
  );
}
