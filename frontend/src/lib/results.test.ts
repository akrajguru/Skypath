import { describe, expect, it } from 'vitest'
import type { Itinerary } from '../api/types'
import { sortAndFilter } from './results'

const it_ = (id: string, stops: number, minutes: number, price: number, dep: string): Itinerary => ({
  id,
  stops,
  totalDurationMinutes: minutes,
  totalPrice: price,
  layovers: [],
  segments: [{ departureTime: dep } as Itinerary['segments'][number]],
})

const data = [
  it_('A', 0, 300, 500, '2024-03-15T10:00:00-04:00'),
  it_('B', 1, 400, 200, '2024-03-15T06:00:00-04:00'),
  it_('C', 2, 500, 300, '2024-03-15T07:00:00-07:00'), // 14:00Z, after A in real time
]

describe('sortAndFilter', () => {
  it('keeps server order for duration', () => {
    expect(sortAndFilter(data, 'duration', 'any').map((i) => i.id)).toEqual(['A', 'B', 'C'])
  })
  it('sorts by price', () => {
    expect(sortAndFilter(data, 'price', 'any').map((i) => i.id)).toEqual(['B', 'C', 'A'])
  })
  it('sorts by real departure instant, not local clock', () => {
    expect(sortAndFilter(data, 'departure', 'any').map((i) => i.id)).toEqual(['B', 'A', 'C'])
  })
  it('filters by maximum stops without mutating input', () => {
    expect(sortAndFilter(data, 'duration', '1').map((i) => i.id)).toEqual(['A', 'B'])
    expect(data.map((i) => i.id)).toEqual(['A', 'B', 'C'])
  })
})
