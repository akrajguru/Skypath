import { render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import App from './App'
import type { Airport, Itinerary, SearchResponse } from './api/types'

const jfk: Airport = { code: 'JFK', name: 'John F. Kennedy International', city: 'New York', country: 'US', timezone: 'America/New_York' }
const ord: Airport = { code: 'ORD', name: "O'Hare International", city: 'Chicago', country: 'US', timezone: 'America/Chicago' }
const lax: Airport = { code: 'LAX', name: 'Los Angeles International', city: 'Los Angeles', country: 'US', timezone: 'America/Los_Angeles' }

const direct: Itinerary = {
  id: 'SP101',
  stops: 0,
  segments: [
    {
      flightNumber: 'SP101', airline: 'SkyPath Airways', aircraft: 'A320', origin: jfk, destination: lax,
      departureTime: '2024-03-15T08:30:00-04:00', arrivalTime: '2024-03-15T11:45:00-07:00', durationMinutes: 375, price: 299,
    },
  ],
  layovers: [],
  totalDurationMinutes: 375,
  totalPrice: 299,
}

const oneStop: Itinerary = {
  id: 'SP110-SP120',
  stops: 1,
  segments: [
    {
      flightNumber: 'SP110', airline: 'SkyPath Airways', aircraft: 'B737', origin: jfk, destination: ord,
      departureTime: '2024-03-15T06:00:00-04:00', arrivalTime: '2024-03-15T07:30:00-05:00', durationMinutes: 150, price: 150,
    },
    {
      flightNumber: 'SP120', airline: 'SkyPath Airways', aircraft: 'A321', origin: ord, destination: lax,
      departureTime: '2024-03-15T08:30:00-05:00', arrivalTime: '2024-03-15T10:30:00-07:00', durationMinutes: 240, price: 120,
    },
  ],
  layovers: [{ airport: ord, durationMinutes: 60, international: false }],
  totalDurationMinutes: 450,
  totalPrice: 270,
}

function json(body: unknown, status = 200): Response {
  return new Response(JSON.stringify(body), { status, headers: { 'Content-Type': 'application/json' } })
}

function mockApi(search: (url: URL) => Response | Promise<Response>) {
  vi.stubGlobal(
    'fetch',
    vi.fn(async (input: RequestInfo | URL) => {
      const url = new URL(String(input), 'http://localhost')
      if (url.pathname === '/api/airports') return json([jfk, lax, ord])
      return search(url)
    }),
  )
}

/** The results summary splits the count into <strong>, so match on the paragraph's full text. */
function findSummary(pattern: RegExp) {
  return screen.findByText((_, el) => el?.tagName === 'P' && pattern.test(el.textContent ?? ''))
}

async function fillAndSubmit(origin: string, destination: string) {
  const user = userEvent.setup()
  if (origin) await user.type(screen.getByLabelText('From'), origin)
  if (destination) await user.type(screen.getByLabelText('To'), destination)
  await user.click(screen.getByRole('button', { name: /search flights/i }))
  return user
}

describe('App', () => {
  beforeEach(() => window.history.replaceState(null, '', '/'))
  afterEach(() => vi.unstubAllGlobals())

  it('shows results with segments, layovers, totals and badges', async () => {
    const response: SearchResponse = { origin: jfk, destination: lax, date: '2024-03-15', count: 2, itineraries: [direct, oneStop] }
    mockApi(() => json(response))
    render(<App />)

    await fillAndSubmit('jfk', 'lax')

    expect(await findSummary(/2 itineraries/)).toBeInTheDocument()
    expect(screen.getByText('1h layover in Chicago (ORD)')).toBeInTheDocument()
    expect(screen.getAllByText('$299.00')).toHaveLength(2) // itinerary total + its only segment
    expect(screen.getByText('6h 15m total')).toBeInTheDocument()
    expect(screen.getByText('Fastest')).toBeInTheDocument()
    expect(screen.getByText('Cheapest')).toBeInTheDocument()
    expect(window.location.search).toContain('origin=JFK')
  })

  it('shows a loading state while searching', async () => {
    let resolve!: (r: Response) => void
    mockApi(() => new Promise<Response>((r) => (resolve = r)))
    render(<App />)

    await fillAndSubmit('JFK', 'LAX')
    expect(screen.getByRole('status')).toHaveTextContent(/searching/i)
    expect(screen.getByRole('button', { name: /searching/i })).toBeDisabled()

    resolve(json({ origin: jfk, destination: lax, date: '2024-03-15', count: 0, itineraries: [] }))
    expect(await screen.findByText('No flights found')).toBeInTheDocument()
  })

  it('validates input before calling the API', async () => {
    const search = vi.fn(() => json({}))
    mockApi(search)
    render(<App />)
    await waitFor(() => expect(fetch).toHaveBeenCalledTimes(1)) // airports loaded

    await fillAndSubmit('JFK', 'JFK')
    expect(await screen.findByText(/must be different/)).toBeInTheDocument()

    await fillAndSubmit('', '')
    expect(search).not.toHaveBeenCalled()
  })

  it('shows server field errors next to the field', async () => {
    mockApi(() =>
      json({ status: 400, code: 'UNKNOWN_AIRPORT', message: "Unknown airport code 'JFK'", fieldErrors: [{ field: 'origin', message: "Unknown airport code 'JFK'" }] }, 400),
    )
    render(<App />)
    await fillAndSubmit('JFK', 'LAX')
    expect(await screen.findByText("Unknown airport code 'JFK'")).toBeInTheDocument()
  })

  it('shows a friendly message and retry when the API is down', async () => {
    let calls = 0
    mockApi(() => {
      calls += 1
      if (calls === 1) throw new TypeError('Failed to fetch')
      return json({ origin: jfk, destination: lax, date: '2024-03-15', count: 1, itineraries: [direct] })
    })
    render(<App />)
    const user = await fillAndSubmit('JFK', 'LAX')

    expect(await screen.findByRole('alert')).toHaveTextContent(/could not reach/i)
    await user.click(screen.getByRole('button', { name: /try again/i }))
    expect(await findSummary(/1 itinerary\b/)).toBeInTheDocument()
  })

  it('filters to direct flights and re-sorts by price', async () => {
    mockApi(() => json({ origin: jfk, destination: lax, date: '2024-03-15', count: 2, itineraries: [direct, oneStop] }))
    render(<App />)
    const user = await fillAndSubmit('JFK', 'LAX')
    await findSummary(/2 itineraries/)

    await user.selectOptions(screen.getByLabelText(/sort by/i), 'price')
    let cards = screen.getAllByRole('article')
    expect(cards[0]).toHaveAccessibleName(/1 stop/)

    await user.selectOptions(screen.getByLabelText(/stops/i), '0')
    cards = screen.getAllByRole('article')
    expect(cards).toHaveLength(1)
    expect(cards[0]).toHaveAccessibleName(/Direct/)
  })
})
