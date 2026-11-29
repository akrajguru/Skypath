import { useCallback, useEffect, useRef, useState } from 'react'
import { ApiRequestError, fetchAirports, searchItineraries } from './api/client'
import type { Airport, SearchParams, SearchResponse } from './api/types'
import { Results } from './components/Results'
import { SearchForm } from './components/SearchForm'
import type { SearchErrors } from './lib/validation'

type SearchState =
  | { status: 'idle' }
  | { status: 'loading' }
  | { status: 'success'; data: SearchResponse }
  | { status: 'error'; error: ApiRequestError }

const DEFAULTS: SearchParams = { origin: '', destination: '', date: '2024-03-15' }

/** Search parameters live in the URL so a result page can be bookmarked or shared. */
function paramsFromUrl(): SearchParams | null {
  const q = new URLSearchParams(window.location.search)
  const origin = q.get('origin')
  const destination = q.get('destination')
  const date = q.get('date')
  return origin && destination && date ? { origin, destination, date } : null
}

function toFieldErrors(error: ApiRequestError): SearchErrors {
  const out: SearchErrors = {}
  for (const fe of error.fieldErrors) {
    if (fe.field === 'origin' || fe.field === 'destination' || fe.field === 'date') out[fe.field] = fe.message
  }
  return out
}

export default function App() {
  const [airports, setAirports] = useState<Airport[]>([])
  const [airportsError, setAirportsError] = useState(false)
  const [state, setState] = useState<SearchState>({ status: 'idle' })
  const [lastParams, setLastParams] = useState<SearchParams | null>(null)
  const inFlight = useRef<AbortController | null>(null)
  const [initial] = useState<SearchParams>(() => paramsFromUrl() ?? DEFAULTS)

  useEffect(() => {
    const controller = new AbortController()
    fetchAirports(controller.signal)
      .then(setAirports)
      .catch((err) => {
        if (!(err instanceof DOMException)) setAirportsError(true)
      })
    return () => controller.abort()
  }, [])

  const runSearch = useCallback(async (params: SearchParams) => {
    inFlight.current?.abort() // a newer search supersedes an older one
    const controller = new AbortController()
    inFlight.current = controller
    setLastParams(params)
    setState({ status: 'loading' })
    window.history.replaceState(null, '', `?${new URLSearchParams({ ...params })}`)
    try {
      const data = await searchItineraries(params, controller.signal)
      setState({ status: 'success', data })
    } catch (err) {
      if (err instanceof DOMException && err.name === 'AbortError') return
      const error = err instanceof ApiRequestError ? err : new ApiRequestError('UNKNOWN', 'Something unexpected went wrong.')
      setState({ status: 'error', error })
    }
  }, [])

  useEffect(() => {
    const fromUrl = paramsFromUrl()
    // Syncing from an external source (the URL) on mount is exactly what effects are for.
    // oxlint-disable-next-line react/set-state-in-effect
    if (fromUrl) void runSearch(fromUrl)
  }, [runSearch])

  const serverErrors = state.status === 'error' ? toFieldErrors(state.error) : {}
  const isFieldError = state.status === 'error' && state.error.fieldErrors.length > 0

  return (
    <div className="app">
      <header className="app__header">
        <h1>
          <span aria-hidden="true">✈</span> SkyPath
        </h1>
        <p>Find direct flights and connections with up to two stops.</p>
      </header>

      <main>
        <SearchForm airports={airports} initial={initial} loading={state.status === 'loading'} serverErrors={serverErrors} onSearch={runSearch} />
        {airportsError && (
          <p className="notice" role="status">
            Airport suggestions are unavailable right now, but you can still search by airport code.
          </p>
        )}

        {state.status === 'loading' && (
          <div className="state" role="status" aria-live="polite">
            <span className="spinner" aria-hidden="true" /> Searching for the best connections…
          </div>
        )}

        {state.status === 'error' && !isFieldError && (
          <div className="state state--error" role="alert">
            <h2>We couldn't complete your search</h2>
            <p>{state.error.message}</p>
            {lastParams && (
              <button type="button" onClick={() => void runSearch(lastParams)}>
                Try again
              </button>
            )}
          </div>
        )}

        {state.status === 'success' && <Results data={state.data} />}

        {state.status === 'idle' && (
          <div className="state state--idle">
            <p>Try JFK → LAX, SFO → NRT, BOS → SEA or SYD → LAX on 15 March 2024.</p>
          </div>
        )}
      </main>
    </div>
  )
}
