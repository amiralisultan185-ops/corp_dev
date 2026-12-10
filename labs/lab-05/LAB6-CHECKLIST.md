# CSS-3008 Lab 6 hand-in checklist

Suggested PR title: `<ACTUAL-STORY-ID> — Appointment notifications, Docker and CI (Lab 6)`.
Use the team's real Story ID. `MD-3` belongs to the existing Lab 2 branch;
it is not evidence of a Lab 6 story. The previous Lab 5 checklist describes
that earlier submission; this checklist covers the current application.

- [ ] Actual Story IDs in the PR title
- [x] Same Appointment product, businessKey, CLIENT/STAFF and existing statuses
- [x] README Downstream section: one `/notifications` POST after commit; timeout completes confirmation, 200/CONFIRMED
- [x] RestClient from injected Boot builder and DownstreamProperties; both timeouts use that Duration, dev is still 2s
- [x] Domain unavailable/rejected exceptions contain no Spring imports; 429/5xx/network vs other 4xx are distinct
- [x] One-second real socket timeout test with 200ms; fast 503 and 400 tests count one POST
- [x] Commit precedes notification; both domain errors keep success; repeated confirmation does not notify
- [x] Correlation filter runs before Security; response/advice/401/403/outbound/log reuse the same MDC id
- [x] Correlation log pattern; notification line contains no title, name, password or bearer token
- [x] Actuator exposes only health/info; tests expect metrics/env/heapdump 404
- [x] Root Dockerfile: multi-stage build, JRE/one jar, user app, no secret; dockerignore excludes target/.env
- [x] Port is `${PORT:8080}` and README has a prod Docker command using host.docker.internal
- [x] Actions: PostgreSQL 16, Temurin 21, `mvn -B -ntp verify`, push and PR, no deploy job
- [x] Local root `mvn -q verify` passes (103 tests); Lab 3 regression counts remain unchanged (26)
- [x] Docker build passes; same running prod container gives health 200 and env/metrics/heapdump 404; actual UID 10001
- [x] README links a completed green Actions verify run: https://github.com/amiralisultan185-ops/corp_dev/actions/runs/48600959001
- [x] CHANGELOG lists Rating 2 and ends with the freeze line
- [x] No new endpoint, table, role or service in Lab 6; target excluded from Git
