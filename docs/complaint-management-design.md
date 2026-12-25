# InfraResolve Complaint Management & Upload Security Design (Phase 4)

This document explains complaint creation, photo validation, local file storage, ownership protection, limited editing, and initial complaint history implemented in **Phase 4**.

> **Scope Note:** Phase 4 implements complaint creation, retrieval, limited editing, secure before-photo storage/retrieval, initial `REPORTED` history, and admin complaint listing. Automatic department assignment, Same Issue voting, expected resolution dates, 48-hour escalation, after-photos, resolution/confirmation, and frontend complaint pages are **planned for future phases**.

---

## 1. Architecture & Request Flow

- **`CategoryController` / `CategoryService`**: Exposes `GET /api/categories` to any authenticated active user, returning active categories sorted alphabetically (`CategoryResponse`).
- **`ComplaintController` / `ComplaintService`**:
  - `POST /api/complaints` (`multipart/form-data`, `STUDENT` or `STAFF` only)
  - `GET /api/complaints/my` (`STUDENT` or `STAFF` only, newest-first, optional `?status=...`)
  - `GET /api/complaints/{id}` (object-level authorization)
  - `PUT /api/complaints/{id}` (`STUDENT` or `STAFF` only, `REPORTED` + unassigned + no `firstResponseAt`)
  - `GET /api/complaints/{id}/photo` (authorized binary image stream)
  - `GET /api/complaints/{id}/history` (chronological history)
- **`AdminComplaintController`**: Exposes `GET /api/admin/complaints` (`ADMIN` only, newest-first, optional `status` and `categoryId` filters).

---

## 2. Secure Photo Validation & Storage (`FileStorageService`)

- **Upload Root:** Configured via `app.upload.dir=${UPLOAD_DIR:uploads}` (resolved to a normalized absolute path, e.g., `backend/uploads/complaints/before/`). Never exposed via a static resource handler.
- **Size Limits:** `spring.servlet.multipart.max-file-size=5MB`, `max-request-size=6MB`, plus explicit `5 MiB` (`5 * 1024 * 1024` bytes) enforcement in `FileStorageService` (`413 Payload Too Large`).
- **Content Inspection (`ImageIO`):** Client filenames and `Content-Type` headers are ignored. `ImageIO` detects the actual format (accepting only **JPEG** and **PNG**; rejecting GIF, SVG, HTML, text, PDF, ZIP, corrupted files with `415` or `400`).
- **Dimension Limits:** Validated *before* full decoding (`1x1` up to `4096x4096`, max `12,000,000` total pixels).
- **Re-encoding & UUID Naming:** Validated images are decoded and re-encoded into a fresh JPEG/PNG byte stream to strip metadata/trailing payloads, then written to `<UUID>.jpg` or `<UUID>.png`. Only the relative path (`complaints/before/<UUID>.jpg`) is stored in PostgreSQL.
- **Path Traversal & Symlink Protection:** `Path.resolve` + `normalize()` + `toRealPath()` checks ensure paths never escape `uploadRoot`.
## 6. Known Limitations & Postponed Features (Phase 4)

- **Photo replacement:** Not supported in Phase 4 (`PUT /api/complaints/{id}` updates text and category only).
- **Complaint deletion:** Physical complaint deletion is not supported; records remain for auditability.
- **Full text-edit history auditing:** Postponed (text edits update `updatedAt` without creating misleading `STATUS_CHANGED` history rows).
- **Pagination:** `GET /api/complaints/my` and `GET /api/admin/complaints` return full sorted lists in Phase 4; pagination is postponed.
- **Malware scanning:** Production-grade antivirus/malware scanning is outside Phase 4 scope.
- **Windows symlink test:** `FileStorageServiceTest.shouldPreventSymlinkEscapeOutsideUploadRoot` is skipped on unprivileged Windows hosts and remains unverified in this environment.
- **Crash atomicity:** Local file storage and PostgreSQL transactions cannot be completely atomic during an unexpected process crash.


---

## 3. Database Transactions & File Cleanup

`ComplaintService.createComplaint` runs inside `@Transactional`:
1. Validates user, category, and photo, then stores the photo on disk.
2. Registers a `TransactionSynchronization` (`afterCompletion`).
3. Saves the `Complaint` (initially `REPORTED`, then automatically assigned to the category's active department with status `ASSIGNED` in Phase 5) and both initial `ComplaintHistory` entries (`REPORTED` and `ASSIGNED`).
4. If either database save fails or the transaction fails to commit, `afterCompletion(status != STATUS_COMMITTED)` deletes the newly uploaded photo so orphan files are not left behind. *(Unexpected JVM/OS crashes between file write and DB commit can still leave orphan files because filesystem and DB are not a distributed transaction.)*

---

## 4. Ownership & Object-Level Access Control

- **Reporters (`STUDENT` / `STAFF`):** Can view, edit (only while `REPORTED`, `department == null`, and `firstResponseAt == null`), and view photos/history for **their own** complaints only.
- **Department Officials (`DEPARTMENT_OFFICIAL`):** Can view details, photos, and history **only** when the complaint is assigned to their department (`department_id` matches).
- **Admins (`ADMIN`):** Can view all complaints, photos, and history via `/api/admin/complaints` and `/api/complaints/{id}*`, but cannot edit reporter-submitted text via `PUT /api/complaints/{id}` or delete complaints.
- **Unauthorized Access:** Returns `404 Not Found` on `/api/complaints/{id}*` so existence of inaccessible complaints is not leaked.

---

## 5. Postman Testing Sequence (Isolated Test Environment)

1. `GET /api/auth/csrf` → copy `token`
2. `POST /api/auth/register` (temporary `STUDENT`, include `X-CSRF-TOKEN`) → `201`
3. `POST /api/auth/login` (include `X-CSRF-TOKEN`) → `200` *(rotates `JSESSIONID` and CSRF token)*
4. `GET /api/auth/csrf` → copy **fresh** `token`
5. `GET /api/categories` → copy an active `id`
6. `POST /api/complaints` (`form-data`: `title`, `description`, `location`, `categoryId`, `photo` file; include `X-CSRF-TOKEN`) → `201`
7. `GET /api/complaints/my` → `200`
8. `GET /api/complaints/{id}` → `200`
9. `GET /api/complaints/{id}/photo` → `200` (`image/jpeg` or `image/png`)
10. `GET /api/complaints/{id}/history` → `200`
11. `PUT /api/complaints/{id}` (JSON `title`, `description`, `location`, `categoryId`; include `X-CSRF-TOKEN`) → `200`
12. `GET /api/admin/complaints` (as `STUDENT`) → `403`
13. `POST /api/auth/logout` (include `X-CSRF-TOKEN`) → `200`
14. `GET /api/complaints/my` → `401`
