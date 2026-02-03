# Benchmark Guide

Goal: process a batch of 1000 events in under 1 second with concurrent ingestion.

## Why it should be fast
- Single transaction per batch to reduce overhead.
- Pessimistic row-level locking for deduplication safety.
- Indexes on `machineId,eventTime` and `eventTime` for stats queries.
- Lightweight validation and no external dependencies.

## Quick Local Benchmark
1. Start the app:
```bash
mvn spring-boot:run
```

2. Post a 1000-event batch (example using `curl` + `python`):
```bash
python - <<'PY'
import json, time, uuid, datetime, requests

now = datetime.datetime.utcnow().isoformat() + 'Z'

payload = [
  {
    "eventId": f"evt-{i}",
    "eventTime": now,
    "machineId": "factoryA:line1",
    "durationMs": 1000,
    "defectCount": i % 5,
    "payloadHash": str(uuid.uuid4())
  }
  for i in range(1000)
]

start = time.time()
resp = requests.post("http://localhost:8080/events/batch", json=payload)
print(resp.status_code, resp.json())
print("elapsed_ms", int((time.time()-start)*1000))
PY
```

## Interpreting Results
- `elapsed_ms` should be under 1000 ms on a typical dev laptop.
- The response counts should equal the batch size (assuming unique ids).

## Tips if Slower Than Expected
- Ensure JVM is warm (repeat 3-5 times).
- Avoid debug logging for SQL.
- Increase CPU resources if running inside a container.
