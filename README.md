# Shutterbox — Media Storage & Quota Lifecycle Service

A backend service that models the **storage life-cycle journey** for a large-scale photo/video
product: users upload media, the service tracks their storage usage against a **quota tier**
(a "free vs. paid" model, similar to a Google Photos / Google One style integration), and a
**lifecycle engine** automatically migrates cold media to cheaper tiered storage while emitting
usage events so users can monitor their usage and be nudged toward the right plan.

This project demonstrates the backend fundamentals a media-storage platform team cares about:
**API design, idempotent writes, storage tiering, quota accounting, and event-driven design**.

> **Scope:** this is a reference implementation. The datastores and message bus are
> **in-memory adapters** behind clean service boundaries, so it runs with nothing but Java —
> no database, Docker, or cloud account needed. The architecture below shows the production
> design each adapter stands in for.

---

## Why this exists (the problem)

A photo product's growth is gated by two things:
1. **Storage cost** — hot object storage is expensive; most media is written once and rarely read again.
2. **User storage journey** — users need to *see* their usage, understand when they are near their
   limit, and have a smooth path to upgrade.

Shutterbox addresses both: a tiered storage lifecycle keeps cost down, and a quota/usage service
keeps the user informed.

---

## Architecture

```
                +-------------------+
   client  -->  |  Storage API      |   REST
                |  (Spring Boot)    |
                +---------+---------+
                          |
          +---------------+----------------+
          |               |                |
   +------v-----+  +-------v------+  +------v-------+
   | Quota      |  | Storage      |  | Lifecycle    |
   | Service    |  | Service      |  | Engine       |
   | (accounting|  | (put/get +   |  | (cold-tier   |
   |  + tiers)  |  | idempotency) |  |  migration)  |
   +------+-----+  +-------+------+  +------+-------+
          |                |                |
     +----v----+     +-----v-----+     +----v-----+
     | Postgres |     | Object    |     |  Kafka   |
     | (quota,  |     | Store     |     | (usage & |
     |  meta)   |     | (S3-like) |     |  events) |
     +----------+     +-----------+     +----------+
                            |
                        +---v----+
                        | Redis  |  (hot metadata cache, idempotency keys)
                        +--------+

   Production design shown. In this repo, Postgres / Redis / Kafka / the object store
   are in-memory adapters (ConcurrentHashMap + a logging event publisher).
```

### Components
- **Storage API** — REST endpoints for `upload`, `download`, `getUsage`, `setTier`, and an
  on-demand lifecycle sweep. Uploads are **idempotent**: a client-supplied `Idempotency-Key`
  means retries return the original object and never double-count quota.
- **Quota Service** — accounts bytes used per user against a `StorageTier`
  (FREE 15 GB / PLUS 100 GB / PREMIUM 2 TB), enforces limits atomically (a failed charge is
  rolled back), and returns headroom so a client can render a usage bar.
- **Storage Service** — object put/get with metadata tracking; downloads update last-accessed
  time, which drives tiering.
- **Lifecycle Engine** — a scheduled worker (hourly) that finds media not accessed in 30 days
  and migrates it `HOT -> COLD`, emitting an event per transition.
- **Event Publisher** — every upload and tier migration publishes an event. Here it logs to the
  console; in production it would write to a Kafka topic for downstream notification/growth systems.

| Component in this repo | Production equivalent |
|------------------------|-----------------------|
| In-memory quota map    | PostgreSQL            |
| In-memory idempotency map | Redis (with TTL)   |
| In-memory object map   | S3-compatible object store + Postgres metadata |
| Logging `EventPublisher` | Kafka               |

---

## Tech stack
- **Language:** Java 17
- **Framework:** Spring Boot 3 (Web + Scheduling)
- **Build / CI:** Maven, GitHub Actions
- **Testing:** JUnit 5
- **Production design (not wired up here):** PostgreSQL, Redis, Kafka, S3-compatible storage

---

## API surface

| Method | Endpoint                                   | Purpose                                 |
|--------|--------------------------------------------|-----------------------------------------|
| POST   | `/v1/media?userId=&sizeBytes=` + `Idempotency-Key` header | Upload media, charge quota |
| GET    | `/v1/media/{id}`                           | Download media (marks last-accessed)    |
| GET    | `/v1/users/{userId}/usage`                 | Current usage, tier, and headroom       |
| PUT    | `/v1/users/{userId}/tier?tier=PLUS`        | Change storage tier (upgrade/downgrade) |
| POST   | `/v1/lifecycle/run`                        | Trigger a cold-tier migration sweep     |

An upload that would exceed the user's limit returns **413** with an error message, and usage is unchanged.

---

## Running locally

**Requirements:** Java 17 and Maven. Nothing else — no Docker or database.

```bash
mvn spring-boot:run      # start the service on http://localhost:8080
mvn test                 # run the unit tests
```

### Try it (walkthrough)

```bash
# 1. Upload 6 GB for a FREE user (15 GB limit)
curl -X POST "localhost:8080/v1/media?userId=u_123&sizeBytes=6442450944" -H "Idempotency-Key: abc-1"
# {"id":"54906dbc-..."}

# 2. Retry with the same key: same id back, quota NOT charged again
curl -X POST "localhost:8080/v1/media?userId=u_123&sizeBytes=6442450944" -H "Idempotency-Key: abc-1"
# {"id":"54906dbc-..."}

# 3. Upload 12 GB: would exceed 15 GB, so it is rejected and rolled back
curl -i -X POST "localhost:8080/v1/media?userId=u_123&sizeBytes=12884901888" -H "Idempotency-Key: abc-2"
# HTTP/1.1 413   {"error":"User u_123 exceeded FREE limit"}

# 4. Upgrade to PLUS (100 GB) and the same upload succeeds
curl -X PUT "localhost:8080/v1/users/u_123/tier?tier=PLUS"
curl -X POST "localhost:8080/v1/media?userId=u_123&sizeBytes=12884901888" -H "Idempotency-Key: abc-3"

# 5. Check the user's storage journey
curl localhost:8080/v1/users/u_123/usage
# {"userId":"u_123","tier":"PLUS","usedBytes":19327352832,
#  "limitBytes":107374182400,"headroomBytes":88046829568,"percentUsed":18.0}
```

Upload and tiering events appear in the service's console log (`event topic=media.uploaded ...`).
All data is in memory and resets when the service restarts.

---

## What this demonstrates
- **API design** — a clean REST surface with idempotent writes and meaningful status codes.
- **Correctness under retries and concurrency** — idempotency keys plus atomic, rollback-safe quota charges.
- **Storage cost management** — a HOT/COLD tiering lifecycle driven by access patterns.
- **User storage journey** — quota accounting with real-time usage/headroom for upgrade nudges.
- **Separation of concerns** — storage, quota, lifecycle and eventing are separate services, so
  swapping an in-memory adapter for Postgres, Redis or Kafka stays inside that one service.
