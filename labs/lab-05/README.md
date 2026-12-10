# CSS-3008 Labs 5–6 — Appointment access desk

Lab 6 extends this same application. The root [README](../../README.md)
defines the Downstream contract, Docker run command, CI and freeze.

Russian code defense guide: [DEFENSE-CODE-RU.md](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-05/DEFENSE-CODE-RU.md>) — source locations, explanations, demonstration steps and assignment differences.

## Reject and delete appointments

STAFF can select a REQUESTED appointment, enter a reason (1–500 characters)
and click **Reject appointment**. The client sees REJECTED and the explanation
in their own list and selected record. The employee identity comes from JWT.
Confirmed, completed, rejected and deleted records cannot be rejected again.

CLIENT can select their own REQUESTED or REJECTED record and click
**Delete my request**. It disappears from both active lists and direct reads
return 404. The row and rejection history are retained using `deleted_at`;
this preserves history. Confirmed/completed records cannot be deleted (409).
Foreign deletion returns 404; employees cannot delete client requests (403).

API: `POST /api/v1/appointments/{id}/reject` with `{ "reason": "..." }` → 200;
`DELETE /api/v1/appointments/{id}` → 204. V4 adds the status and metadata without
editing earlier migrations. Atomic status conditions prevent an acceptance
from racing with deletion or rejection. UI buttons activate after selecting
an eligible record; the backend independently enforces all rules.

## Client and employee workflow

The roles now match an appointment booking system:

- **CLIENT** registers a personal account, sends an appointment request and
  reads only their own requests and statuses.
- **STAFF** sees the incoming queue, including client usernames, selects a
  request and accepts it: REQUESTED → CONFIRMED. Employees cannot create
  client requests or register themselves through the public form.

The public registration always assigns CLIENT. Classroom accounts are
`client` / `client-dev` and `employee` / `employee-dev`. Previously registered
personal accounts automatically receive CLIENT on their next login.

`GET /api/v1/appointments` returns the client's own list or the staff queue.
The request owner comes from the verified JWT subject and is committed in
the same transaction as the appointment. Foreign UUIDs return 404 for clients;
client confirmation attempts return 403 before the service. V3 adds ownership
without changing V1/V2 or existing appointment rows. Legacy rows without an
owner are visible to staff only. Refresh the list to see status changes.

## Custom account registration extension

At the user's request, the local dev application now also supports personal
accounts. On `/`, choose **New here? Create an account**, enter a username
(3–64 letters/numbers/dots/underscores/hyphens) and a password (8+ characters,
at most 72 UTF-8 bytes). Registration automatically signs in and opens the
workspace. Later, sign in with exactly those credentials.

`POST /api/v1/auth/register` returns 201 with the username and client
authority; invalid fields return 400 and a taken/reserved name returns 409.
Passwords are BCrypt hashes in PostgreSQL's `registered_account` table, added
by Flyway **V2**. V1 remains unchanged. Accounts survive server restarts.
New accounts always receive CLIENT, regardless of any submitted role.
The classroom employee account remains available for senior actions.

This is an explicit extension beyond the original Lab 5 requirement of two
in-memory users and no account table. Registration is enabled in `dev` only;
the production identity configuration is still outside this lab's scope.

Spring Security and a custom auth page for the same Appointment product from
Labs 1–4. Java 21, Spring Boot 3.4.13, PostgreSQL, Hibernate and the **unchanged
Flyway V1** carry forward. The business key is `businessKey`; paths use UUIDs.
The existing policy still allows `REQUESTED → CONFIRMED → COMPLETED` and rejects
skipping confirmation or moving a completed appointment.

This lab exposes **confirm**, the existing `REQUESTED → CONFIRMED` transition.
It updates the stored status and keeps the row. Lab 6 makes reconfirmation
idempotent: it returns 200/CONFIRMED without another notification. Trying to
confirm a completed appointment still returns `409 INVALID_TRANSITION`.

## Run

From the repository root, on the classroom Windows machine:

```powershell
.\labs\lab-05\tools\run.ps1 -Task verify
.\labs\lab-05\tools\run.ps1
```

The helper reuses Lab 3's local PostgreSQL cluster on port 55432, discovers
Java 21 and Maven (including IntelliJ's bundled tools), and restores `JAVA_HOME`
afterward. It supports Windows PowerShell 5.1 and PowerShell 7. You can supply
`-JavaHome` and `-MavenHome`. It does not edit system
settings. If using your own running database, first set `CSS_DEV_DB_URL`.

With Java 21 and Maven already on your PATH, the standard commands also work:

```powershell
.\labs\lab-03\tools\start-local-postgres.ps1
Set-Location .\labs\lab-05
mvn -q verify
mvn spring-boot:run -Dspring-boot.run.profiles=dev
```

Open the [sign-in page](http://localhost:8080/), [Swagger UI](http://localhost:8080/swagger-ui.html),
or [OpenAPI document](http://localhost:8080/v3/api-docs).
Only one lab application can use port 8080 at a time.

`dev` is the default profile. It uses database `css`, user/password `css`/`css`,
and schema `appointment_midterm`, just like Lab 4. Test contexts use the separate
`appointment_lab5_test` schema. Do not run the `test` profile for normal work.
The notification adapter attempts one HTTP POST `/notifications` after the
status transaction commits. Its failure preserves the success response.

## Access rules

| Action | CLIENT (junior) | STAFF (senior) | No token |
| --- | --- | --- | --- |
| `POST /api/v1/auth/login` | anyone | anyone | allowed |
| `POST /api/v1/auth/register` — custom registration extension | anyone | anyone | allowed |
| `POST /api/v1/appointments` — send request | yes | 403 | 401 |
| `GET /api/v1/appointments/{id}` — read | own only | all | 401 |
| `POST /api/v1/appointments/{id}/confirm` — locked status change | 403 | yes | 401 |
| `GET /api/me` | yes | yes | 401 |
| `GET /actuator/health`, `/actuator/info` | anyone | anyone | allowed |
| `GET /actuator/env`, `/actuator/heapdump`, `/actuator/metrics` | 404 | 404 | 404 |
| `GET /`, `/appointments`, `/index.html`, `/auth.css`, `/auth.js` — page shell/assets | anyone | anyone | allowed |
| springdoc UI and `/v3/api-docs/**` | anyone | anyone | allowed |
| Anything outside these API/public routes | 403 | 403 | 401 |

The locked matcher precedes `/api/v1/**`. Both the URL rule and the application
service's `@PreAuthorize` require `STAFF`. The final rule is `denyAll()`.
Unknown routes inside the general `/api/v1/**` namespace still need one of these
roles and return 404 if no controller exists. `env`, `heapdump` and `metrics`
are not exposed and return 404. Health and info are
public under Actuator.

## Dev-only accounts

| Username | Classroom password | Role |
| --- | --- | --- |
| `client` | `client-dev` | `CLIENT` |
| `employee` | `employee-dev` | `STAFF` |

The page labels these accounts **DEV ONLY**. Its account buttons fill the form;
press **Sign in** to submit it. The `@Profile("dev")` in-memory manager stores
BCrypt hashes produced by `PasswordEncoderFactories.createDelegatingPasswordEncoder()`.
The two classroom accounts remain in memory; custom accounts use the V2 table
described above. Outside `dev`, the login
manager rejects credentials: production user provisioning is outside this lab.

## Browser demonstration

1. Open `/` and register your own client account, or sign in as `client` / `client-dev`.
2. The client workspace shows **My appointments** and the request form.
3. Send a request: 201, REQUESTED. It appears in the client's list.
4. Log out, then sign in as `employee` / `employee-dev`.
5. The staff workspace shows incoming requests with their client usernames.
6. Select the request and click **Accept appointment**: 200, CONFIRMED.
7. Sign in as the same client again to see the updated status in their own list.
8. A different client cannot see or read this request, even with its UUID.
9. Anonymous requests are 401; a client token on `/confirm` is 403; a repeated confirmation is 200 without another outbound POST.

The JWT stays in a closure-local JavaScript variable. It never appears in page
text, a URL, browser storage, or application logs. Refreshing or logging out
drops it. Logout does not revoke an already-issued stateless JWT elsewhere;
it expires after 15 minutes. Logout automatically sends a read without a token
to demonstrate 401. Every request sends `X-Correlation-Id`. Error JSON
and that ID are visible; stack traces are never displayed.

The sign-in and workspace pages have separate URLs. Client-side navigation
uses the History API and switches the visible page without reloading the
document, so the JWT remains only in its JavaScript variable. A direct visit
to `/appointments`, a full refresh, or an expired token returns to sign-in.
The public `/appointments` route serves only the static page shell; all data
requests still pass through the existing API authorization rules. Selection is cleared at logout. Each account loads its own authorized list.

## HTTP contract

`POST /api/v1/auth/login` accepts `{"username":"client","password":"client-dev"}`
and returns `accessToken`, `tokenType: "Bearer"`, `expiresIn: 900`.
The authentication manager verifies BCrypt, and `TokenService` signs HS256
through Spring's `JwtEncoder`. Claims are only `iss`, `sub`, `iat`, `exp`, `roles`.
Issuer is `appointment`; role names in the token have no `ROLE_` prefix.
The resource server verifies the signature, HS256, timestamps and issuer, and
adds `ROLE_` when converting roles to authorities. API calls use
`Authorization: Bearer <token>`.

| Failure | HTTP | code | message |
| --- | --- | --- | --- |
| Unknown username or wrong password | 401 | UNAUTHENTICATED | bad username or password |
| Missing, malformed, expired, wrong-signature or wrong-issuer token | 401 | UNAUTHENTICATED | valid token required |
| Wrong role | 403 | FORBIDDEN | not allowed for your role |
| Blank login/resource field | 400 | VALIDATION | field name and validation failure |
| Missing appointment UUID | 404 | NOT_FOUND | appointment was not found |
| Duplicate business key | 409 | DUPLICATE | appointment business key already exists |
| Disallowed confirmation | 409 | INVALID_TRANSITION | policy explanation |

Every error has exactly `code`, `message`, `correlationId`. The response header
echoes `X-Correlation-Id`, or contains a generated UUID when absent/blank.
Filter failures use an authentication entry point and access-denied handler;
controller/method failures use the same `ApiError` record in the advice.

`POST /api/v1/appointments/{id}/confirm` has no request DTO. Any supplied `actor`
or `role` field is ignored. The actor comes exclusively from
`Authentication.getName()`. The service checks the plain-Java domain policy,
updates the database in one transaction, and logs only the UUID/status. The
conditional update also checks the old status, preventing stale writes.

Sessions are stateless; CSRF, form login, HTTP Basic, built-in logout and
request caching are disabled. Assets and API share one origin, so no CORS
configuration is needed. Swagger supports the **Authorize** Bearer control.

## Configuration

| File/profile | JWT secret |
| --- | --- |
| `application.yaml` | none; only issuer `appointment` |
| `application-dev.yaml` | classroom `app.jwt.secret`, at least 32 characters/UTF-8 bytes |
| `application-prod.yaml` | `${CSS_JWT_SECRET}` without a default |

A short/missing key fails configuration binding at startup. There is no JWT
secret literal under `src/main/java`. Production additionally requires
`CSS_DB_URL`, `CSS_DB_USER`, `CSS_DB_PASSWORD`. Do not activate `dev` in production.
The downstream RestClient uses Lab 4's URL and timeout configuration;
both connect and read timeouts use that Duration (dev remains 2s).

## Verification

`mvn -q verify` uses real PostgreSQL. Security filters remain enabled.

- `AppointmentControllerTest`: inherited Lab 4 201/400/404/409/415/500 cases,
  now with junior JWT authorities; blank fields never call the service.
- `SecurityControllerTest`: web slice with the real chain, mocked service and
  `@MockitoBean JwtDecoder`; anonymous 401, junior 403 without service calls,
  senior success and trusted actor, public Actuator health 200, `/api/me`, login
  errors and denied paths. The slice imports Actuator and a dispatcher bean to
  exercise its real endpoint, rather than a stand-in health controller.
- `TokenServiceTest`: no web/context/database; real HS256 signing/decoding,
  issuer, role names, 900-second expiry, wrong issuer/signature/expired token,
  and short-key rejection.
- `SecurityIntegrationTest`: real BCrypt login, real signed JWT conversion,
  PostgreSQL row unchanged after junior denial, senior persistence, forbidden
  policy move, method-security checks, health 200, open docs and static assets.
- `AuthenticationProfileTest`: no dev accounts in prod; a short secret prevents startup.
- Inherited Hibernate, policy, ID and service tests preserve Lab 3/Lab 4 behavior.

Reports are in `target/surefire-reports`; `target/` is ignored by Git.
See [PR-CHECKLIST.md](PR-CHECKLIST.md) for the hand-in checklist and
[DEMO-RU.md](DEMO-RU.md) for a short Russian explanation.

Implementation references: [Spring JWT resource server](https://docs.spring.io/spring-security/reference/6.5/servlet/oauth2/resource-server/jwt.html)
and [NimbusJwtEncoder (Security 6.4 API)](https://docs.spring.io/spring-security/site/docs/6.4.5/api/org/springframework/security/oauth2/jwt/NimbusJwtEncoder.html).
