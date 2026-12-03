import { Info } from 'lucide-react';

export function InstallNote() {
  return (
    <aside className="install-note">
      <Info size={18} aria-hidden="true" />
      <p>
        <strong>Add to Home Screen is available</strong> in Safari’s Share menu. Keep this page open
        during rides: local network HTTP cannot guarantee an offline cold launch.
      </p>
    </aside>
  );
}
