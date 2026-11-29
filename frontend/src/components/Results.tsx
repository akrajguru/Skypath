import { useMemo, useState } from 'react'
import type { Itinerary, SearchResponse } from '../api/types'
import { formatDate } from '../lib/format'
import { SORT_OPTIONS, STOPS_OPTIONS, matchesStops, sortAndFilter, type SortKey, type StopsOption } from '../lib/results'
import { ItineraryCard } from './ItineraryCard'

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
  const [stops, setStops] = useState<ReadonlySet<StopsOption>>(new Set())
  const visible = useMemo(() => sortAndFilter(data.itineraries, sort, stops), [data, sort, stops])
  const badges = useMemo(() => highlights(data.itineraries), [data])
  const stopCounts = useMemo(
    () =>
      Object.fromEntries(
        STOPS_OPTIONS.map((o) => [o.value, data.itineraries.filter((it) => matchesStops(it.stops, o.value)).length]),
      ) as Record<StopsOption, number>,
    [data],
  )

  const toggleStops = (option: StopsOption) =>
    setStops((prev) => {
      const next = new Set(prev)
      if (next.has(option)) next.delete(option)
      else next.add(option)
      return next
    })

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
      </div>
      <div className="results-layout">
        <aside className="filters" aria-label="Filters">
          <fieldset>
            <legend>Sort by</legend>
            {SORT_OPTIONS.map((o) => (
              <label key={o.value}>
                <input type="radio" name="sort" value={o.value} checked={sort === o.value} onChange={() => setSort(o.value)} />
                {o.label}
              </label>
            ))}
          </fieldset>
          <fieldset>
            <legend>Stops</legend>
            {STOPS_OPTIONS.map((o) => (
              <label key={o.value}>
                <input type="checkbox" checked={stops.has(o.value)} onChange={() => toggleStops(o.value)} />
                {o.label} <span className="muted">({stopCounts[o.value]})</span>
              </label>
            ))}
            {stops.size > 0 && (
              <button type="button" className="clear-filters" onClick={() => setStops(new Set())}>
                Clear stops filter
              </button>
            )}
          </fieldset>
        </aside>
        <div>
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
        </div>
      </div>
      <p className="muted footnote">Times are local to each airport. Prices in USD.</p>
    </section>
  )
}
