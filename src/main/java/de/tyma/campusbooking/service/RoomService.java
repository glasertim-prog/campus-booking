package de.tyma.campusbooking.service;

import de.tyma.campusbooking.dto.RoomView;
import de.tyma.campusbooking.model.Room;

import java.util.ArrayList;
import java.util.List;

public class RoomService {

    private final List<Room> Rooms = List.of(
            new Room("B-501", 1, 25),
            new Room("A-200", 2, 30));

    public Room getRoomById(int RoomId) {

        for(Room room : Rooms) {
            if(room.getRoom_id() == RoomId) {
                return room;
            }
        }
        throw new IllegalArgumentException("Room not found");
    }

    public List<RoomView> getRooms(){
        List<RoomView> RoomViews = new ArrayList<>();
        for(Room room : Rooms) {
            RoomViews.add(toView(room));
        }
        return RoomViews;
    }

    public RoomView getRoomViewById(int RoomId) {
        return toView(getRoomById(RoomId));
    }

    private RoomView toView(Room room) {
        return new RoomView(
                room.getRoomNr(),
                room.getRoom_id(),
                room.getCapacity()
        );
    }
}
