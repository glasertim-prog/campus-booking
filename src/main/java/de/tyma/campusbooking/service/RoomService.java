package de.tyma.campusbooking.service;

import de.tyma.campusbooking.dto.RoomView;
import de.tyma.campusbooking.model.Room;
import de.tyma.campusbooking.persistence.entity.RoomEntity;
import de.tyma.campusbooking.persistence.repository.RoomJpaRepository;

import java.util.ArrayList;
import java.util.List;

public class RoomService {

    private final RoomJpaRepository roomJpaRepository;

    public RoomService(RoomJpaRepository roomJpaRepository) {
        this.roomJpaRepository = roomJpaRepository;
    }

    public Room getRoomById(int RoomId) {
        RoomEntity roomEntity = roomJpaRepository.findById(RoomId).
                orElseThrow(() -> new IllegalArgumentException("Room not found"));

        return new Room(roomEntity.getRoomNr(), roomEntity.getRoom_id(), roomEntity.getCapacity());

    }

    public List<RoomView> getRooms(){
        List<RoomView> RoomViews = new ArrayList<>();

        for(RoomEntity roomEntity : roomJpaRepository.findAll()) {
            RoomViews.add(new RoomView(roomEntity.getRoomNr(), roomEntity.getRoom_id(), roomEntity.getCapacity()));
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
