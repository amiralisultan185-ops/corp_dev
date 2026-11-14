# Lab 4 pull request

**Title** `<STORY-ID(S)> Add the Appointment REST API and Spring Boot profiles`

Lab 4 adds appointment registration and lookup by UUID to the existing
semester repository. Flyway still manages the existing appointment schema.
The REST controller delegates writes and reads to the service.

- [ ] Story IDs in the title
- [x] Same product as Labs 1–3
- [x] `POST /api/v1/appointments` and `GET /api/v1/appointments/{id}`. The path id is a UUID.
- [x] `201` with `Location`, `400 VALIDATION` with the field name, `404 NOT_FOUND`, and `409 DUPLICATE`
- [x] On a running app, the second POST of the same business key returns `409`. PostgreSQL contains exactly one row for that key with the original UUID and title.
- [x] Error JSON contains `code`, `message`, and `correlationId`. Stack traces stay in server logs.
- [x] The response uses a web record. The domain has zero Spring and `jakarta.validation` imports.
- [x] Swagger UI and `/v3/api-docs` load. OpenAPI documents `201`, `400`, and `409` for POST and `200` and `404` for GET.
- [x] `@WebMvcTest` covers `201`, `400`, `404`, `409`, and the correlation header.
- [x] Datasource and `app.downstream` settings come from YAML. The dev profile test verifies the downstream URI and timeout.
- [x] The `dev` profile uses localhost with the classroom `css` credentials. `prod` reads its database settings from environment variables.
- [x] `GET /actuator/health` returns `200 UP`. `env`, `beans`, `heapdump`, and `shutdown` return `404`.
- [x] Maven verify passes against PostgreSQL 18.3 on Java 21. Lab 4 passed 42 tests and Lab 3 passed 26.
- [x] Lab 4 uses neither Spring Security nor a Dockerfile. Maven output under `target/` is Git-ignored.
