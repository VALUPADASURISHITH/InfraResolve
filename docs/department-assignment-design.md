# InfraResolve Automatic Department Assignment & Official Workflow (Phase 5)

This document explains automatic category-to-department assignment, department official endpoints, status transitions, `firstResponseAt` vs. assignment, and concurrency protection implemented in **Phase 5**.

> **Scope Note:** Phase 5 implements automatic department assignment on creation, department complaint listing, acknowledgment (`ASSIGNED -> IN_PROGRESS`), and expected resolution date updates. Same Issue voting, 48-hour automatic escalation scheduling, resolution after-photos, reporter confirmation/reopening, and frontend dashboards belong to future phases.

---

## 1. Workflow Diagram

```mermaid
flowchart LR
    A["POST /api/complaints (STUDENT/STAFF)"] --> B["Validate & Store Photo"]
    B --> C["Save Complaint (REPORTED) + REPORTED History (actor=reporter)"]
    C --> D["Assign Category's Active Department"]
    D --> E["Update Status to ASSIGNED + ASSIGNED History (actor=null)"]
    E --> F["PUT /api/department/complaints/{id}/acknowledge"]
    F --> G["IN_PROGRESS + firstResponseAt (UTC) + ACKNOWLEDGED History"]
    G --> H["PUT /api/department/complaints/{id}/expected-resolution"]
    H --> I["Set/Update expectedResolutionAt + EXPECTED_DATE_UPDATED History"]
```

---

## 2. Category-to-Department Mapping

- Every `Category` in PostgreSQL has a required `department_id` foreign key (`Category.department`).
- `ComplaintService.createComplaint` reads `category.getDepartment()` directly from the database—no hardcoded `switch` statements or category names in Java—so new categories can be added in SQL/future admin UIs without changing Java code.
- If the mapped department is inactive, creation fails with `409 Conflict` before storing a complaint, history, or photo.

---

## 3. Assignment vs. First Official Response

- **Automatic Assignment (`REPORTED -> ASSIGNED`):** Happens immediately during `POST /api/complaints` inside one `@Transactional` method. Records two history entries:
  1. `REPORTED` (`oldStatus=null`, `newStatus=REPORTED`, `actor=reporter`, `"Complaint reported."`)
  2. `ASSIGNED` (`oldStatus=REPORTED`, `newStatus=ASSIGNED`, `actor=null`, `"Automatically assigned to the responsible department."`)
  - **`firstResponseAt` remains `null`** because automatic routing is a system action, not an official human response.
- **Official Acknowledgment (`ASSIGNED -> IN_PROGRESS`):** `PUT /api/department/complaints/{id}/acknowledge` (`DEPARTMENT_OFFICIAL` only) sets `firstResponseAt = Instant.now()` (UTC) and records `ACKNOWLEDGED` history. This clean separation allows the future 48-hour escalation scheduler to detect unacknowledged complaints accurately.

---

## 4. Department Endpoints & Access Control

All `/api/department/**` endpoints require `ROLE_DEPARTMENT_OFFICIAL`, an active user account, and an active assigned department (`409 Conflict` if the official's department is inactive). Officials can only view/modify complaints assigned to their own department (`404 Not Found` otherwise).

| Method & Path | Purpose | Rules & Status Codes |
|---|---|---|
| `GET /api/department/complaints` | List official's department complaints | Newest first (`createdAt DESC, id DESC`); optional `?status=...` (`400` if invalid) |
| `PUT /api/department/complaints/{id}/acknowledge` | Acknowledge `ASSIGNED` or `REOPENED` complaint | Uses `findByIdForUpdate`; transitions to `IN_PROGRESS`; sets `firstResponseAt` only when `ASSIGNED` (`null`); preserves `firstResponseAt` and `escalatedAt` when `REOPENED`; `409` if already `IN_PROGRESS` |
| `PUT /api/department/complaints/{id}/expected-resolution` | Set/update `expectedResolutionAt` | Uses `findByIdForUpdate`; `IN_PROGRESS` only (`409` otherwise); `@Future` UTC timestamp (`400` if missing/past); records old & new dates in history |

---

## 5. Reporter Editing & Legacy Complaints

- Because newly created complaints immediately transition to `ASSIGNED`, they no longer satisfy Phase 4's editing condition (`status == REPORTED && department == null && firstResponseAt == null`), so `PUT /api/complaints/{id}` returns `409 Conflict` for newly created complaints.
- Legacy unassigned `REPORTED` complaints (if any exist) remain editable under Phase 4 rules; no startup migration job modifies existing records.

---

## 6. Concurrency, Transactions & Remaining Limitations

- **Pessimistic Locking:** `acknowledgeComplaint`, `updateExpectedResolution`, and `updateComplaint` all use `ComplaintRepository.findByIdForUpdate` (`PESSIMISTIC_WRITE`) inside `@Transactional` methods, preventing concurrent double-acknowledgment or race conditions.
- **Atomic Rollback:** Creation (complaint + 2 history entries) and department updates (complaint + history) each run in a single transaction; if creation fails, `TransactionSynchronization.afterCompletion` deletes the newly uploaded photo.
- **Inactive Department Handling:** If an official's department is inactive, both `/api/department/**` and `/api/complaints/{id}*` deny access with `409 Conflict`.
- **Remaining Limitations:** Same Issue voting, 48-hour escalation scheduler, resolution/reopening, pagination, and frontend dashboards are postponed to upcoming phases. Manual Postman testing is postponed until the complete project is developed.
