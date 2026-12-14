# CSS-3008 Lab 4 — Appointment REST API

Lab 4 adds HTTP to the Appointment product from Labs 1–3 and the midterm.
It uses Java 21, Spring Boot 3.4.13, and springdoc 2.8.17. The same
`appointment_midterm.appointment` table, Flyway V1, UUIDs, business keys,
and status tokens carry forward.

## Run with the dev profile

Use JDK 21 and Maven. From the repository root, run the existing PostgreSQL
helper for the classroom database on port 55432, then build and start Lab 4.

```powershell
.\labs\midterm\tools\start-local-postgres.ps1
Set-Location .\labs\lab-04
mvn -q verify
java -jar target/appointment-lab-04-1.0-SNAPSHOT.jar
```

In IntelliJ IDEA, import this directory's `pom.xml`, select JDK 21,
run **Maven → Lifecycle → verify**, and start
`kz.study.appointment.config.Application`.

`dev` is the default profile. Its database is `css` with the classroom
credentials `css` / `css`. If that database uses port 5432 on your machine,
set `CSS_DEV_DB_URL=jdbc:postgresql://localhost:5432/css` before building
or starting the app. The downstream base URL is `http://localhost:9090`
with a timeout of `2s`. The notification adapter logs locally.

With `SPRING_PROFILES_ACTIVE=prod`, set `CSS_DB_URL`, `CSS_DB_USER`,
and `CSS_DB_PASSWORD` in the environment. The downstream settings can
also be overridden with `CSS_DOWNSTREAM_BASE_URL` and
`CSS_DOWNSTREAM_TIMEOUT`.

## Demonstrate the contract

Open [Swagger UI](http://localhost:8080/swagger-ui.html) and
[the OpenAPI document](http://localhost:8080/v3/api-docs).
Use a fresh business key for each run of this PowerShell example.

```powershell
$api = 'http://localhost:8080/api/v1/appointments'
$key = 'APT-L4-' + [guid]::NewGuid().ToString('N')
$key
$body = @{ businessKey = $key; title = 'First visit' } | ConvertTo-Json -Compress
$created = Invoke-WebRequest -Method Post -Uri $api -ContentType 'application/json' -Body $body
$created.StatusCode
$created.Headers.Location
$appointment = $created.Content | ConvertFrom-Json
Invoke-RestMethod "$api/$($appointment.id)"
Invoke-WebRequest -Method Post -Uri $api -ContentType 'application/json' -Body $body -SkipHttpErrorCheck
```

The example uses PowerShell 7. The first POST returns `201`, a `Location` path for the UUID, and
`id`, `businessKey`, `status` (`REQUESTED`), and `title`.
GET returns `200` and the same fields. The second POST returns
`409 DUPLICATE`. Substitute the printed value of `$key` in this query
to verify that the first row remains.

```sql
SELECT count(*) FROM appointment_midterm.appointment
WHERE business_key = 'APT-L4-...';
```

| Case | Result |
| --- | --- |
| Blank business key or title, or a title longer than 120 characters | `400 VALIDATION` with the field name |
| Invalid UUID or malformed JSON | `400 VALIDATION` |
| Valid UUID absent from the table | `404 NOT_FOUND` |
| Existing business key | `409 DUPLICATE` |
| Request body sent as `text/plain` | `415 UNSUPPORTED` |
| Unexpected application exception | `500 INTERNAL` |

Errors contain `code`, `message`, and `correlationId`. Send
`X-Correlation-Id` to match an error to your request.
`GET /actuator/health` returns `200` with `{"status":"UP"}` when the
database is reachable. `GET /actuator/info` reports `Appointment`.
Requests for `env`, `beans`, `heapdump`, and `shutdown` return `404`.

## Verify

- `AppointmentControllerTest` runs with `@WebMvcTest` and a mocked service.
- `DevProfileTest` reads the downstream URI and duration from the dev profile.
- `AppointmentHibernateTest` uses the separate `appointment_lab4_test`
  schema. It verifies the existing transaction behavior and reads the
  preserved first row by UUID after a duplicate.

Maven writes test results to `target/surefire-reports`.
The [PR checklist](PR-CHECKLIST.md) includes the observed verification
results. Replace the title placeholder with your team's story IDs.
