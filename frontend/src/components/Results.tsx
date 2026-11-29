import { useMemo, useState } from 'react'
import type { Itinerary, SearchResponse } from '../api/types'
import { formatDate } from '../lib/format'
import { ItineraryCard } from './ItineraryCard'

export type SortKey = 'duration' | 'price' | 'departure'
export type StopsFilter = 'any' | '0' | '1'

const SORTERS: Record<SortKey, (a: Itinerary, b: Itinerary) => number> = {
  // The API already returns results by duration (ties by price); keep that as the stable default.
  duration: () => 0,
  price: (a, b) => a.totalPrice - b.totalPrice,
  departure: (a, b) => Date.parse(a.segments[0].departureTime) - Date.parse(b.segments[0].departureTime),
}

export function sortAndFilter(itineraries: Itinerary[], sort: SortKey, stops: StopsFilter): Itinerary[] {
  const maxStops = stops === 'any' ? Infinity : Number(stops)
  return itineraries.filter((it) => it.stops <= maxStops).sort(SORTERS[sort])
}

function highlights(itineraries: Itinerary[]): Map<string, string[]> {
  const badges = new Map<string, string[]>()
  if (itineraries.length < 2) return badges
  const add = (id: string, label: string) => badges.set(id, [...(badges.get(id) ?? []), label])
  const fastest = itineraries.reduce((a, b) => (b.totalDurationMinutes < a.totalDurationMinutes ? b : a))
  const cheapest = itineraries.reduce((a, b) => (b.totalPrice < a.totalPrice ? b : a))
  add(fastest.id, 'Fastest')
  add(cheapest.id, 'Cheapest')
  return badges
}

export function Results({ data }: { data: SearchResponse }) {
  const [sort, setSort] = useState<SortKey>('duration')
  const [stops, setStops] = useState<StopsFilter>('any')
  const visible = useMemo(() => sortAndFilter(data.itineraries, sort, stops), [data, sort, stops])
  const badges = useMemo(() => highlights(data.itineraries), [data])

  if (data.count === 0) {
    return (
      <section className="state state--empty" aria-live="polite">
        <h2>No flights found</h2>
        <p>
          We couldn't find any itineraries from {data.origin.city} ({data.origin.code}) to {data.destination.city} (
          {data.destination.code}) on {formatDate(data.date)} with up to 2 stops.
        </p>
        <p className="muted">Try another date — this schedule covers departures on 15 March 2024.</p>
      </section>
    )
  }

  return (
    <section aria-live="polite" aria-label="Search results">
      <div className="results-toolbar">
        <p>
          <strong>{data.count}</strong> {data.count === 1 ? 'itinerary' : 'itineraries'} from {data.origin.city} to {data.destination.city} ·{' '}
          {formatDate(data.date)}
        </p>
        <div className="controls">
          <label>
            Sort by{' '}
            <select value={sort} onChange={(e) => setSort(e.target.value as SortKey)}>
              <option value="duration">Shortest travel time</option>
              <option value="price">Lowest price</option>
              <option value="departure">Earliest departure</option>
            </select>
          </label>
          <label>
            Stops{' '}
            <select value={stops} onChange={(e) => setStops(e.target.value as StopsFilter)}>
              <option value="any">Any</option>
              <option value="0">Direct only</option>
              <option value="1">Up to 1 stop</option>
            </select>
          </label>
        </div>
      </div>
      {visible.length === 0 ? (
        <p className="state state--empty">No itineraries match these filters.</p>
      ) : (
        <ul className="results">
          {visible.map((it) => (
            <li key={it.id}>
              <ItineraryCard itinerary={it} badges={badges.get(it.id)} />
            </li>
          ))}
        </ul>
      )}
      <p className="muted footnote">Times are local to each airport. Prices in USD.</p>
    </section>
  )
}
