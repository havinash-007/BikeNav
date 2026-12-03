import { ChevronRight, LoaderCircle, MapPin, Search, WifiOff } from 'lucide-react';
import { useState } from 'react';
import type { FormEvent } from 'react';
import { SEARCH_QUERY_MAX_LENGTH } from '../protocol/commands';
import type { Destination } from '../protocol/types';

interface SearchPanelProps {
  online: boolean;
  connected: boolean;
  searching: boolean;
  pending: boolean;
  results: Destination[];
  onSearch: (query: string) => void;
  onSelect: (id: string) => void;
}

export function SearchPanel({
  online,
  connected,
  searching,
  pending,
  results,
  onSearch,
  onSelect,
}: SearchPanelProps) {
  const [query, setQuery] = useState('');
  const [hasSearched, setHasSearched] = useState(false);
  const loading = searching || pending;

  function submit(event: FormEvent) {
    event.preventDefault();
    if (!query.trim() || loading || !connected) return;
    setHasSearched(true);
    onSearch(query);
  }

  return (
    <section className="panel search-panel" aria-labelledby="search-title">
      <div className="section-heading">
        <div>
          <p className="eyebrow">Destination</p>
          <h2 id="search-title">Where to?</h2>
        </div>
        <MapPin size={23} aria-hidden="true" />
      </div>
      <form onSubmit={submit} className="search-form">
        <label className="sr-only" htmlFor="destination-search">Search for a destination</label>
        <input
          id="destination-search"
          type="search"
          value={query}
          onChange={(event) => setQuery(event.target.value)}
          placeholder="Search a place or address"
          maxLength={SEARCH_QUERY_MAX_LENGTH}
          autoComplete="off"
          required
        />
        <button
          className="search-button"
          type="submit"
          disabled={!query.trim() || !connected || loading}
          aria-label="Search destination"
        >
          {loading ? <LoaderCircle className="spin" size={22} aria-hidden="true" /> : <Search size={22} aria-hidden="true" />}
        </button>
      </form>
      <div className="search-meta">
        <span>{query.length}/{SEARCH_QUERY_MAX_LENGTH}</span>
        <span>{online ? 'Search uses the Realme’s internet connection.' : 'Search saved destinations on the Realme.'}</span>
      </div>
      {!online && (
        <p className="offline-search-note">
          <WifiOff size={17} aria-hidden="true" /> Online place search is unavailable. Your query searches saved recents, which work offline where routing is downloaded.
        </p>
      )}
      <div className="results-region" aria-live="polite" aria-busy={loading}>
        {loading && <p className="result-message"><LoaderCircle className="spin" size={18} aria-hidden="true" /> Searching on the Realme…</p>}
        {!loading && results.length > 0 && (
          <div className="destination-list" aria-label="Search results">
            {results.map((destination) => (
              <button
                type="button"
                className="destination-row"
                key={destination.id}
                onClick={() => onSelect(destination.id)}
                disabled={!connected}
              >
                <MapPin className="destination-icon" size={20} aria-hidden="true" />
                <span className="destination-copy">
                  <strong>{destination.name}</strong>
                  <span>{destination.address}</span>
                </span>
                <ChevronRight size={20} aria-hidden="true" />
              </button>
            ))}
          </div>
        )}
        {!loading && hasSearched && results.length === 0 && (
          <p className="result-message">{online ? 'No places found. Try a more specific name or address.' : 'No saved destinations match this search.'}</p>
        )}
      </div>
    </section>
  );
}
