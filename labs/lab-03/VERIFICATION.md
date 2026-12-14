# Verification — 2026-10-16

Observed locally, not inferred from source inspection.

- Database: PostgreSQL 18.3, native Windows cluster on 127.0.0.1:55432.
- Build runtime: OpenJDK 22.0.1; source and bytecode target: Java 21.
- Week 4 unit checks ran successfully before the JDBC integration suite.
- `mvn -q verify` exited with code 0 and built the executable JAR.

| Suite | Tests | Failures | Errors | Skipped |
| --- | ---: | ---: | ---: | ---: |
| AppointmentIdTest | 8 | 0 | 0 | 0 |
| AppointmentPolicyTest | 4 | 0 | 0 | 0 |
| AppointmentServiceTest | 2 | 0 | 0 | 0 |
| AppointmentJdbcTest | 12 | 0 | 0 | 0 |
| Total | 26 | 0 | 0 | 0 |

The integration suite observed both required outcomes through the Spring service:
`secondStatementRollsBack` left 0 rows, and `secondRequestKeepsTheFirst` left 1
row with its original ID and title. Tests ran without test-level transactions.

Before running the JDBC suite, psql applied `db/schema.sql` to the fresh public
schema and executed `sql/rollback-demo.sql`: first INSERT succeeded, second
INSERT failed on `appointment_business_key_unique`, explicit ROLLBACK succeeded,
and `after_rollback` was 0. A subsequent SELECT also returned 0.

Static checks found no JDBC or Spring imports in domain, no forbidden ORM,
migration, REST, security, or in-memory-database dependencies, and no
`@Transactional` annotations on tests. Build/database artifacts are ignored.

Raw local reports: `target/surefire-reports/*.txt` and `*.xml`.
Full quiet verification output: `target/verify.log`.
Compose configuration is supplied as an alternative; Docker was not used for
this verification.
