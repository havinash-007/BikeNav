import { ChevronRight, History } from 'lucide-react';
import type { Destination } from '../protocol/types';

interface SavedDestinationsProps {
  destinations: Destination[];
  connected: boolean;
  onSelect: (id: string) => void;
}

export function SavedDestinations({ destinations, connected, onSelect }: SavedDestinationsProps) {
  if (destinations.length === 0) return null;

  return (
    <section className="panel saved-panel" aria-labelledby="recents-title">
      <div className="section-heading compact">
        <div className="heading-with-icon">
          <History size={20} aria-hidden="true" />
          <h2 id="recents-title">Saved recents</h2>
        </div>
        <span className="small-label">Offline capable</span>
      </div>
      <p className="section-description">Offline routing requires downloaded coverage on the Realme.</p>
      <div className="destination-list">
        {destinations.map((destination) => (
          <button
            type="button"
            className="destination-row"
            key={destination.id}
            onClick={() => onSelect(destination.id)}
            disabled={!connected}
          >
            <History className="destination-icon" size={19} aria-hidden="true" />
            <span className="destination-copy">
              <strong>{destination.name}</strong>
              <span>{destination.address}</span>
            </span>
            <ChevronRight size={20} aria-hidden="true" />
          </button>
        ))}
      </div>
    </section>
  );
}
