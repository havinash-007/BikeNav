import type { Destination, NavigationPhase, RemoteState, ServerMessage } from './types';

const phases: NavigationPhase[] = ['IDLE', 'ROUTE_LOADING', 'ROUTE_PREVIEW', 'NAVIGATING', 'ERROR'];

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null;
}

function isNullableNumber(value: unknown): value is number | null {
  return value === null || (typeof value === 'number' && Number.isFinite(value));
}

function readDestination(value: unknown): Destination | null {
  if (!isRecord(value)) return null;
  if (
    typeof value.id !== 'string' ||
    typeof value.name !== 'string' ||
    typeof value.address !== 'string' ||
    typeof value.latitude !== 'number' ||
    !Number.isFinite(value.latitude) ||
    typeof value.longitude !== 'number' ||
    !Number.isFinite(value.longitude)
  ) {
    return null;
  }
  return {
    id: value.id,
    name: value.name,
    address: value.address,
    latitude: value.latitude,
    longitude: value.longitude,
  };
}

function readDestinations(value: unknown): Destination[] | null {
  if (!Array.isArray(value)) return null;
  const destinations = value.map(readDestination);
  return destinations.every((item): item is Destination => item !== null) ? destinations : null;
}

function readState(value: Record<string, unknown>): RemoteState | null {
  const searchResults = readDestinations(value.searchResults);
  const recents = readDestinations(value.recents);
  const destination = value.destination === null ? null : readDestination(value.destination);

  if (
    typeof value.revision !== 'number' ||
    !Number.isInteger(value.revision) ||
    value.revision < 0 ||
    !phases.includes(value.phase as NavigationPhase) ||
    typeof value.online !== 'boolean' ||
    typeof value.locationAvailable !== 'boolean' ||
    typeof value.muted !== 'boolean' ||
    typeof value.avoidHighways !== 'boolean' ||
    typeof value.avoidTolls !== 'boolean' ||
    typeof value.searching !== 'boolean' ||
    (value.destination !== null && destination === null) ||
    searchResults === null ||
    recents === null ||
    typeof value.nextInstruction !== 'string' ||
    !isNullableNumber(value.nextDistanceMeters) ||
    !isNullableNumber(value.speedMetersPerSecond) ||
    !isNullableNumber(value.distanceRemainingMeters) ||
    !isNullableNumber(value.durationRemainingSeconds) ||
    !isNullableNumber(value.etaEpochMillis) ||
    !isNullableNumber(value.routeDistanceMeters) ||
    !isNullableNumber(value.routeDurationSeconds) ||
    typeof value.routeOrigin !== 'string' ||
    typeof value.message !== 'string' ||
    typeof value.warning !== 'string'
  ) {
    return null;
  }

  return {
    revision: value.revision,
    phase: value.phase as NavigationPhase,
    online: value.online,
    locationAvailable: value.locationAvailable,
    muted: value.muted,
    avoidHighways: value.avoidHighways,
    avoidTolls: value.avoidTolls,
    searching: value.searching,
    destination,
    searchResults,
    recents,
    nextInstruction: value.nextInstruction,
    nextDistanceMeters: value.nextDistanceMeters,
    speedMetersPerSecond: value.speedMetersPerSecond,
    distanceRemainingMeters: value.distanceRemainingMeters,
    durationRemainingSeconds: value.durationRemainingSeconds,
    etaEpochMillis: value.etaEpochMillis,
    routeDistanceMeters: value.routeDistanceMeters,
    routeDurationSeconds: value.routeDurationSeconds,
    routeOrigin: value.routeOrigin,
    message: value.message,
    warning: value.warning,
  };
}

export function parseServerMessage(data: unknown): ServerMessage | null {
  let value = data;
  if (typeof data === 'string') {
    try {
      value = JSON.parse(data);
    } catch {
      return null;
    }
  }
  if (!isRecord(value) || typeof value.type !== 'string') return null;

  if (value.type === 'state') {
    const state = readState(value);
    return state ? { type: 'state', ...state } : null;
  }
  if (value.type === 'ack' && typeof value.requestId === 'string') {
    return { type: 'ack', requestId: value.requestId };
  }
  if (
    value.type === 'error' &&
    typeof value.requestId === 'string' &&
    typeof value.code === 'string' &&
    typeof value.message === 'string'
  ) {
    return {
      type: 'error',
      requestId: value.requestId,
      code: value.code,
      message: value.message,
    };
  }
  return null;
}
