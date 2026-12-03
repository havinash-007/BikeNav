export const SESSION_TOKEN_KEY = 'bikenav.sessionToken';
export const WEBSOCKET_PATH_KEY = 'bikenav.websocketPath';

export interface PairingSession {
  sessionToken: string;
  websocketPath: string;
}

export function pairingTokenFromHash(hash: string): string {
  const params = new URLSearchParams(hash.startsWith('#') ? hash.slice(1) : hash);
  return params.get('pair')?.trim() ?? '';
}

export function clearPairingHash(): void {
  window.history.replaceState(null, '', `${window.location.pathname}${window.location.search}`);
}

export function storeSession(session: PairingSession): void {
  window.sessionStorage.setItem(SESSION_TOKEN_KEY, session.sessionToken);
  window.sessionStorage.setItem(WEBSOCKET_PATH_KEY, session.websocketPath);
}

export function restoreSession(): PairingSession | null {
  const sessionToken = window.sessionStorage.getItem(SESSION_TOKEN_KEY);
  const websocketPath = window.sessionStorage.getItem(WEBSOCKET_PATH_KEY);
  return sessionToken && websocketPath ? { sessionToken, websocketPath } : null;
}

export async function pairWithAndroid(pairingToken: string): Promise<PairingSession> {
  const token = pairingToken.trim();
  if (!token) throw new Error('Enter the pairing token shown on the Realme.');

  const response = await fetch('/pair', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ pairingToken: token }),
  });

  if (!response.ok) {
    let message = 'Pairing failed. Check the token and try a new QR code.';
    try {
      const body = (await response.json()) as { message?: unknown };
      if (typeof body.message === 'string' && body.message) message = body.message;
    } catch {
      // The HTTP status already provides a safe fallback message.
    }
    throw new Error(message);
  }

  const body = (await response.json()) as { sessionToken?: unknown; websocketPath?: unknown };
  if (typeof body.sessionToken !== 'string' || !body.sessionToken ||
      typeof body.websocketPath !== 'string' || !body.websocketPath.startsWith('/')) {
    throw new Error('BikeNav returned an invalid pairing response. Try again.');
  }

  const socketUrl = new URL(body.websocketPath, window.location.origin);
  if (socketUrl.origin !== window.location.origin) {
    throw new Error('BikeNav returned a WebSocket on another origin.');
  }
  return { sessionToken: body.sessionToken, websocketPath: body.websocketPath };
}
