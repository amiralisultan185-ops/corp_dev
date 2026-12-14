# Lab 5 verification — 2026-11-27

## Rejection and deletion — 2026-11-28

`mvn -q verify` passed 73 tests with zero failures/errors. New integration
checks cover staff-only rejection, required reasons, trusted rejected_by,
client-visible reason in detail/list, rejection as a terminal state, client-only
deletion, foreign deletion 404, anonymous deletion 401, staff deletion 403,
deleted records absent from lists/direct reads, deleted-request acceptance 404,
and confirmed-record deletion 409. V4 extends the status constraint and adds
reason/actor/deleted_at without editing prior migrations. Soft deletion retains
the stored row and reason; compare-and-update conditions guard concurrent moves.
Reports: target/verify-reject-delete.log and target/surefire-reports.

Browser QA verified the new buttons end to end: a client sent a dedicated QA
request; employee selected it, entered a reason, and rejected it (200 REJECTED).
The client then saw that exact reason in both their list and selected record,
deleted their request (204), and saw an empty list and disabled delete button.
The UI handled the empty 204 body successfully. PostgreSQL retained REJECTED,
the reason, employee identity and deleted_at before the exact QA row was cleaned
up. Existing user appointments were not modified. The server remains running.

## Client and employee roles — 2026-11-28

The user clarified the product workflow: CLIENT sends appointment requests;
STAFF reviews the incoming queue and accepts them. Registration assigns CLIENT.
Classroom accounts are now client/client-dev and employee/employee-dev.
V3 associates each new request with the verified client username atomically.
Clients can list/read only their own requests; staff can list/read all requests
and confirm them. A client guessing another UUID receives 404; only staff can
confirm, and staff cannot submit requests on behalf of clients.

`mvn -q verify` completed successfully with 71 tests and zero failures/errors.
The integration scenario proves owner spoofing is ignored, the second client's
list stays empty, foreign UUID reads fail, staff sees the client name, staff
creation is forbidden, and acceptance becomes visible to the original client.
Output: target/verify-client-staff.log. Earlier sections document prior versions.

Browser QA also completed the real flow: classroom client submitted a unique
request (201); employee saw its client name in the incoming queue, selected it
and accepted it (200); client signed in again and saw CONFIRMED in My appointments.
The employee request form was hidden and the client's acceptance control was
hidden. Only the exact QA appointment was removed afterwards; its owner row
was removed by the foreign-key cascade. Existing client accounts were preserved.

## Registration extension — 2026-11-28

User-requested personal accounts are now stored in PostgreSQL via Flyway V2.
70 tests passed with zero failures/errors, including custom password login,
wrong password rejection, username conflicts, validation and receptionist-only
registration even when a caller submits a senior role. Build packaging was
completed after stopping the old process that held the JAR open.

Browser QA created a new username/password through **New here? Create an account**,
observed automatic sign-in to `/appointments`, logged out, verified a wrong
password returned 401, and signed in again with the chosen password. A separate
PostgreSQL query confirmed the account's committed BCrypt hash. Only this QA
account was deleted afterward. The updated server was left running on port 8080.

This feature intentionally extends the original no-account-table requirement.
The records below describe the earlier lab-only version and its verification.

Local verification on Java 21.0.5, Spring Boot 3.4.13 and PostgreSQL 18.3.

## Automated checks

From the repository root:

```powershell
.\labs\lab-05\tools\run.ps1 -Task verify
```

The helper ran `mvn -q verify` successfully (exit 0). All 68 tests passed,
with zero failures/errors/skips. Filters were enabled throughout.

| Test class | Tests |
| --- | ---: |
| AppointmentIdTest | 8 |
| AppointmentPolicyTest | 4 |
| AuthenticationProfileTest | 2 |
| DevProfileTest | 1 |
| AppointmentControllerTest | 13 |
| AppointmentServiceTest | 2 |
| SecurityControllerTest | 15 |
| SecurityIntegrationTest | 5 |
| TokenServiceTest | 4 |
| AppointmentHibernateTest | 14 |
| **Total** | **68** |

Raw Maven output is in ignored `target/verify.log`; JUnit XML/text reports
are in `target/surefire-reports`. Expected error-path tests deliberately log
duplicate-key errors and one unexpected exception; the JUnit results are green.

The existing Lab 3 also completed `mvn -q verify` successfully: 26 tests,
zero failures/errors. Its raw run is in ignored `labs/lab-03/target/lab5-regression.log`.
JavaScript (`node --check`) and the PowerShell parser reported no syntax errors.

The launcher was also checked through the actual Windows PowerShell 5.1 executable.
Java's successful `-version` output on stderr is captured through .NET rather
than PowerShell's native error stream, avoiding `NativeCommandError` with the
script's strict error handling. `run.ps1` started the application on temporary
port 18085: both `/` and `/actuator/health` returned HTTP 200. The temporary
process tree was stopped afterward. A fresh `verify` run still passed all 68 tests.

## Browser verification

The packaged Spring Boot application served its own auth page on port 8080.
The preview used the isolated `appointment_lab5_test` schema, with dev users.
The page was inspected at its narrow default viewport and at 1280 × 900;
the temporary viewport override was reset afterward.

| Action | Observed |
| --- | --- |
| Open `/` | Custom Appointment page with dev accounts and role descriptions |
| Wrong password for reception | 401 UNAUTHENTICATED; bad username or password; correlationId |
| Receptionist login | 200; username `reception`, role RECEPTIONIST from `/api/me`; countdown |
| Create appointment | 201; UUID filled; REQUESTED |
| Receptionist confirms | 403 FORBIDDEN; a subsequent GET verified REQUESTED stayed REQUESTED |
| Logout | Token cleared; automatic next GET returned 401 |
| Coordinator login without restart | 200; username `coordinator`, role COORDINATOR; same selected UUID |
| Coordinator confirms | 200; CONFIRMED; a PostgreSQL query also verified the stored status |
| Confirm again | 409 INVALID_TRANSITION; page kept CONFIRMED |
| Create with blank title | 400 VALIDATION, title must not be blank, correlationId |
| Logout, then Read | 401 UNAUTHENTICATED, valid token required |

DOM inspection found no visible JWT, a password input with `type=password`,
and no horizontal document overflow at the inspected wide layout. Source
inspection confirmed no browser storage use. The temporary preview process
was stopped after QA; normal startup is documented in README.

## Preserved state

V1's SHA-256 matched Lab 4 byte for byte. No new account migration was added.
The domain has no Spring or web-validation imports. The classroom JWT key
does not appear in `src/main/java`; production has `${CSS_JWT_SECRET}` without
a default. Build outputs are ignored by Git.

| Existing table | Before | After checks and Lab 3 regression |
| --- | ---: | ---: |
| public.appointment | 0 | 0 |
| appointment_lab3_test.appointment | 1 | 1 |
| appointment_midterm.appointment | 1 | 1 |

Lab 5 tests operate only on their own test schema. The browser's test row is
disposable and is cleared by a later test run. Earlier lab source modules were
preserved. The root README now lists Lab 5.

The PR title's actual team Story ID remains a hand-in placeholder; it cannot
be inferred from the assignment. No remote push or PR creation was performed.

## Separate sign-in and workspace pages — 2026-11-28

The UI now has two client-side pages: `/` for sign-in and `/appointments` for
appointment actions. Spring serves the same static shell for both routes;
History API navigation keeps the JWT only in its closure-local variable.

`mvn -q verify` passed all 68 tests again, including the new public page-route
assertion and the existing API access rules. Output: `target/verify-two-pages.log`.

Browser checks confirmed:

- Wrong password stays on `/`, displaying 401, code, message and correlationId.
- Successful login opens `/appointments`; the login form is hidden.
- Receptionist creates a row (201), then gets 403 on confirmation. A fresh GET
  verifies its status remains REQUESTED.
- Logout returns to `/`; its immediate request without a token displays 401.
- Coordinator signs in, sees the same selected UUID, and confirms it (200, CONFIRMED).
- Blank visit title displays 400 on the workspace page.
- Refreshing the workspace or visiting its URL directly without a token returns to `/`.
- Back/Forward navigation does not reopen the workspace after the token is cleared.
- No JWT was visible in rendered page text; no horizontal overflow was found
  in the inspected 1280px workspace. The narrow sign-in layout was also inspected.

Only the exact QA row created for this check was removed afterward, matching
its UUID, business key and title. Existing appointment rows were preserved.
The narrow-screen heading spacing was corrected during visual QA.
