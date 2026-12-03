import { initialControllerState, initialRemoteState } from '../protocol/state';
import type { ControllerState } from '../protocol/state';
import type { Destination, RemoteState } from '../protocol/types';

export function destination(overrides: Partial<Destination> = {}): Destination {
  return {
    id: 'android-place-1',
    name: 'Bengaluru Palace with an intentionally long destination name',
    address: 'Palace Road, Vasanth Nagar, Bengaluru, Karnataka 560052, India',
    latitude: 12.9988,
    longitude: 77.5921,
    ...overrides,
  };
}

export function remoteState(overrides: Partial<RemoteState> = {}): RemoteState {
  return {
    ...initialRemoteState,
    revision: 1,
    online: true,
    locationAvailable: true,
    ...overrides,
  };
}

export function controllerState(overrides: Partial<ControllerState> = {}): ControllerState {
  return {
    ...initialControllerState,
    remote: remoteState(),
    hasSnapshot: true,
    connection: 'connected',
    ...overrides,
  };
}
