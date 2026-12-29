# InfraResolve — Backend Dependency Security Audit (AUD-09)

## 1. Audit Metadata & Scanner Verification

- **Project:** InfraResolve — Infrastructure Issue Tracking and Resolution System (`backend`)
- **Audit Phase:** Phase 12C.1 & Phase 12C.1B
- **Scan Date:** `2026-12-28`
- **Scanner:** Google OSV-Scanner (`osv-scanner_windows_amd64.exe`)
  - **Version:** `2.8.1` (`osv-scalibr` `0.5.4`, commit `1ee9155198d8701459969e99cf07c9520a7f2111`, built `2026-12-22T04:23:26Z`)
  - **Official Source:** `https://github.com/google/osv-scanner/releases/tag/v2.8.1`
  - **SHA-256 Verified:** `AA70D283726977941FF7A0F227601F763B359B68D81F24E8514E7FE7B90809AF`
- **Advisory Database:** OSV (`https://osv.dev`)
- **Runtime Baseline:** Java `25.0.1` LTS, Spring Boot `3.5.16`, PostgreSQL `18.4`

## 2. Dependency Inventory & Scan Coverage

- **Direct `pom.xml` scan limitation:** Running `osv-scanner scan -L backend/pom.xml` detects only `8` parent-managed/unversioned entries and skips them (`No issues found`), while scanning `backend/target/backend-0.0.1-SNAPSHOT.jar` directly exits with `128` (`No package sources found`).
- **Resolved Production Inventory (`compile` + `runtime`, excluding `test` and `spring-boot-devtools`):**
  - `70` unique Maven production artifacts (`61` runtime/compile JARs + `9` `spring-boot-starter*` descriptor artifacts).
  - Packaged `BOOT-INF/lib` inside `backend/target/backend-0.0.1-SNAPSHOT.jar`: `62` JARs (`61` Maven runtime/compile JARs + `spring-boot-jarmode-tools-3.5.16.jar`).
  - CycloneDX Production SBOM (`bom.json`, generated temporarily outside Git via `cyclonedx-maven-plugin` `2.9.1`): `71` components (`70` Maven artifacts + `com.infraresolve:backend:0.0.1-SNAPSHOT`), all `71` scanned by OSV-Scanner (`100%` SBOM coverage).
  - `spring-boot-jarmode-tools:3.5.16` (not in the Maven `compile`+`runtime` SBOM) was queried directly against `https://api.osv.dev/v1/query` and returned `0` known vulnerabilities.

## 3. Verified Dependency Updates (`backend/pom.xml`)

The following Spring Boot `3.5.16`-compatible dependency management properties were verified on Maven Central and added to `backend/pom.xml` without altering application architecture or upgrading Spring Boot to `4.x`:

| Property | Previous (`3.5.16` BOM) | Updated | Resolved Artifacts |
| :--- | :--- | :--- | :--- |
| `postgresql.version` | `42.7.11` | `42.7.12` | `org.postgresql:postgresql:42.7.12` |
| `jackson-bom.version` | `2.21.4` | `2.21.7` | `jackson-core`, `jackson-databind`, `jackson-datatype-jdk8`, `jackson-datatype-jsr310`, `jackson-module-parameter-names` (`2.21.7`), `jackson-annotations` (`2.21`) |
| `tomcat.version` | `10.1.55` | `10.1.62` | `tomcat-embed-core`, `tomcat-embed-el`, `tomcat-embed-websocket` (`10.1.62`) |
| `log4j2.version` | `2.24.3` | `2.25.5` | `log4j-api`, `log4j-to-slf4j` (`2.25.5`) |

## 4. Before-and-After Vulnerability Results

| Metric | Before (`3.5.16` defaults) | After (`pom.xml` overrides) | Delta |
| :--- | :---: | :---: | :---: |
| Affected packages | `11` | `6` | `-5` |
| Package-level occurrences | `31` | `10` | `-21` |
| Unique OSV advisories | `30` | `9` | `-21` (`70%` reduction) |
| Critical occurrences | `10` | `4` | `-6` |
| High occurrences | `9` | `2` | `-7` |
| Medium occurrences | `12` | `4` | `-8` |
| Low occurrences | `0` | `0` | `0` |
| Newly introduced findings | — | `0` | `0` |

**Resolved (21 occurrences / 21 unique advisories):**
- `org.postgresql:postgresql` (`42.7.11` → `42.7.12`): `1` High (`GHSA-j92g-9f8w-j867` / `CVE-2026-54291`)
- `com.fasterxml.jackson.core:jackson-core` (`2.21.4` → `2.21.7`): `2` High (`GHSA-7hhh-6rmp-j9qf`, `GHSA-p6pp-m3f8-5c89`)
- `com.fasterxml.jackson.core:jackson-databind` (`2.21.4` → `2.21.7`): `3` High, `6` Medium (`9` advisories)
- `org.apache.tomcat.embed:tomcat-embed-core` (`10.1.55` → `10.1.62`): `6` Critical, `1` High, `1` Medium (`8` advisories)
- `org.apache.logging.log4j:log4j-api` (`2.24.3` → `2.25.5`): `1` Medium (`GHSA-qv9r-c865-cp47` / `CVE-2026-49844`)

## 5. Remaining Spring Advisories — Applicability Assessment

Maven Central confirms `spring-framework-bom:6.2.19` and `spring-security-bom:6.5.11` are the final open-source releases in their `6.2.x` / `6.5.x` lines (`6.2.20` is Enterprise Support Only; open-source fixes are in `7.0.x` / Spring Boot `4.x`).

| Advisory (CVE) | Package & Version | CVSS | Exploitation Condition | Used in InfraResolve? | Source Evidence & Assessment | Open-Source Fix |
| :--- | :--- | :---: | :--- | :--- | :--- | :--- |
| `GHSA-qrf8-rpgm-gx6r` (`CVE-2026-59414`) | `spring-boot-autoconfigure:3.5.16` | `9.1` | `EndpointRequest` or `PathRequest` matchers with trailing slashes | **No** | `Select-String` confirms zero `EndpointRequest`/`PathRequest` usage; `SecurityConfig.java` uses `authorizeHttpRequests().requestMatchers(...)` string patterns. **Not applicable.** | None listed (`--`) |
| `GHSA-cqhh-73qg-8434` (`CVE-2026-59313`) | `spring-webmvc:6.2.19` | `9.8` | Functional web framework Server-Sent Events (SSE) | **No** | Zero SSE / `ServerResponse.sse` / `SseEmitter` usage in `backend/src/main/java`. **Not applicable.** | `7.0.9` (Boot 4) |
| `GHSA-j9f9-w8pj-32f8` (`CVE-2026-47890`) | `spring-webmvc:6.2.19` | `9.8` | SSE with view fragments | **No** | Zero SSE or view-fragment rendering. **Not applicable.** | `7.0.9` (Boot 4) |
| `GHSA-pc63-qcmh-9cmg` (`CVE-2026-47884`) | `spring-webmvc:6.2.19` | `9.8` | `XsltView` with `/**` view rendering | **No** | Zero `XsltView` usage; REST JSON API + React SPA. **Not applicable.** | `7.0.9` (Boot 4) |
| `GHSA-53cv-4frm-9p27` (`CVE-2026-47889`) | `spring-web:6.2.19` | `7.5` | WebFlux on Jetty 12 Core reactive adapter | **No** | Servlet MVC on Tomcat `10.1.62` (not WebFlux/Jetty). **Not applicable.** | `7.0.9` (Boot 4) |
| `GHSA-549f-4rpc-3rw9` (`CVE-2026-59281`) | `spring-web:6.2.19` | `6.1` | `Errors.getFieldErrors()` / `EscapedErrors` HTML rendering | **No** | Returns JSON `ErrorResponse`; no server-side HTML/JSP views. **Not applicable.** | `7.0.9` (Boot 4) |
| `GHSA-jvvm-h938-83p5` (`CVE-2026-59273`) | `spring-security-web:6.5.11` | `6.6` | `ELRequestMatcher` bound to untrusted bean input | **No** | Zero `ELRequestMatcher` usage in `backend/src/main/java`. **Not applicable.** | `7.0.9` (Boot 4) |
| `GHSA-96vf-qc2m-7q49` (`CVE-2026-59282`) | `spring-beans:6.2.19` | `7.5` | `AbstractNestablePropertyAccessor` auto-growing `List` index handling during `WebDataBinder` property-path binding | **No** | Controllers bind JSON DTOs via `@RequestBody` (Jackson) and scalar `@RequestParam`/`@RequestPart` fields; no `@ModelAttribute` or nested/indexed `List` property paths are bound. **Low / unlikely exposure.** | `7.0.9` (Boot 4) |
| `GHSA-vj7f-9q44-g5xv` (`CVE-2026-59276`) | `spring-security-core` & `spring-security-web` `6.5.11` | `5.9` | Non-constant-time `String.equals()` in `DigestAuthenticationFilter`, `InMemoryOAuth2AuthorizationService`, `KeyBasedPersistenceTokenService`, `BalloonHashingPassword4jPasswordEncoder`, `Pbkdf2Password4jPasswordEncoder` | **No** | `Select-String` confirms none of these five classes are used; InfraResolve uses `DaoAuthenticationProvider`, `BCryptPasswordEncoder(12)`, and `HttpSessionCsrfTokenRepository`. **Not used in current execution paths.** | `7.0.7` (Boot 4) |

## 6. Verification & Production JAR Integrity

- **Backend Regression (`.\mvnw.cmd clean test` on `infraresolve_test`):** `19` test classes, `70` tests run, `69` passed, `0` failed, `0` errors, `1` skipped (conditional Windows symlink test), `BUILD SUCCESS` (`04:54 min`).
- **Frontend Verification:** `npm run lint` (`46` files, `0` warnings, `0` errors), `npm run build` (`71` modules, `745ms`), `npm audit --omit=dev` (`0` vulnerabilities).
- **Production JAR (`backend/target/backend-0.0.1-SNAPSHOT.jar`):**
  - Size: `58326702` bytes
  - SHA-256: `3CC880792AE726664421B88A8F6287BDC531C72C992C145D6D27F1099EAA07CC`
  - Excluded (`0` entries): `spring-boot-devtools`, `*Test.class`, `application-test.properties`, `.env`, `uploads/`, `node_modules/`.
- **Isolated `prod` Startup (`127.0.0.1:8085`, `infraresolve_prod_verify` with dedicated temporary role):**
  - Ready in `13069 ms` (`13.07s`); Hibernate `validate` passed.
  - `/`, `/login`, `/student/dashboard`, `/admin/dashboard`, `/assets/index-BtbPdhBC.js`, `/assets/index-DZrNxTWD.css`, `/api/health` → `200`; `/assets/missing-asset.js` → `404`; `/api/auth/me`, `/api/complaints/my`, `/api/admin/users` → `401`; `POST /api/auth/register` (no CSRF) → `403`.
  - Session cookie verified: `Set-Cookie: JSESSIONID=<redacted>; Path=/; Secure; HttpOnly; SameSite=Lax`.

## 7. AUD-09 Status & Deployment Security Requirements

- **AUD-09 Status:** **Partially remediated / Open for Spring `6.x` baseline acceptance.** All `21` fixable `3.5.16`-compatible vulnerabilities (`postgresql`, `jackson`, `tomcat`, `log4j`) are resolved. Of the `9` remaining unique Spring advisories, `7` are not applicable to InfraResolve and `2` (`GHSA-96vf-qc2m-7q49`, `GHSA-vj7f-9q44-g5xv`) have low practical risk; open-source patches require a future Spring Boot `4.x` upgrade.
- **Deployment Security Requirements (Phases 12C.2–12E):** Terminate TLS/HTTPS at the reverse proxy, keep `SESSION_COOKIE_SECURE=true`, enforce reverse-proxy rate limiting (`AUD-03`), use a dedicated least-privilege PostgreSQL role, and store uploads in a persistent `UPLOAD_DIR` with backups (`AUD-06`).
