# Corporate Development Labs

One Git repository for the whole semester. The current Appointment product
continues in `labs/lab-05`; Lab 6 extends that application in place.
Earlier folders preserve the previous lab submissions.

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
- `labs/lab-05` - BCrypt login, 15-minute JWTs, CLIENT/STAFF roles,
  a persisted confirmation action, and a custom auth page at `http://localhost:8080/`.

## Verify Lab 6

Use Java 21 and Maven. PostgreSQL must contain database `css`, with the
classroom `css` user/password. The default dev connection is
`jdbc:postgresql://localhost:55432/css`; for a standard local PostgreSQL or
the CI service on port 5432, set `CSS_DEV_DB_URL=jdbc:postgresql://localhost:5432/css`.
Tests use the separate `appointment_lab5_test` schema. Existing V1–V4 migrations
remain unchanged and no table, endpoint or role is added in Lab 6.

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
Provide a `CSS_JWT_SECRET` environment variable of at least 32 UTF-8 bytes
before running this command. Its value is passed from your shell and is
never written in this README, the Dockerfile or a build argument.

```powershell
docker build -t appointment:local .
docker run --rm --name appointment-lab6 --memory 768m -p 127.0.0.1:8080:8080 `
  -e SPRING_PROFILES_ACTIVE=prod `
  -e CSS_DB_URL=jdbc:postgresql://host.docker.internal:55432/css `
  -e CSS_DB_USER=css `
  -e CSS_DB_PASSWORD=css `
  -e CSS_JWT_SECRET `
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
There is no deploy job. The Docker image stays local.

Green verify run: [Actions verify for Lab 6](https://github.com/amiralisultan185-ops/corp_dev/actions/runs/48600959001)
at commit `0ac83ca0151a9f1c1ddd4312e707f98da5ecc180`. PostgreSQL 16,
Temurin 21 and `mvn -B -ntp verify` completed successfully.

## Rating 2 freeze

See [CHANGELOG.md](CHANGELOG.md). **Rating 2 is frozen as of 2026-12-10**:
local container health is 200 and Actions verify is green. Until the defense,
only bug fixes and README/diagram/CHANGELOG corrections are allowed. No new
endpoints, tables, roles, services or deployment are part of this hand-in.
