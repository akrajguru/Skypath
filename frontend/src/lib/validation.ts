import type { SearchParams } from '../api/types'

export type SearchErrors = Partial<Record<keyof SearchParams, string>>

const IATA = /^[A-Z]{3}$/
const ISO_DATE = /^\d{4}-\d{2}-\d{2}$/

export function normaliseCode(value: string): string {
  return value.trim().toUpperCase()
}

function isRealDate(value: string): boolean {
  if (!ISO_DATE.test(value)) return false
  const d = new Date(`${value}T00:00:00Z`)
  return !Number.isNaN(d.getTime()) && d.toISOString().startsWith(value)
}

/**
 * Client-side validation mirrors the backend rules so most mistakes are caught before a round
 * trip. `knownCodes` is optional: if the airport list failed to load we still let the backend
 * be the judge rather than blocking the user.
 */
export function validateSearch(params: SearchParams, knownCodes?: ReadonlySet<string>): SearchErrors {
  const errors: SearchErrors = {}
  const origin = normaliseCode(params.origin)
  const destination = normaliseCode(params.destination)

  for (const [field, code, label] of [
    ['origin', origin, 'Origin'],
    ['destination', destination, 'Destination'],
  ] as const) {
    if (!code) errors[field] = `${label} is required`
    else if (!IATA.test(code)) errors[field] = `${label} must be a 3-letter airport code (e.g. JFK)`
    else if (knownCodes && knownCodes.size > 0 && !knownCodes.has(code)) errors[field] = `We don't fly to or from "${code}"`
  }

  if (!errors.origin && !errors.destination && origin === destination) {
    errors.destination = 'Destination must be different from origin'
  }

  if (!params.date) errors.date = 'Date is required'
  else if (!isRealDate(params.date)) errors.date = 'Enter a valid date (YYYY-MM-DD)'

  return errors
}

export function hasErrors(errors: SearchErrors): boolean {
  return Object.values(errors).some(Boolean)
}
