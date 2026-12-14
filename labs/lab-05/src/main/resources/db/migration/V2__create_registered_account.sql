CREATE TABLE registered_account (
    username varchar(64) PRIMARY KEY,
    password_hash varchar(100) NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now()
);
