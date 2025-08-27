# Weather Test Provider — Specification (refactored & aligned with current code)

## Purpose
This microservice simulates a simple weather data provider for testing. It generates and stores hourly weather records for requested locations and returns a single canonical value per (location, hour). A lightweight daily forecast feature is also integrated; when a forecast for the current day exists it is used as a guiding value for generation.

## Implemented Components (code reference)
- Entity / model: [`com.dmdr.weather.provider.test.model.WeatherRecord`](src/main/java/com/dmdr/weather/provider/test/model/WeatherRecord.java)
- Repository: [`com.dmdr.weather.provider.test.repository.WeatherRecordRepository`](src/main/java/com/dmdr/weather/provider/test/repository/WeatherRecordRepository.java)
- Service (generation + retrieval): [`com.dmdr.weather.provider.test.service.WeatherService`](src/main/java/com/dmdr/weather/provider/test/service/WeatherService.java)
- REST resource: [`com.dmdr.weather.provider.test.resource.WeatherResource`](src/main/java/com/dmdr/weather/provider/test/resource/WeatherResource.java)
- DTO: [`com.dmdr.weather.provider.test.api.WeatherResponse`](src/main/java/com/dmdr/weather/provider/test/api/WeatherResponse.java)
- Deterministic randomness abstraction: [`com.dmdr.weather.provider.test.random.RandomProvider`](src/main/java/com/dmdr/weather/provider/test/random/RandomProvider.java)
- Repository uniqueness handling (location + hour) already implemented.

(Additional forecast-related classes referenced by the service such as ForecastForDayRepository / ForecastForDayRecord / ForecastHourRecord are expected to provide a per‑day structure of 24 hourly forecast hints; if absent they should be added separately.)

## High-level Behavior
1. For an hourly request the service:
   - Resolves the location's time zone (fallback UTC).
   - Normalizes the current or requested local datetime to the hour start (minute=0, second=0, nano=0).
   - Rejects future (normalized) hours (400).
   - Looks up an existing persisted WeatherRecord.
   - If absent, generates a value using:
     - Daily anchors (other hours already persisted that day) OR a seasonal + diurnal base.
     - Continuity constraint limiting deviation to maxHourlyDelta.
     - Day vs night bias (dayOffset) applied to ensure daytime generally warmer.
   - Persists the record; on unique constraint collision re-queries and returns existing row.
2. A forecast (if present for the same day) can bias generation toward precomputed values for that hour (still respecting continuity + constraints).

## Data Model
- WeatherRecord
  - id: UUID (PK)
  - location: String
  - value: BigDecimal (Celsius)
  - localDateTime: OffsetDateTime (start of hour, timezone aware)
  - createdAt: timestamp
- DB uniqueness: (location, local_date_time)

(If forecast feature fully materialized)
- ForecastForDayRecord
  - id, location, localDate (in location zone), createdAt
  - hours: List<ForecastHourRecord> (composition / one-to-many)
- ForecastHourRecord
  - hourOfDay (0–23)
  - value (BigDecimal)
  - parent forecast reference

## API
Base path: /v1/test/weather

Endpoints:
- GET /v1/test/weather/current?location={location}
  - Returns weather for the current local hour (never future).
- GET /v1/test/weather?datetime={ISO_LOCAL_DATE_TIME}&location={location}
  - Interprets datetime as local time in the location, normalizes to hour, rejects future.
- GET /v1/test/weather/forecast?date={YYYY-MM-DD}&location={location}
  - Returns a daily forecast object (if the forecast feature is completed) derived or cached for that date. (Currently the resource skeleton exists; ensure supporting service & DTOs are finalized.)

Responses:
- 200: JSON WeatherResponse (location, value, localDateTime) or forecast DTO.
- 400: validation errors (missing/blank params, parse errors, future datetime).
- 500: unexpected failures.

## Generation Algorithm
1. Parse / obtain local datetime (request or now).
2. Normalize to hour boundary.
3. Reject if normalized hour > current local time.
4. Retrieve all WeatherRecord rows for (location, same local calendar day).
5. Choose base:
   - If forecast available for the hour: use forecast hour value as base (still continuity-clamped).
   - Else if anchors exist: select nearest hour's value (or could use mean—current code chooses nearest).
   - Else compute seasonal + diurnal baseline:
     - Month heuristic (winter colder, summer warmer; spring/autumn transitional).
     - Day offset for daytime hours (06 <= hour < 18).
     - Sinusoidal daily wave component (implemented in service).
     - Random adjustment within ±hourlyRandomRange.
6. Apply continuity clamp: ensure |candidate - anchor| <= maxHourlyDelta.
7. Persist (handle unique violation by re-query).
8. Log generation rationale (anchors count, forecast usage, clamping) for debugging.

## Seasonal & Diurnal Heuristics (current defaults)
- Winter (Dec–Feb) base ≈ colder (e.g., 2°C).
- Summer (Jun–Aug) base ≈ warmer (≈22°C).
- Spring / Autumn transitional values (≈10–12°C) with daily sinusoidal modulation.
- Daytime adds dayOffset bias (default +3.0°C) and additional small random delta.

## Configuration Properties
(Defined in application.properties; overridable via env vars)
- app.generation.day-offset (double, default 3.0)
- app.generation.max-hourly-delta (double, default 4.0)
- app.generation.hourly-random-range (double, default 1.5)
- app.random.seed (optional deterministic seed; when provided a seeded PRNG via RandomProvider)
- quarkus.datasource.* (PostgreSQL)
- Hibernate schema generation (dev/test vs prod override)

Environment variable mapping (Dockerfile):
- QUARKUS_DATASOURCE_JDBC_URL
- QUARKUS_DATASOURCE_USERNAME
- QUARKUS_DATASOURCE_PASSWORD

## Validation Rules
- location: required, non-empty.
- datetime: required for the /v1/test/weather endpoint; ISO_LOCAL_DATE_TIME (no offset) or (if extended) accept offset/Z forms then convert to local zone.
- date (forecast endpoint): required (YYYY-MM-DD).
- Future hours rejected (strict).

## Concurrency & Persistence
- Rely on DB unique constraint (location, local_date_time).
- On PersistenceException / constraint violation, re-query and return the stored entity (idempotent generation).
- Pessimistic locking helper available if needed for tighter synchronization (see repository method usage).

## Randomness & Determinism
- Generation uses RandomProvider abstraction.
- With app.random.seed set, outcomes become reproducible for testing.
- Without seed, ThreadLocalRandom used (non-deterministic).

## Logging (recommended / partially implemented)
- DEBUG logs include: location, hour, base source (forecast / anchor / seasonal), applied random delta, clamp result, final value.

## Testing Strategy (current + guidelines)
Lightweight unit tests using Mockito (no full Quarkus runtime) are preferred for:
- WeatherService logic (existing record reuse, generation path, continuity clamp, day vs night bias, future rejection, invalid input).
- WeatherResource parameter validation & response codes (mock service).
Add (or extend) tests for:
- Uniqueness handling (simulate unique violation by repository behavior).
- Forecast-informed generation (when forecast feature finalized).
For optional integration tests, use Quarkus @QuarkusTest + Dev Services PostgreSQL.

## Future Enhancements (optional)
- Expand location->ZoneId mapping dictionary.
- Add caching layer for today's anchors to reduce repeated day queries.
- Implement full forecast entity + generation pipeline (pre-generate 24h, smoothing transitions).
- Metrics (counts: generated vs reused, clamp occurrences).
- OpenAPI documentation.

## Technical Stack
- Java 21
- Maven
- Quarkus (RESTEasy Reactive, Jackson)
- PostgreSQL
- JPA / Hibernate ORM

## Example Requests
Current hour:
curl "http://localhost:8080/v1/test/weather/current?location=London"

Specific hour:
curl "http://localhost:8080/v1/test/weather?datetime=2025-08-03T10:34:00&location=London"

(If forecast available)
curl "http://localhost:8080/v1/test/weather/forecast?date=2025-08-03&location=London"

## Notes
- Persisted values are immutable once generated.
- Daytime bias and continuity constraints enforce realistic progression.
- Deterministic mode (seed) critical for stable assertions in tests.
- Forecast utilization is resilient: failures fall back to on-demand generation.

(Keep this document synchronized with code changes—update when algorithm, endpoints, or