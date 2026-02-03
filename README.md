# event-system
Factory Event Processing System built with Spring Boot 3, Java 17, Maven.

## Tech Stack
- Java 17
- Spring Boot 3
- Spring Web
- Spring Data JPA
- H2 (local)
- JUnit 5

## Domain
Event fields:
- `eventId` (String, primary key)
- `eventTime` (Instant)
- `receivedTime` (Instant, set by server)
- `machineId` (String)
- `durationMs` (long)
- `defectCount` (int)
- `payloadHash` (String)

## Business Rules
### Validation
- Reject if `durationMs < 0`
- Reject if `durationMs > 6 hours`
- Reject if `eventTime > now + 15 minutes`

### Deduplication (by `eventId`)
- Same payload (`payloadHash` matches) -> ignore
- Different payload + newer `receivedTime` -> update
- Different payload + older `receivedTime` -> ignore

### Defect rule
- `defectCount = -1` is treated as unknown and ignored in stats

## Endpoints
### 1. POST `/events/batch`
Accepts a list of events.

Response:
```json
{
  "accepted": 10,
  "deduped": 3,
  "updated": 1,
  "rejected": 2,
  "rejections": [
    {"eventId":"evt-42","reason":"durationMs must be >= 0"}
  ]
}
```

### 2. GET `/stats`
Query params:
- `machineId`
- `start` (inclusive, ISO-8601)
- `end` (exclusive, ISO-8601)

Response:
```json
{
  "eventsCount": 120,
  "defectsCount": 9,
  "avgDefectRate": 0.075,
  "status": "OK"
}
```

### 3. GET `/stats/top-defect-lines`
Query params:
- `factoryId`
- `from` (inclusive, ISO-8601)
- `to` (exclusive, ISO-8601)
- `limit` (optional, default 10)

Response:
```json
[
  {
    "lineId": "factoryA:line1",
    "totalDefects": 20,
    "eventCount": 5,
    "defectsPercent": 0.5
  }
]
```

## Factory/Line Naming Convention
The project assumes `machineId` follows a `factoryId:lineId` format (example: `factoryA:line1`).
`/stats/top-defect-lines` uses the `factoryId` prefix to filter and groups by `machineId` as the line identifier.

## Running
```bash
mvn spring-boot:run
```

## Tests
```bash
mvn test
```

## Notes
- `receivedTime` is always set by the server.
- Stats windows are `[start, end)` (start inclusive, end exclusive).
