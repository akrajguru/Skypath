import type { Itinerary } from '../api/types'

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
