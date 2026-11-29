import type { Itinerary } from '../api/types'

export type SortKey = 'duration' | 'price' | 'departure'
export type StopsOption = 'nonstop' | 'one' | 'twoPlus'

export const SORT_OPTIONS: { value: SortKey; label: string }[] = [
  { value: 'duration', label: 'Shortest travel time' },
  { value: 'price', label: 'Lowest price' },
  { value: 'departure', label: 'Earliest departure' },
]

export const STOPS_OPTIONS: { value: StopsOption; label: string }[] = [
  { value: 'nonstop', label: 'Nonstop' },
  { value: 'one', label: '1 Stop' },
  { value: 'twoPlus', label: '2+ Stops' },
]

const SORTERS: Record<SortKey, (a: Itinerary, b: Itinerary) => number> = {
  // The API already returns results by duration (ties by price); keep that as the stable default.
  duration: () => 0,
  price: (a, b) => a.totalPrice - b.totalPrice,
  departure: (a, b) => Date.parse(a.segments[0].departureTime) - Date.parse(b.segments[0].departureTime),
}

export function matchesStops(stops: number, option: StopsOption): boolean {
  if (option === 'nonstop') return stops === 0
  if (option === 'one') return stops === 1
  return stops >= 2
}

/** An empty selection means "no stops filter". Several selected options are combined with OR. */
export function sortAndFilter(itineraries: Itinerary[], sort: SortKey, stops: ReadonlySet<StopsOption>): Itinerary[] {
  const filtered =
    stops.size === 0
      ? [...itineraries]
      : itineraries.filter((it) => [...stops].some((option) => matchesStops(it.stops, option)))
  return filtered.sort(SORTERS[sort])
}
