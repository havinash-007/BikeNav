import type { ConnectionStatus } from '../protocol/types';

interface SocketCallbacks {
  onOpen: () => void;
  onMessage: (data: unknown) => void;
  onConnection: (status: ConnectionStatus) => void;
  onError: (message: string) => void;
}

const MAX_BACKOFF_MS = 10_000;

export class BikeNavSocket {
  private socket: WebSocket | null = null;
  private path = '';
  private reconnectTimer: ReturnType<typeof setTimeout> | null = null;
  private attempt = 0;
  private shouldReconnect = false;
  private generation = 0;

  constructor(private readonly callbacks: SocketCallbacks) {}

  start(path: string): void {
    this.stop();
    this.path = path;
    this.shouldReconnect = true;
    this.attempt = 0;
    this.generation += 1;
    this.open(this.generation);
  }

  private open(generation: number): void {
    if (!this.shouldReconnect || generation !== this.generation) return;
    this.callbacks.onConnection(this.attempt === 0 ? 'connecting' : 'connecting');

    try {
      const url = new URL(this.path, window.location.origin);
      if (url.origin !== window.location.origin) throw new Error('Cross-origin WebSocket blocked.');
      url.protocol = window.location.protocol === 'https:' ? 'wss:' : 'ws:';
      const socket = new WebSocket(url);
      this.socket = socket;

      socket.onopen = () => {
        if (generation !== this.generation) return;
        this.attempt = 0;
        this.callbacks.onConnection('connected');
        this.callbacks.onOpen();
      };
      socket.onmessage = (event) => {
        if (generation === this.generation) this.callbacks.onMessage(event.data);
      };
      socket.onerror = () => {
        if (generation === this.generation) {
          this.callbacks.onError('Connection issue. BikeNav will retry automatically.');
        }
      };
      socket.onclose = () => {
        if (generation !== this.generation) return;
        this.socket = null;
        if (this.shouldReconnect) this.scheduleReconnect(generation);
      };
    } catch {
      this.callbacks.onError('Could not open the BikeNav connection.');
      this.scheduleReconnect(generation);
    }
  }

  private scheduleReconnect(generation: number): void {
    if (!this.shouldReconnect || generation !== this.generation) return;
    this.callbacks.onConnection('connecting');
    const delay = Math.min(1000 * 2 ** this.attempt, MAX_BACKOFF_MS);
    this.attempt += 1;
    this.reconnectTimer = setTimeout(() => this.open(generation), delay);
  }

  send(payload: string): boolean {
    if (this.socket?.readyState !== WebSocket.OPEN) return false;
    this.socket.send(payload);
    return true;
  }

  stop(): void {
    this.shouldReconnect = false;
    this.generation += 1;
    if (this.reconnectTimer) clearTimeout(this.reconnectTimer);
    this.reconnectTimer = null;
    if (this.socket) {
      this.socket.onclose = null;
      this.socket.close();
    }
    this.socket = null;
  }
}
