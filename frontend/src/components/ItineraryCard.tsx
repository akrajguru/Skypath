import type { Itinerary } from '../api/types'
import { arrivesBeforeDepartureLocally, dayOffset, formatDayOffset, formatDuration, formatLocalTime, formatPrice, stopsLabel } from '../lib/format'

interface Props {
  itinerary: Itinerary
  badges?: string[]
}

export function ItineraryCard({ itinerary, badges = [] }: Props) {
  const first = itinerary.segments[0]
  const last = itinerary.segments[itinerary.segments.length - 1]
  const arrivalShift = formatDayOffset(dayOffset(first.departureTime, last.arrivalTime))
  const crossesDateLine = itinerary.segments.some((s) => arrivesBeforeDepartureLocally(s.departureTime, s.arrivalTime))
  const route = [first.origin.code, ...itinerary.segments.map((s) => s.destination.code)].join(' → ')

  return (
    <article className="itinerary" aria-label={`${route}, ${stopsLabel(itinerary.stops)}, ${formatDuration(itinerary.totalDurationMinutes)}`}>
      <header className="itinerary__summary">
        <div className="itinerary__times">
          <span className="time">{formatLocalTime(first.departureTime)}</span>
          <span className="itinerary__line" aria-hidden="true" />
          <span className="time">
            {formatLocalTime(last.arrivalTime)}
            {arrivalShift && (
              <sup className="day-shift" title="Arrival day relative to departure day (local time)">
                {arrivalShift}
              </sup>
            )}
          </span>
        </div>
        <div className="itinerary__meta">
          <span className="route">{route}</span>
          <span className={`stops stops--${Math.min(itinerary.stops, 2)}`}>{stopsLabel(itinerary.stops)}</span>
          {crossesDateLine && (
            <span className="badge badge--muted" title="Local arrival time is earlier than local departure time">
              Crosses date line
            </span>
          )}
          {badges.map((b) => (
            <span key={b} className="badge">
              {b}
            </span>
          ))}
        </div>
        <div className="itinerary__totals">
          <span className="price">{formatPrice(itinerary.totalPrice)}</span>
          <span className="duration">{formatDuration(itinerary.totalDurationMinutes)} total</span>
        </div>
      </header>

      <ol className="segments">
        {itinerary.segments.map((segment, i) => {
          const layover = itinerary.layovers[i]
          const shift = formatDayOffset(dayOffset(segment.departureTime, segment.arrivalTime))
          return (
            <li key={segment.flightNumber + segment.departureTime}>
              <div className="segment">
                <div className="segment__flight">
                  <strong>{segment.flightNumber}</strong>
                  <span>
                    {segment.airline} · {segment.aircraft}
                  </span>
                </div>
                <div className="segment__leg">
                  <span>
                    <strong>{formatLocalTime(segment.departureTime)}</strong> {segment.origin.code}
                    <small> {segment.origin.city}</small>
                  </span>
                  <span className="segment__duration">{formatDuration(segment.durationMinutes)}</span>
                  <span>
                    <strong>{formatLocalTime(segment.arrivalTime)}</strong>
                    {shift && <sup className="day-shift">{shift}</sup>} {segment.destination.code}
                    <small> {segment.destination.city}</small>
                  </span>
                </div>
                <div className="segment__price">{formatPrice(segment.price)}</div>
              </div>
              {layover && (
                <div className={`layover ${layover.international ? 'layover--intl' : ''}`}>
                  {formatDuration(layover.durationMinutes)} layover in {layover.airport.city} ({layover.airport.code})
                  {layover.international && <span className="badge badge--muted">International connection</span>}
                </div>
              )}
            </li>
          )
        })}
      </ol>
    </article>
  )
}
