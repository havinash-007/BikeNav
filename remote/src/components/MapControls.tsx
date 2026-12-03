import { LocateFixed, Minus, Plus, Route, Volume2, VolumeX } from 'lucide-react';

interface MapControlsProps {
  muted: boolean;
  connected: boolean;
  mutePending: boolean;
  onMute: (muted: boolean) => void;
  onRecenter: () => void;
  onOverview: () => void;
  onZoom: (direction: 'in' | 'out') => void;
}

export function MapControls({
  muted,
  connected,
  mutePending,
  onMute,
  onRecenter,
  onOverview,
  onZoom,
}: MapControlsProps) {
  return (
    <nav className="map-controls" aria-label="Navigation controls">
      <button
        type="button"
        className="control-button wide-control"
        onClick={() => onMute(!muted)}
        disabled={!connected || mutePending}
        aria-pressed={muted}
      >
        {muted ? <VolumeX size={21} aria-hidden="true" /> : <Volume2 size={21} aria-hidden="true" />}
        <span>{muted ? 'Unmute' : 'Mute'}</span>
      </button>
      <button type="button" className="control-button" onClick={onRecenter} disabled={!connected}>
        <LocateFixed size={21} aria-hidden="true" /><span>Recenter</span>
      </button>
      <button type="button" className="control-button" onClick={onOverview} disabled={!connected}>
        <Route size={21} aria-hidden="true" /><span>Overview</span>
      </button>
      <div className="zoom-controls" aria-label="Map zoom controls">
        <button
          type="button"
          className="zoom-button"
          onClick={() => onZoom('in')}
          disabled={!connected}
          aria-label="Zoom in"
        >
          <Plus size={23} aria-hidden="true" />
        </button>
        <button
          type="button"
          className="zoom-button"
          onClick={() => onZoom('out')}
          disabled={!connected}
          aria-label="Zoom out"
        >
          <Minus size={23} aria-hidden="true" />
        </button>
      </div>
    </nav>
  );
}
