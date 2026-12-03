import { Clock3, LoaderCircle, MapPin, Navigation, Route } from 'lucide-react';
import { formatDistance, formatDuration } from '../lib/format';
import type { Destination } from '../protocol/types';

interface RoutePreviewProps {
  destination: Destination;
  distanceMeters: number | null;
  durationSeconds: number | null;
  connected: boolean;
  pending: boolean;
  routeOrigin: string;
  onStart: () => void;
}

export function RoutePreview({
  destination,
  distanceMeters,
  durationSeconds,
  connected,
  pending,
  routeOrigin,
  onStart,
}: RoutePreviewProps) {
  return (
    <section className="route-preview" aria-labelledby="route-preview-title" aria-busy={pending}>
      <p className="eyebrow">Route preview</p>
      <h2 id="route-preview-title">{destination.name}</h2>
      <p className="preview-address"><MapPin size={17} aria-hidden="true" /> {destination.address}</p>
      <p className="route-origin">{routeOrigin.toLowerCase().includes('onboard') ? 'On-device route' : 'Online route'}</p>
      <div className="route-totals">
        <div><Route size={21} aria-hidden="true" /><span>Distance</span><strong>{formatDistance(distanceMeters)}</strong></div>
        <div><Clock3 size={21} aria-hidden="true" /><span>Duration</span><strong>{formatDuration(durationSeconds)}</strong></div>
      </div>
      <button
        type="button"
        className="primary-button start-button"
        onClick={onStart}
        disabled={!connected || pending}
      >
        {pending ? <LoaderCircle className="spin" size={22} aria-hidden="true" /> : <Navigation size={22} aria-hidden="true" />}
        Start navigation
      </button>
      <p className="safety-caption">Use while parked or with a passenger operating this remote.</p>
    </section>
  );
}
