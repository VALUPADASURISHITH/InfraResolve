# InfraResolve — Automatic 48-Hour Escalation Design (Phase 8)

## 1. Objective

Phase 8 introduces automatic escalation for infrastructure complaints that have not received a department response within **48 hours** of submission.

### Real-World Example

1. **Monday, 10:00 AM**: A student reports a water leakage issue. InfraResolve automatically assigns it to `Water and Plumbing` (`status = ASSIGNED`, `firstResponseAt = null`).
2. **Tuesday, 10:00 AM**: 24 hours have passed without department acknowledgment. No escalation occurs.
3. **Wednesday, 10:00 AM**: 48 hours have passed without department acknowledgment. During the next scheduler run, InfraResolve sets `escalatedAt`, records a system-generated `ESCALATED` history entry, and surfaces the complaint on the administrator's escalated complaints view.

Escalation is an **internal administrator-visible flag** (`escalatedAt`), not an email, SMS, or push notification.

---

## 2. Workflow Diagram

```mermaid
flowchart TD
    A["Scheduler triggers checkOverdueComplaints()"] --> B["Calculate UTC cutoff = now - 48 hours"]
    B --> C["Query up to 100 candidate IDs (REPORTED/ASSIGNED, firstResponseAt IS NULL, escalatedAt IS NULL, createdAt <= cutoff)"]
    C --> D{"More candidate IDs?"}
    D -- No --> E["Return escalated count"]
    D -- Yes --> F["Start per-complaint @Transactional processor"]
    F --> G["Acquire row lock via findByIdForUpdate(id)"]
    G --> H{"Still eligible after lock?"}
    H -- No --> D
    H -- Yes --> I["Set escalatedAt = now and save complaint"]
    I --> J["Save ESCALATED ComplaintHistory (actor = null)"]
    J --> K["Commit transaction"]
    K --> D
```

---

## 3. Escalation Eligibility Rules

A complaint is eligible **only** when all four conditions hold:

1. `status` is `REPORTED` or `ASSIGNED`.
2. `firstResponseAt` is `null`.
3. `escalatedAt` is `null`.
4. `createdAt <= now.minus(Duration.ofHours(48))` (computed using UTC `Instant` and `Duration`, including the exact 48-hour boundary).

### Assignment vs. Acknowledgment

- **Automatic assignment** sets `department` and moves `status` to `ASSIGNED`, leaving `firstResponseAt` as `null`. It is **not** a department response.
- **Department acknowledgment** (`PUT /api/department/complaints/{id}/acknowledge`) sets `firstResponseAt` and moves `status` to `IN_PROGRESS`.

### What Does Not Reset or Trigger the 48-Hour Clock

- Recent `updatedAt` edits do **not** reset the 48-hour clock.
- Same-Issue votes (`complaint_votes`) do **not** reset the 48-hour clock.
- `expectedResolutionAt` is not used for acknowledgment escalation.
- `IN_PROGRESS`, `RESOLVED`, `CLOSED`, and `REOPENED` complaints are not escalated in Phase 8.

---

## 4. Spring Scheduler & Configuration

- `SchedulingConfig` enables Spring scheduling with `@EnableScheduling` when `app.escalation.enabled=true` (default).
- `ComplaintEscalationScheduler` runs `checkOverdueComplaints()` using:
  - `@Scheduled(fixedDelayString = "${app.escalation.interval-ms:300000}")`
  - **Fixed delay** ensures the next execution waits 5 minutes (`300000 ms`) after the previous execution finishes, preventing overlapping runs in one instance.
- **Environment variables**:
  - `ESCALATION_ENABLED` (default `true`; set to `false` in `application-test.properties` so background scheduling does not interfere with deterministic tests)
  - `ESCALATION_INTERVAL_MS` (default `300000`)
- Because scheduling runs periodically, escalation happens on the **next scheduler run after 48 hours**, not necessarily at the exact 48-hour instant.
- If the application stops, no scheduler runs while down; overdue complaints are picked up after restart.

---

## 5. Candidate Query, Locking & Transactions

- `ComplaintRepository.findEscalationCandidateIds(...)` fetches up to **100** candidate IDs per run (`PageRequest.of(0, 100)`), ordered by `createdAt ASC, id ASC` so the oldest overdue complaints are processed first.
- `ComplaintEscalationService` loops over candidate IDs and calls `ComplaintEscalationProcessor.escalateComplaint(id, now)` (a separate bean so Spring applies `@Transactional` per complaint).
- Inside each transaction:
  1. `findByIdForUpdate(id)` acquires a PostgreSQL pessimistic write lock (`SELECT ... FOR UPDATE`).
  2. Eligibility is rechecked after acquiring the lock (preventing stale-candidate escalations).
  3. `escalatedAt` is set and one `ComplaintHistory` entry (`actor = null`, `action = ESCALATED`, `oldStatus == newStatus`) is saved.
- If one complaint fails (e.g., transient DB error), only that complaint's transaction rolls back; a safe warning is logged without private data, other candidates continue, and the failed complaint can be retried on the next run.

### Concurrent Acknowledgment & Escalation

- If **acknowledgment wins** the row lock first: `firstResponseAt` is set and `status` becomes `IN_PROGRESS`; escalation skips the complaint.
- If **escalation wins** the row lock first: `escalatedAt` is set and `ESCALATED` history is recorded; the official can still acknowledge and later resolve the complaint normally while `escalatedAt` and history remain preserved.

---

## 6. Administrator Escalated Complaints API

- `GET /api/admin/complaints/escalated` (`ADMIN` only)
- Optional filters: `status`, `categoryId` (positive ID validated; invalid values return `400`).
- Returns all complaints with `escalatedAt IS NOT NULL` (including complaints that later moved to `IN_PROGRESS`, `RESOLVED`, or `CLOSED`), sorted by `escalatedAt DESC, id DESC`, using grouped vote-count queries and `ComplaintResponse`.
- `escalatedAt` is also preserved across `ASSIGNED` voting, acknowledgment, and resolution; escalation never changes `priority` or `department`.

---

## 7. Testing & Limitations

- Tests pass a controlled `Instant` to `ComplaintEscalationService.escalateOverdueComplaints(Instant)` instead of sleeping 48 hours or changing the system clock, plus a dedicated `ComplaintEscalationSchedulerSmokeTest` verifying real `@Scheduled` execution against `infraresolve_test`.
- **Limitations**:
  - `idx_complaints_created_at` and `idx_complaints_status` exist in `schema.sql`; at very large scale, a composite/partial index on `(status, first_response_at, escalated_at, created_at)` could further optimize candidate scans (postponed to avoid unnecessary schema changes).
  - Batch size is fixed at 100 per run; large backlogs drain across consecutive runs, and there is no guarantee of escalation at the exact 48-hour instant.
  - Processing can be delayed by application downtime, database failures, lock contention, or batch limits.
  - **Potential starvation**: Because candidates are ordered by `createdAt ASC, id ASC`, repeatedly failing oldest complaints remain at the front of the 100-item batch and could delay newer eligible complaints if many old complaints fail consecutively.
  - No email, SMS, push notifications, or missed-resolution-deadline escalations are implemented in Phase 8.
