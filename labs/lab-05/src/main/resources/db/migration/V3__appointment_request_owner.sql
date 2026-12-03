CREATE TABLE appointment_request_owner (
    appointment_id uuid PRIMARY KEY REFERENCES appointment(id) ON DELETE CASCADE,
    client_username varchar(64) NOT NULL
);
CREATE INDEX appointment_request_owner_client_idx ON appointment_request_owner(client_username);
