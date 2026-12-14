# Lab 6 verification — Appointment

Date: 2026-12-10. Product source remains `labs/lab-05`; the root POM
aggregates that application. No new endpoint, migration, table or role.

## Maven and PostgreSQL

- Root `mvn -q verify`: exit 0, **103 tests, 0 failures, 0 errors, 0 skipped**.
- Lab 3 `mvn -q -f labs/lab-03/pom.xml verify`: exit 0; fresh reports show
  **26 tests, 0 failures, 0 errors, 0 skipped** (8 + 4 + 2 + 12).
- Java: JBR 21.0.5. Host PostgreSQL: 18.3, port 55432, database `css`.
- Tests keep `appointment_lab5_test` and `appointment_lab3_test` separate
  from the classroom product's `appointment_midterm` schema.
- The HTTP adapter's 10 tests use real JDK HttpServer sockets without Spring
  or PostgreSQL. A one-second response exceeds the test-only 200ms timeout.
  Dev configuration remains 2s. Fast 400/401/404/409 and 429/500/503/504
  each produce the matching domain error and exactly one request.
- Integration tests read CONFIRMED through a separate server-thread database
  connection before answering the outbound POST. Timeout, 400, 429 and 503
  preserve HTTP 200 and CONFIRMED. Reconfirmation sends no second POST.
  A rolled-back transaction sends no notification.
- Correlation tests cover clean, missing, empty, whitespace and 65-character
  headers, the 400/401/403 bodies, success responses, outbound headers,
  safe notification logs and MDC cleanup. An HTTP client metric is recorded.
- Exposed health/info succeed; metrics/env/heapdump return 404.

## Docker

`docker build -t appointment:local .`: **exit 0**. The Dockerfile uses a
BuildKit Maven cache; the runtime contains only the Java 21 JRE and executable
jar. Image ID:
`sha256:3a2bab63cee681757e0a49dcece15f0b412aaa62a7d250375f5c8811c4e952a4`.

The same running container, `appointment-lab6`, uses **prod** and PostgreSQL
on the host through `host.docker.internal:55432/css`. No DB was added to the
image. Flyway validated the existing `appointment_midterm` migrations at V4;
no migration was necessary. A temporary JWT secret was generated only in the
launching process's memory and passed as a runtime environment variable.

| Request on localhost:8080 | Actual HTTP | Body |
| --- | --- | --- |
| `/actuator/health` | 200 | `{"status":"UP"}` |
| `/actuator/info` | 200 | `{"app":{"name":"Appointment"}}` |
| `/actuator/env` | 404 | `NOT_FOUND` ApiError |
| `/actuator/heapdump` | 404 | `NOT_FOUND` ApiError |
| `/actuator/metrics` | 404 | `NOT_FOUND` ApiError |

All responses echoed `X-Correlation-Id: apt-container-proof`; the three
error bodies used that same id. Health exposed no additional details.
`docker exec appointment-lab6 id -u` returned **10001**. The runtime check
confirmed `/app/app.jar`, no `/src` and no Maven. The container is bound to
**127.0.0.1:8080** and limited to 768 MiB. It remains running for local review.
The initial startup probe ended before this laptop completed startup; the
completed checks above all passed against the same container afterward.

## GitHub Actions and freeze

The workflow uses PostgreSQL 16, Temurin 21 and `mvn -B -ntp verify` on
push/PR. There is no deploy job.

[GitHub Actions verify](https://github.com/amiralisultan185-ops/corp_dev/actions/runs/48600959001)
completed with **success** for commit
`0ac83ca0151a9f1c1ddd4312e707f98da5ecc180` on 2026-12-10. The service
initialization, checkout, Java setup, `mvn -B -ntp verify` and cleanup steps
all succeeded.

Local container health and Actions verification have passed. **Rating 2 is
frozen on 2026-12-10: bug fixes only until the defense.** The final freeze
commit updates documentation; application code, migrations, endpoints and
roles stay at the verified Lab 6 implementation.
