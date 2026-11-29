export interface Airport {
  code: string
  name: string
  city: string
  country: string
  timezone: string
}

export interface Segment {
  flightNumber: string
  airline: string
  aircraft: string
  origin: Airport
  destination: Airport
  /** ISO-8601 local time at the origin, with UTC offset, e.g. 2024-03-15T08:30:00-04:00 */
  departureTime: string
  /** ISO-8601 local time at the destination, with UTC offset */
  arrivalTime: string
  durationMinutes: number
  price: number
}

export interface Layover {
  airport: Airport
  durationMinutes: number
  international: boolean
}

export interface Itinerary {
  id: string
  stops: number
  segments: Segment[]
  layovers: Layover[]
  totalDurationMinutes: number
  totalPrice: number
}

export interface SearchResponse {
  origin: Airport
  destination: Airport
  date: string
  count: number
  itineraries: Itinerary[]
}

export interface FieldError {
  field: string
  message: string
}

export interface ApiErrorBody {
  status: number
  code: string
  message: string
  fieldErrors: FieldError[]
}

export interface SearchParams {
  origin: string
  destination: string
  date: string
}
