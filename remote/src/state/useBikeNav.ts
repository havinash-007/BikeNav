import { useCallback, useEffect, useReducer, useRef, useState } from 'react';
import { createCommand } from '../protocol/commands';
import { parseServerMessage } from '../protocol/messages';
import {
  clearPairingHash,
  pairWithAndroid,
  pairingTokenFromHash,
  restoreSession,
  storeSession,
} from '../protocol/pairing';
import { controllerReducer, initialControllerState } from '../protocol/state';
import type { CommandInput } from '../protocol/types';
import { BikeNavSocket } from '../socket/BikeNavSocket';

const COMMAND_TIMEOUT_MS = 15_000;

export function useBikeNav() {
  const [state, dispatch] = useReducer(controllerReducer, initialControllerState);
  const [sessionReady, setSessionReady] = useState(false);
  const [pairingBusy, setPairingBusy] = useState(false);
  const [pairingError, setPairingError] = useState('');
  const socketRef = useRef<BikeNavSocket | null>(null);
  const timeoutsRef = useRef(new Map<string, ReturnType<typeof setTimeout>>());
  const pairStartedRef = useRef(false);

  const settle = useCallback((requestId: string) => {
    const timeout = timeoutsRef.current.get(requestId);
    if (timeout) clearTimeout(timeout);
    timeoutsRef.current.delete(requestId);
    dispatch({ type: 'settled', requestId });
  }, []);

  const sendCommand = useCallback((input: CommandInput): string | null => {
    let command;
    try {
      command = createCommand(input);
    } catch (error) {
      dispatch({
        type: 'feedback',
        feedback: { kind: 'error', text: error instanceof Error ? error.message : 'Invalid command.' },
      });
      return null;
    }

    dispatch({ type: 'feedback', feedback: null });
    dispatch({
      type: 'pending',
      command: { requestId: command.requestId, command: command.command },
    });

    if (!socketRef.current?.send(JSON.stringify(command))) {
      dispatch({ type: 'settled', requestId: command.requestId });
      dispatch({
        type: 'feedback',
        feedback: { kind: 'error', text: 'Not connected to the Realme. Your command was not sent.' },
      });
      return null;
    }

    const timeout = setTimeout(() => {
      timeoutsRef.current.delete(command.requestId);
      dispatch({ type: 'settled', requestId: command.requestId });
      dispatch({
        type: 'feedback',
        feedback: { kind: 'info', text: 'The Realme is taking longer to respond. You can try again.' },
      });
    }, COMMAND_TIMEOUT_MS);
    timeoutsRef.current.set(command.requestId, timeout);
    return command.requestId;
  }, []);

  const sendRef = useRef(sendCommand);
  sendRef.current = sendCommand;

  const pair = useCallback(async (token: string) => {
    setPairingBusy(true);
    setPairingError('');
    try {
      const session = await pairWithAndroid(token);
      storeSession(session);
      clearPairingHash();
      setSessionReady(true);
      socketRef.current?.start(session.websocketPath);
    } catch (error) {
      setSessionReady(false);
      setPairingError(error instanceof Error ? error.message : 'Pairing failed. Try again.');
    } finally {
      setPairingBusy(false);
    }
  }, []);

  useEffect(() => {
    const socket = new BikeNavSocket({
      onOpen: () => sendRef.current({ command: 'ping' }),
      onMessage: (data) => {
        const message = parseServerMessage(data);
        if (!message) return;
        if (message.type === 'state') {
          const { type: _type, ...snapshot } = message;
          dispatch({ type: 'snapshot', state: snapshot });
        } else if (message.type === 'ack') {
          settle(message.requestId);
        } else {
          settle(message.requestId);
          dispatch({
            type: 'feedback',
            feedback: { kind: 'error', text: message.message || `BikeNav error: ${message.code}` },
          });
        }
      },
      onConnection: (status) => {
        dispatch({ type: 'connection', status });
        if (status !== 'connected') {
          for (const [requestId, timeout] of timeoutsRef.current) {
            clearTimeout(timeout);
            timeoutsRef.current.delete(requestId);
          }
        }
      },
      onError: (text) => dispatch({ type: 'feedback', feedback: { kind: 'error', text } }),
    });
    socketRef.current = socket;

    const stored = restoreSession();
    const token = pairingTokenFromHash(window.location.hash);
    if (token && !pairStartedRef.current) {
      pairStartedRef.current = true;
      void pair(token);
    } else if (stored) {
      setSessionReady(true);
      socket.start(stored.websocketPath);
    }

    return () => {
      socket.stop();
      for (const timeout of timeoutsRef.current.values()) clearTimeout(timeout);
      timeoutsRef.current.clear();
      socketRef.current = null;
    };
  }, [pair, settle]);

  return {
    state,
    sendCommand,
    sessionReady,
    pairingBusy,
    pairingError,
    pair,
  };
}
