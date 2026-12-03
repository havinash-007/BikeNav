import { Clock3, Flag, Gauge } from 'lucide-react';
import { formatDistance, formatDuration, formatEta, formatSpeed } from '../lib/format';
import type { RemoteState } from '../protocol/types';

export function JourneyMetrics({ state }: { state: RemoteState }) {
  return (
    <section className="metrics-grid" aria-label="Ride progress">
      <div className="speed-card">
        <div className="metric-label"><Gauge size={18} aria-hidden="true" /> Speed</div>
        <p className="speed-value">{formatSpeed(state.speedMetersPerSecond)}</p>
        <p className="speed-unit">km/h</p>
      </div>
      <div className="journey-card">
        <div className="journey-metric">
          <span className="metric-label"><Flag size={17} aria-hidden="true" /> Remaining</span>
          <strong>{formatDistance(state.distanceRemainingMeters)}</strong>
        </div>
        <div className="journey-metric">
          <span className="metric-label"><Clock3 size={17} aria-hidden="true" /> Time left</span>
          <strong>{formatDuration(state.durationRemainingSeconds)}</strong>
        </div>
        <div className="journey-metric eta-metric">
          <span>ETA</span>
          <strong>{formatEta(state.etaEpochMillis)}</strong>
        </div>
      </div>
    </section>
  );
}
