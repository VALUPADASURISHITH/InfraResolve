# InfraResolve — Reporter Verification, Complaint Reopening & Historical Evidence (Phase 9)

## 1. Objective

Phase 9 closes the repair loop by allowing the **original complaint reporter** (`STUDENT` or `STAFF`) to verify whether a department's repair actually resolved the issue:

- **Confirm (`PUT /api/complaints/{id}/confirm`)**: Transitions `RESOLVED -> CLOSED` (`CLOSED` is terminal).
- **Reopen (`PUT /api/complaints/{id}/reopen`)**: Transitions `RESOLVED -> REOPENED` with a mandatory reason, preserving prior repair evidence in `complaint_history` while clearing current repair-attempt fields so the department can acknowledge and resolve the complaint again.

---

## 2. Complete Complaint Lifecycle

```mermaid
flowchart LR
    R[REPORTED] -->|Auto-assign| A[ASSIGNED]
    A -->|Department acknowledge| IP[IN_PROGRESS]
    IP -->|Department resolve + after-photo| RES[RESOLVED]
    RES -->|Reporter confirm| C[CLOSED]
    RES -->|Reporter reopen + reason| REO[REOPENED]
    REO -->|Department re-acknowledge| IP
```

---

## 3. APIs & Validation

- **`PUT /api/complaints/{id}/confirm`** (`STUDENT` / `STAFF` original reporter only):
  - Requires `ConfirmComplaintRequest`: `{"expectedResolvedAt": "<resolvedAt from complaint details>"}` (`@NotNull`; missing/malformed returns `400`).
  - Inside `findByIdForUpdate`, verifies `status == RESOLVED` and `expectedResolvedAt` matches `complaint.resolvedAt` (microsecond precision; stale values return `409 Conflict`).
  - Sets `status = CLOSED` and `closedAt = Instant.now()`, and creates one `CLOSED` history entry.
- **`PUT /api/complaints/{id}/reopen`** (`STUDENT` / `STAFF` original reporter only):
  - Requires `ReopenComplaintRequest`: `{"reason": "...", "expectedResolvedAt": "<resolvedAt from complaint details>"}` (`@NotBlank` + `@Size(max = 2000)` on `reason`; `@NotNull` on `expectedResolvedAt`; stale values return `409 Conflict`).
  - Clears `closedAt`, `resolvedAt`, `resolutionNote`, `afterPhotoPath`, and `expectedResolutionAt`, while preserving `firstResponseAt`, `escalatedAt`, `beforePhotoPath`, `department`, `priority`, and existing votes.
- **`PUT /api/department/complaints/{id}/acknowledge`**:
  - Extended to support `REOPENED -> IN_PROGRESS` without altering `firstResponseAt` or `escalatedAt`.
- **`GET /api/complaints/{id}/history/{historyId}/photo`**:
  - Serves historical `RESOLVED` repair photos to the original reporter, assigned active department official, or `ADMIN` with `Content-Disposition: inline`, `Cache-Control: private, no-store`, and `X-Content-Type-Options: nosniff`.
  - Unrelated users and voters receive `404`. Raw paths are never serialized (`ComplaintHistoryResponse.evidencePhotoUrl`).

---

## 4. Database Migration & Storage

- **Existing Phase 8 installations**: Run [phase-09-historical-evidence.sql](file:///c:/Users/Rishith/Desktop/InfraResolve/backend/src/main/resources/db/migrations/phase-09-historical-evidence.sql) (`ALTER TABLE complaint_history ADD COLUMN evidence_photo_path VARCHAR(500);`).
- **Fresh installations**: Use the updated [schema.sql](file:///c:/Users/Rishith/Desktop/InfraResolve/backend/src/main/resources/db/schema.sql) and do **not** run `phase-09-historical-evidence.sql` again.
- **Migration safety**: Dropping `evidence_photo_path` after repair attempts have been recorded would permanently destroy historical photo associations.
- **Legacy evidence compatibility**: If a legacy complaint has `afterPhotoPath != null` without a matching `RESOLVED` history `evidencePhotoPath`, reopening is rejected with `409 Conflict` so unlinked evidence is never silently cleared.
- **Storage retention**: Historical repair photographs are retained indefinitely on local disk for accountability (never automatically deleted on reopening). This increases local disk usage over time across repeated repair attempts.

---

## 5. Concurrency, Rollback & Limitations

- All state transitions (`confirm`, `reopen`, `acknowledge`, `resolve`) acquire `findByIdForUpdate` inside `@Transactional` so concurrent confirm/reopen or double-confirm/double-reopen attempts allow only one transition (`409` for the loser).
- Failed transactions roll back complaint and history changes atomically; failed later `resolve` attempts delete only the newly uploaded uncommitted photo while preserving earlier repair photos and `beforePhotoPath`.
- Local filesystem writes and PostgreSQL commits cannot be completely atomic across an unexpected JVM/OS crash between file creation and commit.
