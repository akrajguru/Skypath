import { useState, type FormEvent } from 'react'
import type { Airport, SearchParams } from '../api/types'
import { hasErrors, normaliseCode, validateSearch, type SearchErrors } from '../lib/validation'
import { AirportInput } from './AirportInput'

interface Props {
  airports: Airport[]
  initial: SearchParams
  loading: boolean
  serverErrors: SearchErrors
  onSearch: (params: SearchParams) => void
}

export function SearchForm({ airports, initial, loading, serverErrors, onSearch }: Props) {
  const [values, setValues] = useState<SearchParams>(initial)
  const [errors, setErrors] = useState<SearchErrors>({})
  const [submitted, setSubmitted] = useState(false)
  // Server-side errors describe the last submitted values; hide them for fields edited since.
  const [edited, setEdited] = useState<ReadonlySet<keyof SearchParams>>(new Set())
  const knownCodes = new Set(airports.map((a) => a.code))

  const update = (field: keyof SearchParams) => (value: string) => {
    const next = { ...values, [field]: value }
    setValues(next)
    setEdited((prev) => new Set(prev).add(field))
    // Validate live only after the first submit, so we don't nag while the user is still typing.
    if (submitted) setErrors(validateSearch(next, knownCodes))
  }

  const swap = () => {
    const next = { ...values, origin: values.destination, destination: values.origin }
    setValues(next)
    setEdited(new Set(['origin', 'destination']))
    if (submitted) setErrors(validateSearch(next, knownCodes))
  }

  const submit = (e: FormEvent) => {
    e.preventDefault()
    setSubmitted(true)
    const found = validateSearch(values, knownCodes)
    setErrors(found)
    setEdited(new Set())
    if (!hasErrors(found)) {
      onSearch({ origin: normaliseCode(values.origin), destination: normaliseCode(values.destination), date: values.date })
    }
  }

  const visibleServerErrors = Object.fromEntries(
    Object.entries(serverErrors).filter(([field]) => !edited.has(field as keyof SearchParams)),
  ) as SearchErrors
  const shown: SearchErrors = { ...visibleServerErrors, ...errors }

  return (
    <form className="search-form" onSubmit={submit} noValidate aria-label="Flight search">
      <AirportInput id="origin" label="From" value={values.origin} onChange={update('origin')} airports={airports} error={shown.origin} />
      <button type="button" className="swap" onClick={swap} aria-label="Swap origin and destination" title="Swap">
        ⇄
      </button>
      <AirportInput id="destination" label="To" value={values.destination} onChange={update('destination')} airports={airports} error={shown.destination} />
      <div className={`field ${shown.date ? 'field--invalid' : ''}`}>
        <label htmlFor="date">Departure date</label>
        <input
          id="date"
          type="date"
          value={values.date}
          onChange={(e) => update('date')(e.target.value)}
          aria-invalid={Boolean(shown.date)}
          aria-describedby={shown.date ? 'date-error' : undefined}
        />
        {shown.date ? (
          <span id="date-error" className="field__error" role="alert">
            {shown.date}
          </span>
        ) : (
          <span className="field__hint">Schedule covers 15 Mar 2024</span>
        )}
      </div>
      <button type="submit" className="primary" disabled={loading}>
        {loading ? 'Searching…' : 'Search flights'}
      </button>
    </form>
  )
}
