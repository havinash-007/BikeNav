import { describe, expect, it } from 'vitest';
import { formatDistance, formatDuration, formatEta, formatSpeed } from './format';

describe('ride formatting', () => {
  it('formats metric distances without losing precision near the rider', () => {
    expect(formatDistance(null)).toBe('—');
    expect(formatDistance(0)).toBe('0 m');
    expect(formatDistance(184.4)).toBe('184 m');
    expect(formatDistance(1200)).toBe('1.2 km');
    expect(formatDistance(12_400)).toBe('12 km');
    expect(formatDistance(-1)).toBe('—');
  });

  it('formats durations for glanceable remaining time', () => {
    expect(formatDuration(null)).toBe('—');
    expect(formatDuration(20)).toBe('<1 min');
    expect(formatDuration(600)).toBe('10 min');
    expect(formatDuration(3600)).toBe('1 hr');
    expect(formatDuration(5400)).toBe('1 hr 30 min');
  });

  it('converts meters per second to whole km/h', () => {
    expect(formatSpeed(null)).toBe('—');
    expect(formatSpeed(11)).toBe('40');
    expect(formatSpeed(0)).toBe('0');
  });

  it('uses the requested locale for ETA', () => {
    const epoch = Date.UTC(2026, 0, 1, 12, 5);
    expect(formatEta(epoch, 'en-US')).toBe(new Intl.DateTimeFormat('en-US', {
      hour: 'numeric',
      minute: '2-digit',
    }).format(new Date(epoch)));
    expect(formatEta(null)).toBe('—');
  });
});
