-- Use only the Lab 3 database, with the table from schema.sql already applied.
-- The first count must be 0; otherwise choose another unused demo key.
SELECT count(*) AS before_demo FROM appointment WHERE business_key = 'APT-ROLLBACK-DEMO';
BEGIN;
INSERT INTO appointment (id, business_key, status, title)
VALUES ('11111111-1111-1111-1111-111111111111',
        'APT-ROLLBACK-DEMO', 'REQUESTED', 'First appointment');
INSERT INTO appointment (id, business_key, status, title)
VALUES ('22222222-2222-2222-2222-222222222222',
        'APT-ROLLBACK-DEMO', 'REQUESTED', 'Duplicate appointment');
-- Expected error: duplicate key. Continue to the explicit ROLLBACK.
ROLLBACK;
SELECT count(*) AS after_rollback FROM appointment WHERE business_key = 'APT-ROLLBACK-DEMO';
