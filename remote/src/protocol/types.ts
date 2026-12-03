export type NavigationPhase = 'IDLE' | 'ROUTE_LOADING' | 'ROUTE_PREVIEW' | 'NAVIGATING' | 'ERROR';

export interface Destination {
  id: string;
  name: string;
  address: string;
  latitude: number;
  longitude: number;
}

export interface RemoteState {
  revision: number;
  phase: NavigationPhase;
  online: boolean;
  locationAvailable: boolean;
  muted: boolean;
  avoidHighways: boolean;
  avoidTolls: boolean;
  searching: boolean;
  destination: Destination | null;
  searchResults: Destination[];
  recents: Destination[];
  nextInstruction: string;
  nextDistanceMeters: number | null;
  speedMetersPerSecond: number | null;
  distanceRemainingMeters: number | null;
  durationRemainingSeconds: number | null;
  etaEpochMillis: number | null;
  routeDistanceMeters: number | null;
  routeDurationSeconds: number | null;
  routeOrigin: string;
  message: string;
  warning: string;
}

export type CommandInput =
  | { command: 'search'; query: string }
  | { command: 'selectSearchResult'; id: string }
  | { command: 'selectSavedDestination'; id: string }
  | { command: 'startNavigation' }
  | { command: 'stopNavigation' }
  | { command: 'setMuted'; muted: boolean }
  | { command: 'recenter' }
  | { command: 'overview' }
  | { command: 'zoom'; direction: 'in' | 'out' }
  | { command: 'setAvoidHighways'; avoid: boolean }
  | { command: 'setAvoidTolls'; avoid: boolean }
  | { command: 'ping' };

type WithEnvelope<T> = T extends unknown ? T & { type: 'command'; requestId: string } : never;
export type BikeNavCommand = WithEnvelope<CommandInput>;

export type CommandName = CommandInput['command'];

export interface AckMessage {
  type: 'ack';
  requestId: string;
}

export interface ErrorMessage {
  type: 'error';
  requestId: string;
  code: string;
  message: string;
}

export type ServerMessage =
  | ({ type: 'state' } & RemoteState)
  | AckMessage
  | ErrorMessage;

export type ConnectionStatus = 'connected' | 'connecting' | 'disconnected';

export interface PendingCommand {
  requestId: string;
  command: CommandName;
}

export interface Feedback {
  kind: 'info' | 'error';
  text: string;
}
