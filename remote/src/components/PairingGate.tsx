import { KeyRound, LoaderCircle, ShieldCheck, Smartphone } from 'lucide-react';
import { useState } from 'react';
import type { FormEvent } from 'react';
import { InstallNote } from './InstallNote';

interface PairingGateProps {
  busy: boolean;
  error: string;
  onPair: (token: string) => void;
}

export function PairingGate({ busy, error, onPair }: PairingGateProps) {
  const [token, setToken] = useState('');

  function submit(event: FormEvent) {
    event.preventDefault();
    if (token.trim()) onPair(token);
  }

  return (
    <main className="pairing-shell">
      <section className="pairing-card" aria-labelledby="pairing-title">
        <span className="pairing-icon" aria-hidden="true"><Smartphone size={30} /></span>
        <p className="eyebrow">Local passenger remote</p>
        <h1 id="pairing-title">Pair with BikeNav</h1>
        <p className="pairing-intro">
          Open the QR link shown on your Realme while both phones are on the same Wi-Fi or hotspot.
        </p>
        <div className="local-note">
          <ShieldCheck size={20} aria-hidden="true" />
          <span>Search and routing stay on the Realme. No Mapbox token is sent to this phone.</span>
        </div>
        <form onSubmit={submit} className="pairing-form">
          <label htmlFor="pairing-token">Pairing token fallback</label>
          <input
            id="pairing-token"
            value={token}
            onChange={(event) => setToken(event.target.value)}
            placeholder="Enter token from the Realme"
            autoComplete="off"
            autoCapitalize="off"
            spellCheck={false}
            maxLength={512}
            required
          />
          <button className="primary-button" type="submit" disabled={busy || !token.trim()}>
            {busy ? <LoaderCircle className="spin" size={20} aria-hidden="true" /> : <KeyRound size={20} aria-hidden="true" />}
            {busy ? 'Pairing…' : 'Pair remote'}
          </button>
        </form>
        <p className="form-help">Pairing tokens expire after 10 minutes and can be used once.</p>
        <div aria-live="polite">
          {error && <p className="inline-error" role="alert">{error}</p>}
        </div>
      </section>
      <InstallNote />
    </main>
  );
}
