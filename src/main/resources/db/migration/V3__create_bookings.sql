CREATE EXTENSION IF NOT EXISTS btree_gist;

CREATE TABLE bookings (
    booking_id INTEGER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id INTEGER NOT NULL,
    room_id INTEGER NOT NULL,
    start_time TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    end_time TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',

    CONSTRAINT fk_bookings_user
        FOREIGN KEY (user_id) REFERENCES users(user_id),

    CONSTRAINT fk_bookings_room
        FOREIGN KEY (room_id) REFERENCES rooms(room_id),

    CONSTRAINT ck_bookings_positive_duration
        CHECK (end_time > start_time),

    CONSTRAINT ck_bookings_max_duration
        CHECK (end_time - start_time <= INTERVAL '6 hours'),

    CONSTRAINT ck_bookings_status
        CHECK (status IN ('ACTIVE', 'CANCELLED')),

    CONSTRAINT ex_bookings_no_overlap
        EXCLUDE USING gist (
            room_id WITH =,
            tsrange(start_time, end_time, '[)') WITH &&
        )
        WHERE (status = 'ACTIVE')
);

CREATE INDEX idx_bookings_user_id ON bookings(user_id);