# InfraResolve Authentication & Security Design (Phase 3)

This document explains the session-based authentication, CSRF protection, BCrypt password hashing, and role-based authorization implemented in **Phase 3**.

> **Scope Note:** Phase 3 implements account authentication, session management, CSRF protection, admin bootstrap, and basic admin user management. Institutional email verification, password recovery, MFA, production rate limiting, and complaint workflows are **not** implemented yet.

---

## 1. Authentication Architecture

InfraResolve uses **stateful, session-based authentication** powered by Spring Security:

- **`SecurityFilterChain` (`SecurityConfig`)**: Defines public vs. authenticated vs. `ADMIN`-only routes, disables form login and HTTP Basic, and returns JSON `401` / `403` responses instead of HTML redirects.
- **`CustomUserDetailsService`**: Loads `User` records from PostgreSQL by normalized email (`trim().toLowerCase(Locale.ROOT)`), maps `Role` to `ROLE_<NAME>`, and maps `active` to account enabled/disabled status.
- **`BCryptPasswordEncoder` (strength 12)**: Encodes passwords on registration, admin user creation, and admin bootstrap. Plaintext passwords are never stored or compared directly.
- **`HttpSessionSecurityContextRepository`**: Persists the authenticated `SecurityContext` in the server's HTTP session (`JSESSIONID` cookie).
- **`ActiveUserValidationFilter`**: A focused `OncePerRequestFilter` that checks whether an already-authenticated user is still `active = true` in the database; if deactivated by an admin, it immediately invalidates their session and returns `401 Unauthorized`.

> **In-Memory Sessions:** HTTP sessions are stored in application server memory (no database session table). Restarting the Spring Boot backend invalidates all active sessions.

---

## 2. Registration Flow (`POST /api/auth/register`)

1. Client fetches a CSRF token from `GET /api/auth/csrf`.
2. Client sends `POST /api/auth/register` with `name`, `email`, `password`, `role`, and the `X-CSRF-TOKEN` header + `JSESSIONID` cookie.
3. `RegisterRequest` validates non-blank fields, email format, minimum 8 characters, and BCrypt's 72 UTF-8 byte maximum (without silently truncating).
4. `AuthService.register()` trims `name`, normalizes `email` to lowercase, rejects `ADMIN` and `DEPARTMENT_OFFICIAL` (`400 Bad Request`), checks for duplicate email (`409 Conflict`, also catching `DataIntegrityViolationException` for race conditions), hashes the password with BCrypt, and saves the user (`active = true`, `department = null`).
5. Returns `201 Created` with `UserResponse` (excluding `passwordHash`). Users are **not** automatically logged in after registration.

*(Self-registered `STUDENT` and `STAFF` accounts are not institutionally verified in Phase 3.)*

---

## 3. Login & Session Persistence Flow (`POST /api/auth/login`)

1. Client sends `POST /api/auth/login` with `email`, `password`, and valid CSRF token + session cookie.
2. `AuthController.login()` normalizes `email` and delegates to `AuthenticationManager.authenticate(...)` (`DaoAuthenticationProvider`).
3. Invalid email, wrong password, or inactive account (`active = false`) all return the same generic `401 Unauthorized` JSON:
   ```json
   { "status": 401, "message": "Invalid email or password" }
   ```
4. On success, `SessionAuthenticationStrategy` (`ChangeSessionIdAuthenticationStrategy` + `CsrfAuthenticationStrategy`) **rotates the `JSESSIONID`** (preventing session fixation) and **rotates the CSRF token**.
5. `SecurityContextRepository.saveContext(...)` stores the authenticated context in the HTTP session.
6. Subsequent requests (such as `GET /api/auth/me`) send the `JSESSIONID` cookie automatically; `AuthService.getCurrentUser(...)` loads the current user inside a read-only transaction.

---

## 4. Logout Flow (`POST /api/auth/logout`)

1. Client sends `POST /api/auth/logout` with the `JSESSIONID` cookie and a valid `X-CSRF-TOKEN` header (retrieved after login via `GET /api/auth/csrf`).
2. Spring Security invalidates the HTTP session, clears `SecurityContext`, deletes `JSESSIONID`, and returns `200 OK`:
   ```json
   { "message": "Logged out successfully" }
   ```
3. Subsequent `GET /api/auth/me` requests return `401 Unauthorized`.

---

## 5. CSRF Protection & Session Cookies

- **CSRF Token Endpoint:** `GET /api/auth/csrf` returns:
  ```json
  { "token": "...", "headerName": "X-CSRF-TOKEN" }
  ```
- Every `POST`, `PUT`, `PATCH`, and `DELETE` request (including `/api/auth/register`, `/api/auth/login`, `/api/auth/logout`, and `/api/admin/**`) requires the matching `X-CSRF-TOKEN` header and `JSESSIONID` cookie.
- **Session Cookie Settings (`application.properties`):**
  - `server.servlet.session.timeout=30m`
  - `server.servlet.session.cookie.http-only=true`
  - `server.servlet.session.cookie.same-site=lax`
  - `server.servlet.session.cookie.secure=${SESSION_COOKIE_SECURE:false}` *(must be set to `true` over HTTPS in production)*

---

## 6. Role-Based Authorization & Admin Management

- **Public:** `GET /api/health`, `GET /api/auth/csrf`, `POST /api/auth/register`, `POST /api/auth/login`
- **Authenticated (any role):** `GET /api/auth/me`, `POST /api/auth/logout`
- **`ADMIN` only:**
  - `GET /api/admin/users` — Lists all users (`UserResponse` DTOs, no `passwordHash`).
  - `POST /api/admin/users` — Creates `STUDENT`, `STAFF`, `DEPARTMENT_OFFICIAL` (requires active `departmentId`), or `ADMIN`.
  - `PUT /api/admin/users/{id}/active` — Activates/deactivates a user; prevents self-deactivation and prevents deactivating the last active `ADMIN` (using a pessimistic write lock).
  - `GET /api/admin/departments` — Lists active departments (`id`, `name`).

---

## 7. Postman Testing Sequence

Postman automatically stores and sends the `JSESSIONID` cookie via its Cookie Jar.

1. `GET http://localhost:8080/api/health` → `200 OK`
2. `GET http://localhost:8080/api/auth/csrf` → Copy `token`
3. `POST http://localhost:8080/api/auth/register` (Header `X-CSRF-TOKEN: <token>`) → `201 Created`
4. `POST http://localhost:8080/api/auth/login` (Header `X-CSRF-TOKEN: <token>`) → `200 OK` (rotates session & CSRF token)
5. `GET http://localhost:8080/api/auth/csrf` → Copy **fresh** `token`
6. `GET http://localhost:8080/api/auth/me` → `200 OK`
7. `GET http://localhost:8080/api/admin/users` (as `STUDENT`) → `403 Forbidden`
8. `POST http://localhost:8080/api/auth/logout` (Header `X-CSRF-TOKEN: <fresh-token>`) → `200 OK`
9. `GET http://localhost:8080/api/auth/me` → `401 Unauthorized`

---

## 8. Known Security Limitations (Planned for Later / Production)
- Institutional email verification, password reset, MFA, and login rate limiting are not implemented in Phase 3.
- `SESSION_COOKIE_SECURE` defaults to `false` for local HTTP development and must be `true` in production HTTPS deployments.
