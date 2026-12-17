CREATE TABLE rooms (
    room_id INTEGER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    room_number VARCHAR(50) NOT NULL,
    capacity INTEGER NOT NULL,

    CONSTRAINT uq_rooms_room_number UNIQUE (room_number),
    CONSTRAINT ck_rooms_room_number_not_blank
        CHECK (length(trim(room_number)) > 0),
    CONSTRAINT ck_rooms_capacity_positive
        CHECK (capacity > 0)
);