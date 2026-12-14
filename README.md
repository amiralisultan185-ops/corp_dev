# Qorgau — Legal Services Marketplace

One Git repository for the whole semester. The current Appointment product
continues in `labs/lab-05`; Lab 6 extends that application in place.
Earlier folders preserve the previous lab submissions.

## Product

We build **Qorgau**, a classroom marketplace of legal services around the
existing Appointment application. People track consultation requests. This is
one product, one Spring Boot process and one PostgreSQL database in this repository.
The public storefront is at `/`; the sign-in view is at `/#login`.

Public server: [Qorgau frontend](https://qorgau-marketplace.onrender.com/),
[API health](https://qorgau-marketplace.onrender.com/actuator/health),
[Swagger](https://qorgau-marketplace.onrender.com/swagger-ui.html).
Frontend and API share this host. Render PostgreSQL was created on 2026-12-14.
Public prod HTTP checks passed on 2026-12-14: health UP, all three role logins,
CLIENT/ADMIN confirmation 403, STAFF confirmation 200, hidden Actuator paths 404.

The 2026-12-13 prototype contains six services from four **fictional** companies,
search, category/company/format filters, price sorting, service details and
booking from a service card. Prices are demonstration values in KZT. There are
no payments, client-document uploads, real case files or company internal data.
A request is an expression of interest; a time slot is not reserved.

| Role | Workspace | Permissions |
| --- | --- | --- |
| CLIENT | `/appointments` | Request a published service; read/delete eligible own requests |
| STAFF | `/appointments` | Read the shared classroom queue; confirm or reject requests |
| ADMIN | `/admin` | Publish/hide services, view platform counters and read all requests |

Admin does not confirm requests or create requests for clients. Public
registration always grants CLIENT. The dev-only accounts are `client` /
`client-dev`, `employee` / `employee-dev`, and `admin` / `admin-dev`.
The prod profile uses separate CLIENT, STAFF and ADMIN credentials configured
through environment variables with BCrypt hashes. Public registration is available
in dev and prod and always creates a persisted CLIENT account. Provisioned
account usernames cannot be registered or replaced through the public form.
See [server setup and delivery](labs/lab-05/SERVER-RU.md).

## Core item

The core item remains **Appointment**, identified by its UUID and unique business
key. Selecting a service supplies `serviceId` to the existing create endpoint.
The server checks publication, derives the title/company from its catalog and
persists the appointment, owner and service link in one transaction. Submitted
titles cannot override catalog names. Existing API requests without `serviceId`
retain their previous behavior.

## Status table

| From | To | Allowed | Business reason |
| --- | --- | --- | --- |
| REQUESTED | CONFIRMED | yes | A manager accepts the consultation request |
| CONFIRMED | COMPLETED | yes | An accepted consultation can be completed |
| REQUESTED | COMPLETED | no | The company must accept the request first |
| COMPLETED | REQUESTED | no | Completed work must retain its final history |

The existing rejection extension also supports REQUESTED → REJECTED with a
reason. The current UI exposes confirmation and rejection; it does not expose
a completion action.

## Forbidden — why

CLIENT cannot decide a request, and STAFF cannot change catalog publication.
ADMIN manages the storefront; STAFF owns the decision on a request. Hidden
services cannot receive new bookings, including through a direct API call.
Hiding a service preserves previously created requests and their service link.
Tokens stay in JavaScript memory and disappear on logout or a page reload.

## Marketplace extension and course scope

This extension was explicitly requested **after** the 2026-12-10 Rating 2
snapshot. It adds a third role, catalog/admin endpoints, two catalog tables and
one appointment column in **Flyway V5**. V1–V4 are unchanged. It exceeds the
pasted course brief's two-role/frozen-feature scope and is not represented as
strict compliance with that brief. The old freeze below describes the earlier
snapshot; it is not the state of this extended prototype.

The application remains a modular monolith: plain Java domain records/ports,
application handlers, persistence adapters, configuration and the existing HTTP
notification client. A catalog could be extracted later; it is part of this
program today. See [the current application guide](labs/lab-05/README.md).

## Downstream

Appointment uses the **side effect after commit** path. After the existing
`POST /api/v1/appointments/{id}/confirm` commits REQUESTED → CONFIRMED, the
notification adapter attempts **one POST `/notifications`** at
`app.downstream.base-url`. Its JSON contains only `appointmentId` and `status`.
Rejection uses the same notification adapter after its transaction commits.

A timeout **completes** confirmation: the row stays **CONFIRMED** and the
portal receives **200**. Connection failures, HTTP 429/5xx and other 4xx are
caught as unavailable/rejected domain errors and logged with the correlation
id. Neither **503** nor **422** is a response of this committed notification
operation. A second confirmation returns the CONFIRMED row with **200** and
does not notify again. There is **no read to retry** and no retry around POST.

Both connect and read timeouts come from `DownstreamProperties.timeout`;
`application-dev.yaml` keeps **2s**. Only the real-socket timeout test uses
**200ms**, against a server that waits one second.

The two shipped signals are **logs** and **metrics**. Logs include
`correlationId=` without titles, personal data or tokens. The injected Boot
`RestClient.Builder` records in-process HTTP client metrics. Only health and
info are exposed: metrics, env and heapdump return **404**.

## Labs

| Lab | Topic | Check command |
|-----|-------|---------------|
| [lab-01](labs/lab-01) | Appointment statuses in Java 21 | `cd labs/lab-01 && mvn -q test` |
| [lab-02](labs/lab-02) | Join Spring Boot to the appointment product | `cd labs/lab-02 && mvn -q verify` |
| [lab-03](labs/lab-03) | Tests, PostgreSQL, JDBC, and transactions | Start PostgreSQL, then `cd labs/lab-03 && mvn -q verify` |
| [midterm](labs/midterm) | Flyway migrations and Hibernate ORM | Start PostgreSQL, then `cd labs/midterm && mvn verify` |
| [lab-04](labs/lab-04) | Appointment REST contract, profiles, and Actuator | Start PostgreSQL, then `cd labs/lab-04 && mvn -q verify` |
| [lab-05](labs/lab-05) | Appointment JWT security and custom access desk | Start PostgreSQL, then `cd labs/lab-05 && mvn -q verify` |
| Lab 6 (current product in [lab-05](labs/lab-05)) | HTTP notifications after commit, correlation id, Docker and CI | Start PostgreSQL, then `mvn -q verify` from the repo root |

## Structure

- `labs/lab-01` - first lab: one tracked appointment item, statuses,
  transition policy, and tests.
- `labs/lab-02` - second lab: Spring Boot starts the same appointment
  product, while domain rules stay plain Java.
- `labs/lab-03` - third lab: mocked notification port, hand-written SQL,
  JDBC persistence, and transaction tests against PostgreSQL.
  See its README for database setup and `DEFENSE-RU.md` for defense notes.
- `labs/lab-04` - REST create and read for the same appointment product,
  with OpenAPI documentation, environment profiles, and Actuator.
- `labs/lab-05` - current Qorgau storefront, BCrypt login, 15-minute JWTs,
  CLIENT/STAFF/ADMIN cabinets and persisted consultation requests at
  `http://localhost:8080/`.

## Verify Lab 6

Use Java 21 and Maven. PostgreSQL must contain database `css`, with the
classroom `css` user/password. The default dev connection is
`jdbc:postgresql://localhost:55432/css`; for a standard local PostgreSQL or
the CI service on port 5432, set `CSS_DEV_DB_URL=jdbc:postgresql://localhost:5432/css`.
Tests use the separate `appointment_lab5_test` schema. Existing V1–V4 migrations
remain unchanged. Lab 6 added no tables/endpoints/roles; the later Qorgau
prototype adds its catalog through V5.

```powershell
# Classroom machine: finds Java 21/Maven and starts the existing local DB.
.\labs\lab-05\tools\run.ps1 -Task verify

# With Java 21 and Maven on PATH, from the repository root:
mvn -q verify
```

The root Maven aggregator builds the current application in `labs/lab-05`.
Earlier lab folders are historical snapshots. Socket tests use JDK
`HttpServer` on `127.0.0.1`; integration tests use real PostgreSQL and prove
the row is visible to a separate connection before the notifier receives it.
Rollback does not notify. Repeating CONFIRMED does not send another POST.

`CorrelationIdFilter` runs at `HIGHEST_PRECEDENCE`, before Spring Security.
A clean `X-Correlation-Id` (up to 64 characters, no whitespace/control
characters) is reused. Missing, blank, spaced or oversized ids become one
UUID. The response, error body, MDC, outbound POST and log use the same id;
the filter clears MDC in `finally`. Advice and 401/403 handlers only read it.

## Local Docker proof

PostgreSQL runs **on the host**. Its port must be reachable from Docker
Desktop through `host.docker.internal`; `localhost` in the image is the
container. Use the existing classroom database, not a second DB in the image.
Generate local-only production credentials before running this command:
`.\labs\lab-05\tools\run.ps1 -Task prepare-prod`. The ignored `.env.render.local`
contains the JWT secret and role hashes; never commit this file.

```powershell
docker build -t appointment:local .
docker run --rm --name appointment-lab6 --memory 768m -p 127.0.0.1:8080:8080 `
  --env-file .env.render.local `
  -e SPRING_PROFILES_ACTIVE=prod `
  -e CSS_DB_URL=jdbc:postgresql://host.docker.internal:55432/css `
  -e CSS_DB_USER=css `
  -e CSS_DB_PASSWORD=css `
  -e APP_DOWNSTREAM_BASEURL=http://host.docker.internal:9090 `
  appointment:local
```

Do not set `PORT`; `${PORT:8080}` keeps local runs on 8080. For a host DB
on 5432, replace only the database port above. The image runs Java 21 JRE
and one executable jar as user `app` (UID 10001), without Maven or sources.
Flyway uses the existing `appointment_midterm` schema and applies only pending
migrations. In a second terminal, check the same running container:

```powershell
curl.exe -i http://localhost:8080/actuator/health
# 200, {"status":"UP"}; no details
curl.exe -i http://localhost:8080/actuator/env
# 404
curl.exe -i http://localhost:8080/actuator/heapdump
# 404
curl.exe -i http://localhost:8080/actuator/metrics
# 404
```

Verified locally on 2026-12-10: Docker build passed; the prod container
returned health **200** with exactly `{"status":"UP"}`, info **200**, and
env/heapdump/metrics **404**. Its actual UID is **10001**; `/app/app.jar` is
present, with no `/src` or Maven in the runtime. Port 8080 is bound only to
127.0.0.1. Wait for the application startup to finish before checking health.
The root verify passed **103 tests**; Lab 3 regression passed **26**.
See [verification evidence](outputs/lab06/VERIFICATION.md) and the
[Lab 6 checklist](labs/lab-05/LAB6-CHECKLIST.md).

## GitHub Actions

[CI workflow](.github/workflows/ci.yml) runs `mvn -B -ntp verify` on every
push and pull request, using Temurin 21 and a healthy PostgreSQL 16 service.
It uses the dev profile with `CSS_DEV_DB_URL` selecting the runner's local DB.
A second job deploys only a verified push to `main`, using the private
`RENDER_DEPLOY_HOOK` secret and `QORGAU_PUBLIC_URL` repository variable.
It checks public health and the deployed commit. Render auto-deploy stays off.
The complete chain passed on 2026-12-14 for main commit `4dd7ccd`:
[verify and deploy both green](https://github.com/amiralisultan185-ops/corp_dev/actions/runs/49270632334).
Render recorded a live deployment triggered by deploy_hook; public health and
info reported UP and the matching SHA. See [server setup](labs/lab-05/SERVER-RU.md).

Historical verify run: [Actions verify for Lab 6](https://github.com/amiralisultan185-ops/corp_dev/actions/runs/48600959001)
at commit `0ac83ca0151a9f1c1ddd4312e707f98da5ecc180`. PostgreSQL 16,
Temurin 21 and `mvn -B -ntp verify` completed successfully.

## Rating 2 freeze — historical 2026-12-10 snapshot

See [CHANGELOG.md](CHANGELOG.md). **Rating 2 is frozen as of 2026-12-10**:
local container health is 200 and Actions verify is green. Until the defense,
only bug fixes and README/diagram/CHANGELOG corrections were in scope for that
hand-in. The separately requested Qorgau extension above is a later expansion;
the earlier verification figures do not verify the new catalog.
