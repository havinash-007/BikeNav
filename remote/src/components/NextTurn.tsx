import { CornerUpRight, Navigation2 } from 'lucide-react';
import { formatDistance } from '../lib/format';

interface NextTurnProps {
  instruction: string;
  distanceMeters: number | null;
  locationAvailable: boolean;
}

export function NextTurn({ instruction, distanceMeters, locationAvailable }: NextTurnProps) {
  return (
    <section className="next-turn" aria-labelledby="next-turn-title">
      <div className="next-turn-label">
        <Navigation2 size={20} aria-hidden="true" />
        <h2 id="next-turn-title">Next turn</h2>
      </div>
      <div className="next-turn-main">
        <CornerUpRight className="turn-icon" size={52} strokeWidth={1.8} aria-hidden="true" />
        <div>
          <p className="turn-distance">{formatDistance(distanceMeters)}</p>
          <p className="turn-instruction">{instruction || 'Follow the highlighted route'}</p>
        </div>
      </div>
      {!locationAvailable && <p className="location-warning">Waiting for the Realme’s location…</p>}
    </section>
  );
}
