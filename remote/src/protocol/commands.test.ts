import { describe, expect, it } from 'vitest';
import { createCommand, SEARCH_QUERY_MAX_LENGTH } from './commands';

describe('command construction', () => {
  it('trims search text and adds the protocol envelope', () => {
    expect(createCommand({ command: 'search', query: '  Palace  ' }, 'request-1')).toEqual({
      type: 'command',
      requestId: 'request-1',
      command: 'search',
      query: 'Palace',
    });
  });

  it('rejects blank and overlong searches', () => {
    expect(() => createCommand({ command: 'search', query: '   ' })).toThrow('Enter a destination');
    expect(() => createCommand({ command: 'search', query: 'x'.repeat(SEARCH_QUERY_MAX_LENGTH + 1) })).toThrow('256');
    expect(() => createCommand({ command: 'search', query: 'x'.repeat(SEARCH_QUERY_MAX_LENGTH) })).not.toThrow();
  });

  it('sends only Android-issued destination IDs', () => {
    const command = createCommand({ command: 'selectSearchResult', id: 'android-id' }, 'request-2');
    expect(command).toEqual({
      type: 'command',
      requestId: 'request-2',
      command: 'selectSearchResult',
      id: 'android-id',
    });
    expect(command).not.toHaveProperty('latitude');
    expect(command).not.toHaveProperty('longitude');
    expect(() => createCommand({ command: 'selectSavedDestination', id: ' ' })).toThrow();
  });

  it('constructs zoom and route option commands exactly', () => {
    expect(createCommand({ command: 'zoom', direction: 'out' }, 'request-3')).toEqual({
      type: 'command', requestId: 'request-3', command: 'zoom', direction: 'out',
    });
    expect(createCommand({ command: 'setAvoidTolls', avoid: true }, 'request-4')).toEqual({
      type: 'command', requestId: 'request-4', command: 'setAvoidTolls', avoid: true,
    });
  });
});
