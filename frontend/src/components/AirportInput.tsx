import type { Airport } from '../api/types'

interface Props {
  id: string
  label: string
  value: string
  onChange: (value: string) => void
  airports: Airport[]
  error?: string
}

/** Free-text code input with native autocomplete from the airport list (keyboard and mobile friendly). */
export function AirportInput({ id, label, value, onChange, airports, error }: Props) {
  const listId = `${id}-airports`
  const errorId = `${id}-error`
  const match = airports.find((a) => a.code === value.trim().toUpperCase())
  return (
    <div className={`field ${error ? 'field--invalid' : ''}`}>
      <label htmlFor={id}>{label}</label>
      <input
        id={id}
        name={id}
        value={value}
        onChange={(e) => onChange(e.target.value.toUpperCase())}
        list={listId}
        placeholder="e.g. JFK"
        maxLength={3}
        autoComplete="off"
        spellCheck={false}
        aria-invalid={Boolean(error)}
        aria-describedby={error ? errorId : undefined}
      />
      <datalist id={listId}>
        {airports.map((a) => (
          <option key={a.code} value={a.code}>
            {a.city} – {a.name}
          </option>
        ))}
      </datalist>
      {error ? (
        <span id={errorId} className="field__error" role="alert">
          {error}
        </span>
      ) : (
        <span className="field__hint">{match ? `${match.city}, ${match.country}` : ' '}</span>
      )}
    </div>
  )
}
