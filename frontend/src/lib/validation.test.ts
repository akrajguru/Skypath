import { describe, expect, it } from 'vitest'
import { hasErrors, validateSearch } from './validation'

const known = new Set(['JFK', 'LAX', 'SFO'])

describe('validateSearch', () => {
  it('accepts a valid search, case-insensitively', () => {
    expect(hasErrors(validateSearch({ origin: 'jfk', destination: 'LAX', date: '2024-03-15' }, known))).toBe(false)
  })

  it('requires every field', () => {
    const errors = validateSearch({ origin: '', destination: '', date: '' }, known)
    expect(errors.origin).toMatch(/required/)
    expect(errors.destination).toMatch(/required/)
    expect(errors.date).toMatch(/required/)
  })

  it('rejects malformed codes', () => {
    expect(validateSearch({ origin: 'J1K', destination: 'LAX', date: '2024-03-15' }, known).origin).toMatch(/3-letter/)
  })

  it('rejects codes not in the airport list', () => {
    expect(validateSearch({ origin: 'XXX', destination: 'LAX', date: '2024-03-15' }, known).origin).toMatch(/XXX/)
  })

  it('defers to the server when the airport list is unavailable', () => {
    expect(hasErrors(validateSearch({ origin: 'XXX', destination: 'LAX', date: '2024-03-15' }))).toBe(false)
  })

  it('rejects identical origin and destination', () => {
    expect(validateSearch({ origin: 'JFK', destination: 'jfk', date: '2024-03-15' }, known).destination).toMatch(/different/)
  })

  it('rejects impossible dates', () => {
    expect(validateSearch({ origin: 'JFK', destination: 'LAX', date: '2024-02-30' }, known).date).toBeDefined()
    expect(validateSearch({ origin: 'JFK', destination: 'LAX', date: '15/03/2024' }, known).date).toBeDefined()
  })
})
