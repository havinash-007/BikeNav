import { Navigation, RadioTower, Unplug, Wifi, WifiOff } from 'lucide-react';
import type { ConnectionStatus } from '../protocol/types';

interface StatusHeaderProps {
  online: boolean;
  connection: ConnectionStatus;
  awaitingSnapshot: boolean;
}

export function StatusHeader({ online, connection, awaitingSnapshot }: StatusHeaderProps) {
  const connected = connection === 'connected';
  const connectionText = connected ? (awaitingSnapshot ? 'Syncing' : 'Connected') :
    connection === 'connecting' ? 'Reconnecting' : 'Disconnected';

  return (
    <header className="app-header">
      <div className="brand">
        <span className="brand-mark" aria-hidden="true"><Navigation size={22} strokeWidth={2.4} /></span>
        <div>
          <h1>BikeNav</h1>
          <p>Passenger remote</p>
        </div>
      </div>
      <div className="statuses" aria-label="BikeNav status">
        <span className={`status-pill ${online ? 'is-good' : ''}`}>
          {online ? <Wifi size={16} aria-hidden="true" /> : <WifiOff size={16} aria-hidden="true" />}
          {online ? 'Online' : 'Offline'}
        </span>
        <span className={`status-pill ${connected ? 'is-good' : 'is-warning'}`}>
          {connected ? <RadioTower size={16} aria-hidden="true" /> : <Unplug size={16} aria-hidden="true" />}
          {connectionText}
        </span>
      </div>
    </header>
  );
}
