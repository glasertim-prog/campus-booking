package de.tyma.campusbooking.support;

import de.tyma.campusbooking.model.Booking;
import de.tyma.campusbooking.model.BookingPeriod;
import de.tyma.campusbooking.model.BookingStatus;
import de.tyma.campusbooking.repository.BookingRepository;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class InMemoryBookingRepository implements BookingRepository {

    private final Map<Integer, Booking> bookings = new HashMap<>();
    private int nextId = 1;

    @Override
    public Booking save(Booking booking) {
        if (booking == null) {
            throw new IllegalArgumentException("Booking must not be null");
        }

        Integer id = booking.getBooking_id();

        if (id == null) {
            id = nextId++;
        } else if (!bookings.containsKey(id)) {
            throw new IllegalArgumentException("Booking not found");
        }

        Booking savedBooking = copy(booking, id);
        bookings.put(id, savedBooking);

        return copy(savedBooking, id);
    }

    @Override
    public Optional<Booking> findById(int bookingId) {
        Booking booking = bookings.get(bookingId);

        if (booking == null) {
            return Optional.empty();
        }

        return Optional.of(copy(booking, bookingId));
    }

    @Override
    public List<Booking> findByUserId(int userId) {
        List<Booking> result = new ArrayList<>();

        for (Booking booking : bookings.values()) {
            if (booking.getUser().getUser_id() == userId) {
                result.add(copy(booking, booking.getBooking_id()));
            }
        }

        return result;
    }

    @Override
    public List<Booking> findActiveByRoomId(int roomId) {
        List<Booking> result = new ArrayList<>();

        for (Booking booking : bookings.values()) {
            if (booking.getRoom().getRoom_id() == roomId
                    && booking.getStatus() == BookingStatus.ACTIVE) {
                result.add(copy(booking, booking.getBooking_id()));
            }
        }

        return result;
    }

    private Booking copy(Booking booking, Integer id) {
        return new Booking(
                id,
                booking.getUser(),
                booking.getRoom(),
                new BookingPeriod(
                        booking.getBookingperiod().getStartTime(),
                        booking.getBookingperiod().getEndTime()
                ),
                booking.getStatus()
        );
    }
}