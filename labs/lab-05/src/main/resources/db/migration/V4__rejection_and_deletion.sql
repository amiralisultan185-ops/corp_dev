ALTER TABLE appointment DROP CONSTRAINT appointment_status_known;
ALTER TABLE appointment ADD CONSTRAINT appointment_status_known
    CHECK (status IN ('REQUESTED', 'CONFIRMED', 'COMPLETED', 'REJECTED'));
ALTER TABLE appointment ADD COLUMN rejection_reason varchar(500);
ALTER TABLE appointment ADD COLUMN rejected_by varchar(64);
ALTER TABLE appointment ADD COLUMN deleted_at timestamptz;
