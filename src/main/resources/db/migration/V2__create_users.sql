CREATE TABLE users (
    user_id INTEGER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    email VARCHAR(254) NOT NULL,

    CONSTRAINT ck_users_name_not_blank
        CHECK (length(trim(name)) > 0),

    CONSTRAINT ck_users_email_not_blank
        CHECK (length(trim(email)) > 0),

    CONSTRAINT uq_users_email
        UNIQUE (email)
);