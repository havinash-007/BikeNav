import { PairingGate } from './components/PairingGate';
import { RemoteDashboard } from './components/RemoteDashboard';
import { useBikeNav } from './state/useBikeNav';

export default function App() {
  const controller = useBikeNav();

  if (!controller.sessionReady) {
    return (
      <PairingGate
        busy={controller.pairingBusy}
        error={controller.pairingError}
        onPair={(token) => void controller.pair(token)}
      />
    );
  }

  return <RemoteDashboard state={controller.state} sendCommand={controller.sendCommand} />;
}
