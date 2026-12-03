import { LoaderCircle, MapPinned, Navigation2, Square } from 'lucide-react';
import { useCallback, useState } from 'react';
import { isCommandPending } from '../protocol/state';
import type { CommandInput } from '../protocol/types';
import type { ControllerState } from '../protocol/state';
import { AvoidToggles } from './AvoidToggles';
import { Feedback } from './Feedback';
import { InstallNote } from './InstallNote';
import { JourneyMetrics } from './JourneyMetrics';
import { MapControls } from './MapControls';
import { NextTurn } from './NextTurn';
import { RoutePreview } from './RoutePreview';
import { SavedDestinations } from './SavedDestinations';
import { SearchPanel } from './SearchPanel';
import { StatusHeader } from './StatusHeader';
import { StopDialog } from './StopDialog';

interface RemoteDashboardProps {
  state: ControllerState;
  sendCommand: (input: CommandInput) => unknown;
}

export function RemoteDashboard({ state, sendCommand }: RemoteDashboardProps) {
  const [showStop, setShowStop] = useState(false);
  const { remote } = state;
  const connected = state.connection === 'connected';
  const navigating = remote.phase === 'NAVIGATING';
  const closeStop = useCallback(() => setShowStop(false), []);

  if (!state.hasSnapshot) {
    return (
      <div className="app-shell">
        <StatusHeader online={false} connection={state.connection} awaitingSnapshot={state.awaitingSnapshot} />
        <main className="sync-shell">
          <LoaderCircle className="spin" size={30} aria-hidden="true" />
          <h1>Syncing with the Realme</h1>
          <p>{connected ? 'Waiting for the latest navigation state…' : 'Reconnecting to BikeNav. Keep this page open.'}</p>
        </main>
        <InstallNote />
      </div>
    );
  }

  return (
    <div className="app-shell">
      <StatusHeader
        online={remote.online}
        connection={state.connection}
        awaitingSnapshot={state.awaitingSnapshot}
      />
      {!connected && (
        <div className="connection-banner" role="status">
          Controls are paused while the remote reconnects. Your last state remains visible.
        </div>
      )}
      <Feedback feedback={state.feedback} />
      {remote.warning && <p className="route-warning" role="alert">{remote.warning}</p>}
      <main className={`dashboard ${navigating ? 'is-navigating' : ''}`}>
        {navigating ? (
          <div className="ride-column">
            <NextTurn
              instruction={remote.nextInstruction}
              distanceMeters={remote.nextDistanceMeters}
              locationAvailable={remote.locationAvailable}
            />
            <JourneyMetrics state={remote} />
            {remote.destination && (
              <div className="active-destination">
                <MapPinned size={19} aria-hidden="true" />
                <div><span>Destination</span><strong>{remote.destination.name}</strong></div>
              </div>
            )}
            <button
              type="button"
              className="stop-button"
              onClick={() => setShowStop(true)}
              disabled={!connected || isCommandPending(state, 'stopNavigation')}
            >
              {isCommandPending(state, 'stopNavigation')
                ? <LoaderCircle className="spin" size={20} aria-hidden="true" />
                : <Square size={20} aria-hidden="true" />}
              Stop navigation
            </button>
          </div>
        ) : (
          <>
            <div className="primary-column">
              {remote.phase === 'ROUTE_LOADING' && (
                <section className="route-loading" aria-live="polite">
                  <LoaderCircle className="spin" size={27} aria-hidden="true" />
                  <div><h2>Building your route</h2><p>The Realme is checking the best available route.</p></div>
                </section>
              )}
              {remote.phase === 'ROUTE_PREVIEW' && remote.destination ? (
                <RoutePreview
                  destination={remote.destination}
                  distanceMeters={remote.routeDistanceMeters}
                  durationSeconds={remote.routeDurationSeconds}
                  connected={connected}
                  pending={isCommandPending(state, 'startNavigation')}
                  routeOrigin={remote.routeOrigin}
                  onStart={() => sendCommand({ command: 'startNavigation' })}
                />
              ) : remote.phase === 'IDLE' || remote.phase === 'ERROR' ? (
                <section className="welcome-card">
                  <Navigation2 size={30} aria-hidden="true" />
                  <div>
                    <p className="eyebrow">Ready when you are</p>
                    <h2>Choose a destination</h2>
                    <p>Search online or pick a saved recent. Route preview appears here before guidance starts.</p>
                  </div>
                </section>
              ) : null}
              {remote.message && <p className="android-message" role="status">{remote.message}</p>}
            </div>
            <div className="planning-column">
              <SearchPanel
                online={remote.online}
                connected={connected}
                searching={remote.searching}
                pending={isCommandPending(state, 'search')}
                results={remote.searchResults}
                onSearch={(query) => sendCommand({ command: 'search', query })}
                onSelect={(id) => sendCommand(remote.recents.some((destination) => destination.id === id)
                  ? { command: 'selectSavedDestination', id }
                  : { command: 'selectSearchResult', id })}
              />
              <SavedDestinations
                destinations={remote.recents}
                connected={connected}
                onSelect={(id) => sendCommand({ command: 'selectSavedDestination', id })}
              />
              <AvoidToggles
                avoidHighways={remote.avoidHighways}
                avoidTolls={remote.avoidTolls}
                connected={connected}
                pendingHighways={isCommandPending(state, 'setAvoidHighways')}
                pendingTolls={isCommandPending(state, 'setAvoidTolls')}
                onHighways={(avoid) => sendCommand({ command: 'setAvoidHighways', avoid })}
                onTolls={(avoid) => sendCommand({ command: 'setAvoidTolls', avoid })}
              />
            </div>
          </>
        )}
      </main>
      <MapControls
        muted={remote.muted}
        connected={connected}
        mutePending={isCommandPending(state, 'setMuted')}
        onMute={(muted) => sendCommand({ command: 'setMuted', muted })}
        onRecenter={() => sendCommand({ command: 'recenter' })}
        onOverview={() => sendCommand({ command: 'overview' })}
        onZoom={(direction) => sendCommand({ command: 'zoom', direction })}
      />
      <InstallNote />
      {showStop && (
        <StopDialog
          onCancel={closeStop}
          onConfirm={() => {
            sendCommand({ command: 'stopNavigation' });
            setShowStop(false);
          }}
        />
      )}
    </div>
  );
}
