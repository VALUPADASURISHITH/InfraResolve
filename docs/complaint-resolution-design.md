# InfraResolve Complaint Resolution & After-Photo Proof Design (Phase 7)

This document explains complaint resolution (`IN_PROGRESS -> RESOLVED`), after-photo storage/retrieval, rollback cleanup, concurrency protection, and post-resolution voting behavior implemented in **Phase 7**.

> **Accountability Note:** Uploaded after-photos support transparency and accountability, and each `RESOLVED` history entry preserves its own `evidence_photo_path` (Phase 9). Reporter confirmation (`RESOLVED -> CLOSED`) and reopening (`RESOLVED -> REOPENED`) are documented in [reporter-verification-design.md](reporter-verification-design.md).

---

## 1. Workflow Diagram

```mermaid
flowchart LR
    A["IN_PROGRESS Complaint"] --> B["PUT /api/department/complaints/{id}/resolve (DEPARTMENT_OFFICIAL)"]
    B --> C["Lock complaint row (findByIdForUpdate)"]
    C --> D["Validate status == IN_PROGRESS & resolutionNote"]
    D --> E["Validate & store after-photo (uploads/complaints/after/)"]
    E --> F["Set RESOLVED, afterPhotoPath, resolutionNote, resolvedAt"]
    F --> G["Create RESOLVED ComplaintHistory entry"]
    G --> H["GET /api/complaints/{id}/after-photo (Reporter / Dept Official / Admin)"]
```

---

## 2. Allowed Status Transitions & Difference Between `RESOLVED` and `CLOSED`

- **Allowed in Phase 7:** `IN_PROGRESS -> RESOLVED` only (`409 Conflict` for `REPORTED`, `ASSIGNED`, `RESOLVED`, `CLOSED`, or `REOPENED`).
- **`RESOLVED` vs. `CLOSED`:** `RESOLVED` means the department official submitted repair proof (`after_photo_path`, `resolution_note`, `resolved_at`), while `closed_at` remains `null`. A complaint does **not** become `CLOSED` until the original reporter confirms the fix (Phase 9).

---

## 3. Resolution & After-Photo APIs

- **`PUT /api/department/complaints/{id}/resolve` (`DEPARTMENT_OFFICIAL` only, `multipart/form-data`, CSRF-protected):**
  - Requires `resolutionNote` (trimmed, non-blank, max 2000 chars) and `photo` (exactly 1 JPEG/PNG file, max 5 MiB, max `4096x4096` / 12M pixels).
  - Does **not** require `expectedResolutionAt` to be set beforehand.
  - Preserves `firstResponseAt`, `expectedResolutionAt`, `escalatedAt`, `beforePhotoPath`, `priority`, and existing votes.
  - Returns `200 OK` with `ComplaintResponse` (`afterPhotoUrl = /api/complaints/{id}/after-photo`, `resolutionNote`, `resolvedAt`).
- **`GET /api/complaints/{id}/after-photo` (`200 OK` / `404` / `409`):**
  - Uses the exact same object-level authorization as `GET /api/complaints/{id}/photo` (reporter, active assigned official, or `ADMIN`; `404` for unrelated users/voters/missing photo; `409` for inactive department official).
  - Returns `Content-Type: image/jpeg|image/png`, `Content-Disposition: inline`, `Cache-Control: no-store, private`, and `X-Content-Type-Options: nosniff`.

---

## 4. Storage, Rollback, Concurrency & Voting Interaction

- **Separate Storage:** `FileStorageService` stores before-photos in `uploads/complaints/before/` and after-photos in `uploads/complaints/after/`, sharing the same `ImageIO` validation, re-encoding, UUID naming, `CREATE_NEW` collision protection, and `TransactionSynchronization` rollback cleanup. *(Unexpected JVM/OS crashes between file write and DB commit cannot be completely atomic.)*
- **Concurrency:** `resolveComplaint` and `castVote`/`removeVote` both lock the complaint row via `findByIdForUpdate` (`PESSIMISTIC_WRITE`), preventing duplicate resolutions, overwritten `resolvedAt`, or voting after resolution.
- **Post-Resolution Voting:** Existing votes remain stored and visible in `GET /api/complaints/voted` (showing `RESOLVED` status), while new votes and withdrawals return `409 Conflict` and the complaint is excluded from `GET /api/complaints/discover`.
