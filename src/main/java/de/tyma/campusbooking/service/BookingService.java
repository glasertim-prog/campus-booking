package de.tyma.campusbooking.service;


import de.tyma.campusbooking.dto.BookingView;
import de.tyma.campusbooking.exception.BookingConflictException;
import de.tyma.campusbooking.model.*;
import de.tyma.campusbooking.repository.BookingRepository;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class BookingService {

    private final BookingRepository bookingRepository;
    private final Clock clock;

    public BookingService(Clock clock, BookingRepository bookingRepository) {
        if(clock == null) {
            throw new IllegalArgumentException("Clock must not be null");
        }
        if(bookingRepository == null) {
            throw new IllegalArgumentException("BookingRepository must not be null");
        }
        this.clock = clock;
        this.bookingRepository = bookingRepository;
    }

    public BookingView createBooking(User user, Room room, BookingPeriod period) {
        Booking booking = new Booking(user, room, period);
        if(checkStartInPast(booking)) {
            throw new IllegalArgumentException("Booking must not start in the past");
        }
        if(checkBookingOverlap(booking)) {
            throw new BookingConflictException("Der Raum wurde inzwischen für diesen Zeitraum gebucht.");
        }

        Booking savedBooking = bookingRepository.save(booking);
        return toView(savedBooking);
    }

    public void cancelBooking(int Booking_id, User user) {
        if(user == null) {
            throw new IllegalArgumentException("User must not be null");
        }

        Booking booking = bookingRepository.findById(Booking_id)
                .orElseThrow(() -> new IllegalArgumentException("booking not found"));

        if(booking.getUser().getUser_id() != user.getUser_id()) {
            throw new IllegalArgumentException("Booking does not belong to this User");
                }

        LocalDateTime now = LocalDateTime.now(clock);

        if(!now.isBefore(booking.getBookingperiod().getEndTime())) {
            throw new IllegalStateException("Booking has already ended");
                }
        booking.cancel();
        bookingRepository.save(booking);
    }



    public List<BookingView> getBookingsForUser(User user) {
        if(user == null) {
            throw new IllegalArgumentException("User must not be null");
        }

        List<BookingView> UserBookingsView = new ArrayList<>();
        List<Booking> userBookings = bookingRepository.findByUserId(user.getUser_id());
        for(Booking ExistingBooking : userBookings) {
                UserBookingsView.add(toView(ExistingBooking));
        }

        return UserBookingsView;
    }

    private boolean checkBookingOverlap(Booking booking) {
        if(booking == null) {
            throw new IllegalArgumentException("Booking must not be null");
        }

        List<Booking> activeBookings = bookingRepository.findActiveByRoomId(booking.getRoom().getRoom_id());

        for(Booking existingBooking : activeBookings) {
            if(existingBooking.getBookingperiod().overlaps(booking.getBookingperiod())) {
                return true;
            }
        }
        return false;
    }

    private boolean checkStartInPast(Booking booking) {
        if(booking == null) {
            throw new IllegalArgumentException("Booking must not be null");
        }
        LocalDateTime now = LocalDateTime.now(clock);
        return (booking.getBookingperiod().getStartTime().isBefore(now));

    }

    private BookingView toView(Booking booking) {
        return new BookingView(booking.getBooking_id(),
                booking.getUser().getUser_id(),
                booking.getRoom().getRoom_id(),
                booking.getBookingperiod().getStartTime(),
                booking.getBookingperiod().getEndTime(),
                booking.getStatus());
    }


}
