# InfraResolve Same Issue Voting & Discovery Design (Phase 6)

This document explains privacy-safe complaint discovery, Same Issue voting, vote withdrawal, `voteCount`/`affectedUserCount` calculation, and vote-based sorting implemented in **Phase 6**.

> **Scope Note:** Voting reduces duplicate submissions voluntarily but does **not** automatically detect or merge duplicate complaints. `affectedUserCount` represents the original reporter plus current voters (`voteCount + 1`), not a verified measurement of every affected person.

---

## 1. Workflow Diagram

```mermaid
flowchart LR
    A["Student/Staff calls GET /api/complaints/discover"] --> B["Filter active statuses (REPORTED/ASSIGNED/IN_PROGRESS/REOPENED)"]
    B --> C["Return privacy-safe ComplaintDiscoveryResponse (max 100)"]
    C --> D{"Same Issue?"}
    D -- Yes --> E["POST /api/complaints/{id}/votes"]
    E --> F["Lock complaint -> verify not reporter -> save ComplaintVote"]
    D -- No --> G["POST /api/complaints (new complaint)"]
```

---

## 2. Privacy-Safe Complaint Discovery (`GET /api/complaints/discover`)

- **Access:** `STUDENT` and `STAFF` only (`403` for `ADMIN`/`DEPARTMENT_OFFICIAL`, `401` unauthenticated).
- **Eligible Statuses:** `REPORTED`, `ASSIGNED`, `IN_PROGRESS`, `REOPENED` (`RESOLVED` and `CLOSED` are excluded).
- **Filters:** Optional `categoryId` (positive `Long`), `location` (case-insensitive partial match, max 255 chars), `keyword` (case-insensitive partial title match, max 150 chars), combined with `AND`. Fixed maximum of `100` results sorted newest-first (`createdAt DESC, id DESC`); full pagination is postponed.
- **Privacy Protection:** Returns `ComplaintDiscoveryResponse` (`id`, `title`, `location`, `categoryId`, `categoryName`, `departmentName`, `status`, `priority`, `voteCount`, `affectedUserCount`, `votedByMe`, `reportedByMe`, `createdAt`). Never exposes `reporterId`, `reporterName`, `description`, `beforePhotoUrl`, `history`, or voter identities.
- **Limitation:** Because `title` and `location` are user-entered text, future frontend reporting forms should remind users not to include personal contact details in titles or locations.

---

## 3. Same Issue Voting & Withdrawal

- **`POST /api/complaints/{id}/votes` (`201 Created`):**
  - Acquires `findByIdForUpdate` (`PESSIMISTIC_WRITE`) inside `@Transactional`.
  - Rejects `RESOLVED` / `CLOSED` complaints (`409 Conflict`), rejects self-voting by the original reporter (`409 Conflict`), and rejects duplicate votes (`409 Conflict` via `existsByComplaintIdAndUserId` + `uk_complaint_votes_complaint_user`).
- **`DELETE /api/complaints/{id}/votes` (`200 OK`):**
  - Acquires `findByIdForUpdate`, rejects `RESOLVED` / `CLOSED` (`409 Conflict`), deletes only the authenticated user's vote (`404` if not voted), and recalculates counts.
  - Withdrawn votes are physically removed from `complaint_votes` and are not recorded as `ComplaintHistory` lifecycle events.
- **`GET /api/complaints/voted` (`200 OK`):**
  - Returns the user's currently voted complaints (including `RESOLVED` and `CLOSED` historical complaints) sorted by vote `createdAt DESC, id DESC` using `ComplaintDiscoveryResponse`.

---

## 4. Vote Counts & Sorting

- **Counts:** `voteCount` = number of `complaint_votes` rows; `affectedUserCount = voteCount + 1` (reporter + voters). List endpoints fetch vote counts in a single grouped JPQL query (`countVotesByComplaintIds`) to avoid N+1 queries.
- **Department & Admin Sorting:** `GET /api/department/complaints` and `GET /api/admin/complaints` accept `?sort=newest` (default) or `?sort=most-voted` (`voteCount DESC, createdAt DESC, id DESC`, `400` on invalid sort). Vote count never automatically changes `ComplaintPriority`.
