import type { Airport, ApiErrorBody, FieldError, SearchParams, SearchResponse } from './types'

/** Every failure the UI may need to show, normalised to one shape. */
export class ApiRequestError extends Error {
  readonly code: string
  readonly status: number
  readonly fieldErrors: FieldError[]

  constructor(code: string, message: string, status = 0, fieldErrors: FieldError[] = []) {
    super(message)
    this.name = 'ApiRequestError'
    this.code = code
    this.status = status
    this.fieldErrors = fieldErrors
  }
}

const BASE = import.meta.env.VITE_API_BASE ?? '/api'

function isApiErrorBody(value: unknown): value is ApiErrorBody {
  return typeof value === 'object' && value !== null && 'code' in value && 'message' in value
}

async function getJson<T>(path: string, signal?: AbortSignal): Promise<T> {
  let response: Response
  try {
    response = await fetch(`${BASE}${path}`, { signal, headers: { Accept: 'application/json' } })
  } catch (err) {
    if (err instanceof DOMException && err.name === 'AbortError') throw err
    throw new ApiRequestError('NETWORK_ERROR', 'Could not reach the flight search service. Check that it is running and try again.')
  }

  let body: unknown = null
  try {
    body = await response.json()
  } catch {
    // Non-JSON body (e.g. a proxy error page) – handled below.
  }

  if (!response.ok) {
    if (isApiErrorBody(body)) {
      throw new ApiRequestError(body.code, body.message, response.status, body.fieldErrors ?? [])
    }
    throw new ApiRequestError('HTTP_ERROR', `The server responded with an unexpected error (${response.status}).`, response.status)
  }
  if (body === null) {
    throw new ApiRequestError('BAD_RESPONSE', 'The server sent a response we could not read.', response.status)
  }
  return body as T
}

export function fetchAirports(signal?: AbortSignal): Promise<Airport[]> {
  return getJson<Airport[]>('/airports', signal)
}

export function searchItineraries(params: SearchParams, signal?: AbortSignal): Promise<SearchResponse> {
  const query = new URLSearchParams({
    origin: params.origin,
    destination: params.destination,
    date: params.date,
  })
  return getJson<SearchResponse>(`/search?${query}`, signal)
}
