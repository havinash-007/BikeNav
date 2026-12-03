import { describe, expect, it, vi } from 'vitest';
import { pairingTokenFromHash, pairWithAndroid } from './pairing';

describe('pairing', () => {
  it('reads only the pair token from the URL fragment', () => {
    expect(pairingTokenFromHash('#pair=short-lived-token')).toBe('short-lived-token');
    expect(pairingTokenFromHash('#other=value')).toBe('');
  });

  it('posts the token as same-origin JSON', async () => {
    const fetchMock = vi.spyOn(globalThis, 'fetch').mockResolvedValue(new Response(JSON.stringify({
      sessionToken: 'session-token', websocketPath: '/ws?session=session-token',
    }), { status: 200, headers: { 'Content-Type': 'application/json' } }));

    await expect(pairWithAndroid(' pairing-token ')).resolves.toEqual({
      sessionToken: 'session-token', websocketPath: '/ws?session=session-token',
    });
    expect(fetchMock).toHaveBeenCalledWith('/pair', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ pairingToken: 'pairing-token' }),
    });
  });
});
