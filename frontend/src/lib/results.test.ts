import { describe, expect, it } from 'vitest'
import type { Itinerary } from '../api/types'
import { sortAndFilter, type StopsOption } from './results'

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

const none = new Set<StopsOption>()
const ids = (list: Itinerary[]) => list.map((i) => i.id)

describe('sortAndFilter', () => {
  it('keeps server order for duration', () => {
    expect(ids(sortAndFilter(data, 'duration', none))).toEqual(['A', 'B', 'C'])
  })
  it('sorts by price', () => {
    expect(ids(sortAndFilter(data, 'price', none))).toEqual(['B', 'C', 'A'])
  })
  it('sorts by real departure instant, not local clock', () => {
    expect(ids(sortAndFilter(data, 'departure', none))).toEqual(['B', 'A', 'C'])
  })
  it('filters by each stops option without mutating input', () => {
    expect(ids(sortAndFilter(data, 'duration', new Set<StopsOption>(['nonstop'])))).toEqual(['A'])
    expect(ids(sortAndFilter(data, 'duration', new Set<StopsOption>(['one'])))).toEqual(['B'])
    expect(ids(sortAndFilter(data, 'duration', new Set<StopsOption>(['twoPlus'])))).toEqual(['C'])
    expect(ids(data)).toEqual(['A', 'B', 'C'])
  })
  it('combines several stops options with OR', () => {
    expect(ids(sortAndFilter(data, 'duration', new Set<StopsOption>(['nonstop', 'twoPlus'])))).toEqual(['A', 'C'])
  })
})
