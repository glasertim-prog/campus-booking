package de.tyma.campusbooking.persistence.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "rooms")
public class RoomEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "room_id")
    private Integer Room_id;

    @Column(name = "room_number", nullable = false, length = 50)
    private String RoomNr;

    @Column(name = "capacity", nullable = false)
    private int Capacity;

    protected RoomEntity() {

    }

    public RoomEntity(String RoomNr, int Capacity) {
        this.RoomNr = RoomNr;
        this.Capacity = Capacity;
    }

    public Integer getRoom_id() {
        return Room_id;
    }

    public String getRoomNr() {
        return RoomNr;
    }

    public int getCapacity() {
        return Capacity;

    }
}