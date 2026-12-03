interface AvoidTogglesProps {
  avoidHighways: boolean;
  avoidTolls: boolean;
  connected: boolean;
  pendingHighways: boolean;
  pendingTolls: boolean;
  onHighways: (avoid: boolean) => void;
  onTolls: (avoid: boolean) => void;
}

export function AvoidToggles({
  avoidHighways,
  avoidTolls,
  connected,
  pendingHighways,
  pendingTolls,
  onHighways,
  onTolls,
}: AvoidTogglesProps) {
  return (
    <section className="avoid-section" aria-labelledby="route-options-title">
      <div>
        <h2 id="route-options-title">Route options</h2>
        <p>Apply to subsequent route requests on the Realme.</p>
      </div>
      <div className="toggle-group">
        <button
          type="button"
          role="switch"
          aria-checked={avoidHighways}
          className="toggle-button"
          onClick={() => onHighways(!avoidHighways)}
          disabled={!connected || pendingHighways}
        >
          <span>Avoid highways</span>
          <span className={`switch-track ${avoidHighways ? 'is-on' : ''}`} aria-hidden="true"><span /></span>
        </button>
        <button
          type="button"
          role="switch"
          aria-checked={avoidTolls}
          className="toggle-button"
          onClick={() => onTolls(!avoidTolls)}
          disabled={!connected || pendingTolls}
        >
          <span>Avoid tolls</span>
          <span className={`switch-track ${avoidTolls ? 'is-on' : ''}`} aria-hidden="true"><span /></span>
        </button>
      </div>
    </section>
  );
}
