/** "375" -> "6h 15m"; "45" -> "45m"; "120" -> "2h". */
export function formatDuration(totalMinutes: number): string {
  const h = Math.floor(totalMinutes / 60)
  const m = totalMinutes % 60
  if (h === 0) return `${m}m`
  if (m === 0) return `${h}h`
  return `${h}h ${m}m`
}

/**
 * Local wall-clock time as printed on the ticket. We read it straight from the ISO string rather
 * than going through `Date`, which would convert to the *browser's* zone and show the wrong time.
 */
export function formatLocalTime(iso: string): string {
  const match = /T(\d{2}):(\d{2})/.exec(iso)
  return match ? `${match[1]}:${match[2]}` : iso
}

export function localDate(iso: string): string {
  return iso.slice(0, 10)
}

/** "2024-03-15" -> "Fri, 15 Mar 2024" (computed in UTC so the browser's zone cannot shift the day). */
export function formatDate(isoDate: string): string {
  const d = new Date(`${isoDate.slice(0, 10)}T00:00:00Z`)
  if (Number.isNaN(d.getTime())) return isoDate
  return d.toLocaleDateString('en-GB', { weekday: 'short', day: 'numeric', month: 'short', year: 'numeric', timeZone: 'UTC' })
}

/**
 * Difference in *local calendar days* between two local timestamps, e.g. +1 for an overnight
 * arrival, or -1 when crossing the date line eastbound (SYD -> LAX).
 */
export function dayOffset(fromIso: string, toIso: string): number {
  const from = Date.parse(`${localDate(fromIso)}T00:00:00Z`)
  const to = Date.parse(`${localDate(toIso)}T00:00:00Z`)
  return Math.round((to - from) / 86_400_000)
}

export function formatDayOffset(offset: number): string {
  if (offset === 0) return ''
  return offset > 0 ? `+${offset}` : `${offset}`
}

const currency = new Intl.NumberFormat('en-US', { style: 'currency', currency: 'USD' })

export function formatPrice(amount: number): string {
  return currency.format(amount)
}

export function stopsLabel(stops: number): string {
  if (stops === 0) return 'Direct'
  return stops === 1 ? '1 stop' : `${stops} stops`
}

/**
 * True when the local arrival timestamp reads earlier than the local departure one, which only
 * happens when flying east across the International Date Line (e.g. SYD -> LAX).
 */
export function arrivesBeforeDepartureLocally(departureIso: string, arrivalIso: string): boolean {
  return arrivalIso.slice(0, 19) < departureIso.slice(0, 19)
}
