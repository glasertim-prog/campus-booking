package de.tyma.campusbooking.repository;

import de.tyma.campusbooking.model.Booking;

import java.util.List;
import java.util.Optional;

public interface BookingRepository {

    Booking save(Booking booking);

    Optional<Booking> findById(int bookingId);

    List<Booking> findByUserId(int userId);

    List<Booking> findActiveByRoomId(int roomId);
}
