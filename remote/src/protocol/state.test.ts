import { describe, expect, it } from 'vitest';
import { controllerReducer, initialControllerState, isCommandPending } from './state';
import { controllerState, remoteState } from '../test/fixtures';

describe('Android state revisions', () => {
  it('accepts newer full snapshots', () => {
    const current = controllerState({ remote: remoteState({ revision: 4, muted: false }) });
    const next = controllerReducer(current, {
      type: 'snapshot',
      state: remoteState({ revision: 5, muted: true }),
    });
    expect(next.remote.revision).toBe(5);
    expect(next.remote.muted).toBe(true);
    expect(next.awaitingSnapshot).toBe(false);
  });

  it('discards older and duplicate revisions without changing state', () => {
    const current = controllerState({ remote: remoteState({ revision: 10, speedMetersPerSecond: 8 }) });
    expect(controllerReducer(current, {
      type: 'snapshot', state: remoteState({ revision: 9, speedMetersPerSecond: 20 }),
    })).toBe(current);
    expect(controllerReducer(current, {
      type: 'snapshot', state: remoteState({ revision: 10, speedMetersPerSecond: 20 }),
    })).toBe(current);
  });

  it('completes a reconnect resync even when Android has no newer revision', () => {
    const current = controllerState({
      remote: remoteState({ revision: 10 }),
      awaitingSnapshot: true,
    });
    const synced = controllerReducer(current, {
      type: 'snapshot', state: remoteState({ revision: 10 }),
    });
    expect(synced).not.toBe(current);
    expect(synced.remote).toBe(current.remote);
    expect(synced.awaitingSnapshot).toBe(false);
  });

  it('tracks command pending state until its request ID settles', () => {
    let state = controllerReducer(initialControllerState, {
      type: 'pending', command: { requestId: 'abc', command: 'search' },
    });
    expect(isCommandPending(state, 'search')).toBe(true);
    state = controllerReducer(state, { type: 'settled', requestId: 'other' });
    expect(isCommandPending(state, 'search')).toBe(true);
    state = controllerReducer(state, { type: 'settled', requestId: 'abc' });
    expect(isCommandPending(state, 'search')).toBe(false);
  });

  it('clears pending work while reconnecting and awaits a fresh snapshot', () => {
    const current = controllerState({
      pending: { abc: { requestId: 'abc', command: 'search' } },
    });
    const reconnecting = controllerReducer(current, { type: 'connection', status: 'connecting' });
    expect(reconnecting.pending).toEqual({});
    const connected = controllerReducer(reconnecting, { type: 'connection', status: 'connected' });
    expect(connected.awaitingSnapshot).toBe(true);
  });
});
