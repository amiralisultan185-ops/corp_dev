## 2026-12-14 — Server readiness

- Enabled public CLIENT registration in prod and database-backed login for new
  accounts. BCrypt hashes persist in the existing registered_account table;
  provisioned usernames cannot be replaced and requested elevated roles are ignored.
  Verified registration, repeat login, booking, duplicate/reserved usernames and
  invalid credentials in the full 127-test Maven suite.
- Added environment-provisioned BCrypt production accounts for CLIENT, STAFF
  and ADMIN; missing or invalid hashes stop startup. Classroom accounts remain
  dev-only. Fixed repeated production logins.
- Hidden Actuator endpoints now return 404 for anonymous and signed-in callers.
- Added a secret-generation helper and a CI-gated Render deployment job for main.
  Configured the private hook and public URL; verify and deploy passed on main
  revision 4dd7ccd (Actions run 49270632334), confirmed live by Render and public info.
- Verified 124 tests with no failures or errors against an isolated PostgreSQL database.
- Deployed one free Docker service and PostgreSQL 16 to Render. Public frontend,
  health UP, production logins, role boundaries and hidden Actuator 404s verified
  on revision b026beb at https://qorgau-marketplace.onrender.com.

## 2026-12-13 — Qorgau marketplace prototype

- Added a public legal-services storefront with six services, four fictional
  companies, search, category/company/format filters, sorting and detail cards.
- Connected service selection to the existing persisted consultation requests.
  Server-owned catalog names replace submitted titles for catalog bookings.
- Added an explicit ADMIN role and a separate cabinet with platform counters
  and persisted service publication controls. STAFF handles request decisions;
  CLIENT creates and follows their own requests.
- Added Flyway V5 for the fictional catalog and the appointment/service link;
  earlier migrations are unchanged. Hidden services reject new bookings and
  preserve existing requests.
- Verified with 112 passing Maven tests, including 9 new marketplace checks,
  plus browser checks of booking, role boundaries, publication and narrow layouts.
- This user-requested expansion follows the earlier Rating 2 freeze and exceeds
  the original two-role/no-new-features course scope. No real company/client
  data, document uploads, payments or production identity store were added.

## Rating 2 — historical 2026-12-10 snapshot
- REST: appointment POST and GET, 201, 400, 404, 409
- Security: BCrypt login, CLIENT and STAFF, JWT, 401 and 403
- Config: dev and prod, health and info, required production secrets
- Integration: one notification POST after commit, timeout and status mapping, correlation id and safe logs
- Verification: 103 current-product tests and 26 unchanged Lab 3 regression tests passed locally
- Delivery: Dockerfile, green Actions verify, local prod container health 200; env/metrics/heapdump 404
- Frozen: bug fixes only until the defense
