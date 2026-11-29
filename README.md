# SkyPath – Flight Connection Search

A prototype flight search engine: given an origin, destination and date, it finds every valid
itinerary with up to two stops in the provided `flights.json` schedule, applying real connection
rules and correct time-zone arithmetic.

- **Backend:** Java 21, Spring Boot 3 (REST)
- **Frontend:** React 19 + TypeScript, built with Vite, served by nginx
- **Infra:** Docker Compose

---

## Running it

### With Docker (recommended)

```bash
docker-compose up --build      # or: docker compose up --build
```

| Service  | URL                                    |
|----------|----------------------------------------|
| Web app  | http://localhost:3000                  |
| REST API | http://localhost:8080/api              |
| Health   | http://localhost:8080/actuator/health  |

The frontend's nginx proxies `/api` to the backend, so the browser only talks to one origin.

### Without Docker

Requirements: JDK 21+, Maven 3.9+, Node 20+.

```bash
# Terminal 1 – backend (reads ../flights.json by default)
cd backend
mvn spring-boot:run

# Terminal 2 – frontend dev server on http://localhost:5173 (proxies /api to :8080)
cd frontend
npm install
npm run dev
```

### Tests

```bash
cd backend  && mvn test        # 55 tests: rules, search, caching, data loading, API, the 6 assignment scenarios
cd frontend && npm test        # 28 tests: validation, formatting, sorting and stop filters, UI states
```

---

## API

### `GET /api/search?origin=JFK&destination=LAX&date=2024-03-15`

Codes are case-insensitive. Returns itineraries sorted by total travel time (then price, then
fewer stops, then earliest departure, so the order is deterministic).

```jsonc
{
  "origin": { "code": "JFK", "name": "...", "city": "New York", "country": "US", "timezone": "America/New_York" },
  "destination": { "code": "LAX", ... },
  "date": "2024-03-15",
  "count": 24,
  "itineraries": [
    {
      "id": "SP110-SP120",
      "stops": 1,
      "segments": [
        {
          "flightNumber": "SP110", "airline": "SkyPath Airways", "aircraft": "A319",
          "origin": { "code": "JFK", ... }, "destination": { "code": "ORD", ... },
          "departureTime": "2024-03-15T07:00:00-04:00",   // local time + UTC offset
          "arrivalTime":   "2024-03-15T08:30:00-05:00",
          "durationMinutes": 150, "price": 189.00
        },
        ...
      ],
      "layovers": [ { "airport": { "code": "ORD", ... }, "durationMinutes": 45, "international": false } ],
      "totalDurationMinutes": 450,
      "totalPrice": 414.00
    }
  ]
}
```

### `GET /api/airports`

All airports (used by the UI for autocomplete and client-side validation).

### Errors

Every error uses one shape, with a machine-readable `code` and per-field messages the UI shows
next to the offending input:

```json
{ "status": 400, "code": "UNKNOWN_AIRPORT", "message": "Unknown airport code 'XXX'",
  "fieldErrors": [ { "field": "origin", "message": "Unknown airport code 'XXX'" } ] }
```

| Situation                            | Status | `code`                         |
|--------------------------------------|--------|--------------------------------|
| Missing / malformed origin, destination or date (all reported at once) | 400 | `VALIDATION_ERROR` |
| Well-formed code not in the dataset  | 400    | `UNKNOWN_AIRPORT`              |
| Origin equals destination            | 400    | `SAME_ORIGIN_AND_DESTINATION`  |
| Valid search, nothing found          | 200    | – (`count: 0`)                 |
| Backend unreachable (via nginx)      | 503    | `BACKEND_UNAVAILABLE`          |

---

## Assignment test cases

All six are automated in `backend/src/test/java/com/skypath/search/DatasetScenarioTest.java`
against the real dataset.

| # | Search | Result |
|---|--------|--------|
| 1 | JFK → LAX | 24 itineraries: 3 direct, 12 one-stop, 9 two-stop (all via US airports; see assumption 2) |
| 2 | SFO → NRT | 6 itineraries. The one-stop SFO→LAX→NRT (SP998 + SP500) has a layover of **exactly 90 min** and is included (minimums are inclusive). Every SFO→…→LAX→NRT connection uses the 90-minute international minimum even when the inbound leg is domestic. |
| 3 | BOS → SEA | No direct flight; 13 itineraries via DEN, DFW, ORD, ATL, MIA, LAX, SFO |
| 4 | JFK → JFK | `400 SAME_ORIGIN_AND_DESTINATION` (the form also blocks it before calling the API) |
| 5 | XXX → LAX | `400 UNKNOWN_AIRPORT`, shown inline under the *From* field |
| 6 | SYD → LAX | 2 direct flights of 15h each, e.g. departs 21:00 Sydney, arrives 18:00 the same date in LA. The UI tags these "Crosses date line". |

In addition, the search was cross-checked against an independent brute-force implementation over
**all 600 ordered airport pairs** for 2024-03-15 (2,455 itineraries with the current rules, including
the domestic-only rule); results matched exactly.

---

## Architecture

```
skypath/
├── backend/                     Spring Boot service
│   └── src/main/java/com/skypath/
│       ├── domain/              Airport, Flight, FlightNetwork (immutable, indexed)
│       ├── data/                FlightDataLoader – parses & sanitises flights.json
│       ├── search/              ConnectionRules, ItinerarySearchService, Itinerary, Layover
│       ├── api/                 Controller, DTOs, request validation, error handling
│       └── config/              Wiring, search-result caching, typed configuration properties
├── frontend/                    React + TS (Vite), nginx in Docker
│   └── src/
│       ├── api/                 Typed client + response types
│       ├── lib/                 Pure logic: validation, formatting, sorting, stop filters (unit tested)
│       └── components/          SearchForm, AirportInput, Results, ItineraryCard
├── docker-compose.yml
└── flights.json
```

### Key decisions

**Time zones are resolved once, at load time.** Every `Flight` holds `ZonedDateTime`s in its own
airport's zone. All comparisons and durations go through real instants, so the 30-minute
PHX→LAX hop (Arizona ignores DST), overnight flights and the SYD→LAX date-line crossing need no
special cases. The API returns ISO timestamps **with offsets** so the client can display local
time verbatim; the frontend deliberately reads the clock from the string instead of using
`new Date()`, which would convert into the *viewer's* zone and show wrong times.

**The search is a depth-limited DFS over flights, not airports.** The state is "the flight I just
landed on", which is what connection rules depend on. At load time each airport's departures are
sorted by instant, so the first flights of the day are found with a binary search on the local
departure date instead of a scan of every departure, and finding legal onward flights is a binary search for `arrival + min layover`
plus a scan up to `arrival + 6h`: work scales with the number of *legal* connections, not with the
whole schedule. Airports are never revisited within an itinerary (no A→B→A→C loops),
expansion stops at the destination and at three segments, and when origin and destination are in
the same country the search never steps into another country (assumption 2).

The 6-hour cap is what makes this cheap: a full graph search (Dijkstra/A\*) is unnecessary because
we need *all* valid itineraries, not just the best one, and the layover window keeps the branching
factor small. For this dataset a full HTTP round trip for a search takes about 2 ms locally after warm-up.

**Search results are cached.** `ItinerarySearchService.search` is `@Cacheable("searches")`, keyed on
origin, destination and date, backed by Caffeine with `maximumSize=100` (`application.yml`). The
schedule is static after startup, so cached entries never go stale. Failed searches (unknown
airport, same origin and destination) throw and are not cached. `SearchCachingTest` covers this
against the real Spring context.

**Business rules live in one small class.** `ConnectionRules` owns min/max layovers and the
domestic test; it is configured from `application.yml`, validated on construction, and unit tested
at the exact boundaries (44/45, 89/90, 360/361 minutes).

**The dataset is untrusted input.** The loader logs and skips bad records instead of failing
startup. Quirks found in the supplied file:

| Record | Problem | Handling |
|--------|---------|----------|
| SP995 | Origin `JKF` (typo, not an airport) | Skipped with a warning – guessing `JFK` would be inventing data |
| SP995, SP996, SP998 | `price` is a string (`"289.00"`, `"99"`) | Parsed as a decimal; SP998 is needed for the SFO→LAX→NRT result |
| SP503, SP513 | Depart 2024-03-16; arrival clock earlier than departure | Valid once zones are applied (date line); kept |
| SP300–302 | PHX→LAX in 30 min | Correct: Arizona stays on MST, equal to PDT in March |

The loader also guards against unknown time zones, malformed timestamps, negative prices,
arrival-before-departure in real time, self-loops and duplicates.

**Money is `BigDecimal`** on the backend to avoid floating-point drift when summing fares.

**Frontend state is a discriminated union** (`idle | loading | success | error`), so impossible
combinations (e.g. loading *and* error) cannot be represented. Results have a left-hand filter
panel: *Sort by* radio buttons (shortest travel time, lowest price, earliest departure) and *Stops*
checkboxes (Nonstop, 1 Stop, 2+ Stops) that can be combined, each showing its match count. Pure logic (validation, formatting,
sorting) lives in `lib/` and is tested without rendering.

### Assumptions (where the brief was ambiguous)

1. **Domestic vs international connection.** A connection is domestic only if the inbound flight's
   origin, the connecting airport and the outbound flight's destination are all in the same
   country, i.e. *both* flights are within one country. LHR→JFK→LAX is therefore an international
   connection at JFK (the traveller clears immigration), as is SFO→LAX→NRT.
2. **Domestic searches stay domestic.** When origin and destination are in the same country, only
   itineraries that stay inside that country are returned, so a US→US search never connects
   through a foreign airport. This removes three JFK→LAX itineraries that went via YYZ or MEX.
3. **Layover limits are inclusive:** exactly 45, 90 or 360 minutes is allowed.
4. **The search date is the local departure date at the origin** (what is printed on the ticket).
   Only the first segment must depart that day; later segments may depart the next day, and the
   journey may arrive days later in local terms.
5. **"Total travel duration"** is first departure to final arrival in real elapsed time,
   layovers included.
6. **Origin = destination** is a validation error (400) rather than an empty list, since it is
   never a meaningful search. A date with no flights is a normal empty result (200).
7. **No airport revisits** within an itinerary. A route like JFK→ORD→JFK→LAX is technically legal
   under the stated rules, but no traveller wants it.
8. **Currency** isn't in the data; prices are shown as USD.
9. **No result cap / pagination.** The largest result set in this dataset is a few dozen
   itineraries, so returning all of them keeps the API simple.

### Tradeoffs

- **In-memory, load-on-startup.** Perfect for ~300 flights and a static file; simple, fast and
  easy to test. It does not support live schedule updates or horizontal scaling with shared state,
  and the result cache is per instance.
- **Exhaustive search for a single date, then sort.** Returning *all* valid itineraries is what the brief asks for and
  is cheap here. With a real schedule (tens of thousands of flights a day) I would switch to a
  bounded search that keeps the top-K by duration and prunes branches that cannot beat the K-th
  result.
- **Rules as config, not a rules engine.** Layover limits are configurable; per-airport minimum
  connection times or airline-specific rules would need a richer model.
- **Spring Boot vs a lighter framework.** Heavier than strictly needed for two endpoints, but
  it provides validation, error handling, health checks, config binding and MockMvc testing for
  free, and it's what a production Java team would recognise.
- **Native `<datalist>` autocomplete.** Accessible and dependency-free, but less rich than a
  custom combobox (no fuzzy search by city name on every browser).
- **Client-side sort and filter.** The API returns the canonical duration ordering as required;
  re-sorting by price or departure and filtering by stops happen in the browser because the
  result sets are small.

### What I'd improve with more time

- Top-K / streaming search and pagination for large schedules;
- Price-aware ranking (e.g. A balance of duration vs price) and "best" scoring.
- Per-airport minimum connection times and terminal changes; airline interlining rules.
- OpenAPI spec generated from the controller, and generated TypeScript types from it.
- End-to-end tests (Playwright) running against `docker compose` in CI; a GitHub Actions
  pipeline running both test suites and linters on every push.
- A richer airport picker (search by city or name, recent searches) and a date-range view.
- Structured logging and request metrics (Micrometer/Prometheus).
- Improved Caching - fine-tuned for our use-case viz. LRU, etc
- Additional Features - Round Trip estimation, price based on number of Adults/kids/senior citizens traveling.

---

## Development notes

The commit history shows the build-up: data loading first, then the search core with tests, the
API layer, the UI, UI tests and finally Docker and documentation.
