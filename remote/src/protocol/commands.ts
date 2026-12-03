import type { BikeNavCommand, CommandInput } from './types';

export const SEARCH_QUERY_MAX_LENGTH = 256;

export function createRequestId(): string {
  if (typeof crypto !== 'undefined' && 'randomUUID' in crypto) {
    return crypto.randomUUID();
  }
  return `${Date.now().toString(36)}-${Math.random().toString(36).slice(2)}`;
}

function requireId(id: string): string {
  if (typeof id !== 'string' || id.trim().length === 0) {
    throw new Error('Choose a destination issued by BikeNav.');
  }
  return id;
}

function requireBoolean(value: boolean): boolean {
  if (typeof value !== 'boolean') throw new Error('BikeNav command values must be boolean.');
  return value;
}

export function createCommand(input: CommandInput, requestId = createRequestId()): BikeNavCommand {
  const envelope = { type: 'command' as const, requestId };

  switch (input.command) {
    case 'search': {
      const query = input.query.trim();
      if (!query) throw new Error('Enter a destination to search.');
      if (query.length > SEARCH_QUERY_MAX_LENGTH) {
        throw new Error(`Search must be ${SEARCH_QUERY_MAX_LENGTH} characters or fewer.`);
      }
      return { ...envelope, command: 'search', query };
    }
    case 'selectSearchResult':
      return { ...envelope, command: input.command, id: requireId(input.id) };
    case 'selectSavedDestination':
      return { ...envelope, command: input.command, id: requireId(input.id) };
    case 'setMuted':
      return { ...envelope, command: input.command, muted: requireBoolean(input.muted) };
    case 'zoom':
      if (input.direction !== 'in' && input.direction !== 'out') {
        throw new Error('Zoom direction must be in or out.');
      }
      return { ...envelope, command: 'zoom', direction: input.direction };
    case 'setAvoidHighways':
    case 'setAvoidTolls':
      return { ...envelope, command: input.command, avoid: requireBoolean(input.avoid) };
    case 'startNavigation':
    case 'stopNavigation':
    case 'recenter':
    case 'overview':
    case 'ping':
      return { ...envelope, command: input.command };
  }
}
