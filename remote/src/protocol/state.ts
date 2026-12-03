import type {
  CommandName,
  ConnectionStatus,
  Feedback,
  PendingCommand,
  RemoteState,
} from './types';

export const initialRemoteState: RemoteState = {
  revision: -1,
  phase: 'IDLE',
  online: false,
  locationAvailable: false,
  muted: false,
  avoidHighways: false,
  avoidTolls: false,
  searching: false,
  destination: null,
  searchResults: [],
  recents: [],
  nextInstruction: '',
  nextDistanceMeters: null,
  speedMetersPerSecond: null,
  distanceRemainingMeters: null,
  durationRemainingSeconds: null,
  etaEpochMillis: null,
  routeDistanceMeters: null,
  routeDurationSeconds: null,
  routeOrigin: '',
  message: '',
  warning: '',
};

export interface ControllerState {
  remote: RemoteState;
  hasSnapshot: boolean;
  awaitingSnapshot: boolean;
  connection: ConnectionStatus;
  pending: Record<string, PendingCommand>;
  feedback: Feedback | null;
}

export const initialControllerState: ControllerState = {
  remote: initialRemoteState,
  hasSnapshot: false,
  awaitingSnapshot: false,
  connection: 'disconnected',
  pending: {},
  feedback: null,
};

export type ControllerAction =
  | { type: 'snapshot'; state: RemoteState }
  | { type: 'connection'; status: ConnectionStatus }
  | { type: 'pending'; command: PendingCommand }
  | { type: 'settled'; requestId: string }
  | { type: 'feedback'; feedback: Feedback | null };

export function controllerReducer(state: ControllerState, action: ControllerAction): ControllerState {
  switch (action.type) {
    case 'snapshot':
      if (state.hasSnapshot && action.state.revision < state.remote.revision) return state;
      if (state.hasSnapshot && action.state.revision === state.remote.revision) {
        return state.awaitingSnapshot ? { ...state, awaitingSnapshot: false } : state;
      }
      return {
        ...state,
        remote: action.state,
        hasSnapshot: true,
        awaitingSnapshot: false,
      };
    case 'connection':
      return {
        ...state,
        connection: action.status,
        awaitingSnapshot: action.status === 'connected',
        pending: action.status === 'connected' ? state.pending : {},
      };
    case 'pending':
      return {
        ...state,
        pending: {
          ...state.pending,
          [action.command.requestId]: action.command,
        },
      };
    case 'settled': {
      if (!state.pending[action.requestId]) return state;
      const pending = { ...state.pending };
      delete pending[action.requestId];
      return { ...state, pending };
    }
    case 'feedback':
      return { ...state, feedback: action.feedback };
  }
}

export function isCommandPending(state: ControllerState, command: CommandName): boolean {
  return Object.values(state.pending).some((pending) => pending.command === command);
}
