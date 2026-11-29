import { describe, expect, it } from 'vitest'
import { arrivesBeforeDepartureLocally, dayOffset, formatDayOffset, formatDuration, formatLocalTime, stopsLabel } from './format'

describe('formatDuration', () => {
  it.each([
    [45, '45m'],
    [120, '2h'],
    [375, '6h 15m'],
    [0, '0m'],
  ])('%i minutes -> %s', (minutes, expected) => expect(formatDuration(minutes)).toBe(expected))
})

describe('formatLocalTime', () => {
  it('shows the airport-local clock regardless of the browser time zone', () => {
    expect(formatLocalTime('2024-03-15T08:30:00-04:00')).toBe('08:30')
    expect(formatLocalTime('2024-03-16T06:00:00+11:00')).toBe('06:00')
  })
})

describe('dayOffset', () => {
  it('is +1 for an overnight arrival', () => {
    expect(dayOffset('2024-03-15T22:00:00-07:00', '2024-03-16T06:30:00-04:00')).toBe(1)
  })
  it('is 0 or negative when crossing the date line eastbound', () => {
    // SYD 10:00 on the 15th -> LAX 06:00 on the 15th: same calendar day, earlier clock.
    expect(dayOffset('2024-03-15T10:00:00+11:00', '2024-03-15T06:00:00-07:00')).toBe(0)
    expect(dayOffset('2024-03-16T01:00:00+11:00', '2024-03-15T20:00:00-07:00')).toBe(-1)
  })
  it('formats offsets', () => {
    expect(formatDayOffset(0)).toBe('')
    expect(formatDayOffset(1)).toBe('+1')
    expect(formatDayOffset(-1)).toBe('-1')
  })
})

describe('stopsLabel', () => {
  it('labels stops', () => {
    expect(stopsLabel(0)).toBe('Direct')
    expect(stopsLabel(1)).toBe('1 stop')
    expect(stopsLabel(2)).toBe('2 stops')
  })
})

describe('arrivesBeforeDepartureLocally', () => {
  it('detects eastbound date line crossings', () => {
    expect(arrivesBeforeDepartureLocally('2024-03-15T21:00:00+11:00', '2024-03-15T18:00:00-07:00')).toBe(true)
    expect(arrivesBeforeDepartureLocally('2024-03-15T08:30:00-04:00', '2024-03-15T11:45:00-07:00')).toBe(false)
  })
})
