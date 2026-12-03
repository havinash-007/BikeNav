import { render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it, vi } from 'vitest';
import { controllerState, destination, remoteState } from '../test/fixtures';
import { RemoteDashboard } from './RemoteDashboard';

describe('RemoteDashboard key states', () => {
  it('keeps saved recents usable when online search is unavailable', async () => {
    const user = userEvent.setup();
    const send = vi.fn();
    const recent = destination();
    render(<RemoteDashboard
      state={controllerState({ remote: remoteState({ online: false, recents: [recent] }) })}
      sendCommand={send}
    />);

    expect(screen.getByText('Offline')).toBeInTheDocument();
    expect(screen.getByText(/Online place search is unavailable/)).toBeInTheDocument();
    await user.type(screen.getByRole('searchbox'), 'Palace');
    expect(screen.getByRole('button', { name: 'Search destination' })).toBeEnabled();
    await user.click(screen.getByRole('button', { name: new RegExp(recent.name) }));
    expect(send).toHaveBeenCalledWith({ command: 'selectSavedDestination', id: recent.id });
  });

  it('puts the next maneuver and large speed first during navigation', () => {
    render(<RemoteDashboard
      state={controllerState({ remote: remoteState({
        phase: 'NAVIGATING',
        nextInstruction: 'Turn right onto Palace Road',
        nextDistanceMeters: 240,
        speedMetersPerSecond: 11,
        distanceRemainingMeters: 8200,
        durationRemainingSeconds: 1500,
      }) })}
      sendCommand={vi.fn()}
    />);

    expect(screen.getByRole('heading', { name: 'Next turn' })).toBeInTheDocument();
    expect(screen.getByText('Turn right onto Palace Road')).toBeInTheDocument();
    expect(screen.getByText('240 m')).toBeInTheDocument();
    expect(screen.getByText('40')).toBeInTheDocument();
    expect(screen.getByText('km/h')).toBeInTheDocument();
    expect(screen.getByText('8.2 km')).toBeInTheDocument();
  });

  it('requires an accessible confirmation before stopping navigation', async () => {
    const user = userEvent.setup();
    const send = vi.fn();
    render(<RemoteDashboard
      state={controllerState({ remote: remoteState({ phase: 'NAVIGATING' }) })}
      sendCommand={send}
    />);

    await user.click(screen.getByRole('button', { name: 'Stop navigation' }));
    expect(send).not.toHaveBeenCalled();
    const dialog = screen.getByRole('alertdialog', { name: 'Stop navigation?' });
    expect(within(dialog).getByRole('button', { name: 'Keep navigating' })).toHaveFocus();
    await user.click(within(dialog).getByRole('button', { name: 'Stop navigation' }));
    expect(send).toHaveBeenCalledWith({ command: 'stopNavigation' });
    expect(screen.queryByRole('alertdialog')).not.toBeInTheDocument();
  });

  it('shows disconnected state and pauses commands without hiding the last snapshot', () => {
    render(<RemoteDashboard
      state={controllerState({
        connection: 'disconnected',
        remote: remoteState({ phase: 'ROUTE_PREVIEW', destination: destination() }),
      })}
      sendCommand={vi.fn()}
    />);

    expect(screen.getByText('Disconnected')).toBeInTheDocument();
    expect(screen.getByText(/Controls are paused/)).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Start navigation' })).toBeDisabled();
    expect(screen.getByRole('button', { name: 'Zoom in' })).toBeDisabled();
    expect(screen.getByRole('button', { name: 'Zoom out' })).toBeDisabled();
  });

  it('shows route totals, working avoid switches, and search pending feedback', async () => {
    const user = userEvent.setup();
    const send = vi.fn();
    render(<RemoteDashboard
      state={controllerState({ remote: remoteState({
        phase: 'ROUTE_PREVIEW',
        destination: destination(),
        routeDistanceMeters: 15_200,
        routeDurationSeconds: 2_700,
        searching: true,
      }) })}
      sendCommand={send}
    />);

    expect(screen.getByText('15 km')).toBeInTheDocument();
    expect(screen.getByText('45 min')).toBeInTheDocument();
    expect(screen.getByText('Searching on the Realme…')).toBeInTheDocument();
    const highways = screen.getByRole('switch', { name: 'Avoid highways' });
    await user.click(highways);
    expect(send).toHaveBeenCalledWith({ command: 'setAvoidHighways', avoid: true });
    await user.click(screen.getByRole('button', { name: 'Start navigation' }));
    expect(send).toHaveBeenCalledWith({ command: 'startNavigation' });
  });
});
