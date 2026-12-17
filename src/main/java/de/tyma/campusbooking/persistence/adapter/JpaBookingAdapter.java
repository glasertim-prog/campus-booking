package de.tyma.campusbooking.persistence.adapter;

import de.tyma.campusbooking.exception.BookingConflictException;
import de.tyma.campusbooking.model.*;
import de.tyma.campusbooking.persistence.entity.BookingEntity;
import de.tyma.campusbooking.persistence.entity.RoomEntity;
import de.tyma.campusbooking.persistence.entity.UserEntity;
import de.tyma.campusbooking.persistence.repository.BookingJpaRepository;
import de.tyma.campusbooking.persistence.repository.RoomJpaRepository;
import de.tyma.campusbooking.persistence.repository.UserJpaRepository;
import de.tyma.campusbooking.repository.BookingRepository;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;


@Repository
public class JpaBookingAdapter implements BookingRepository {

    private final UserJpaRepository userJpaRepository;
    private final RoomJpaRepository roomJpaRepository;
    private final BookingJpaRepository bookingJpaRepository;

    public JpaBookingAdapter(UserJpaRepository userJpaRepository, RoomJpaRepository roomJpaRepository, BookingJpaRepository bookingJpaRepository) {
        this.userJpaRepository = userJpaRepository;
        this.roomJpaRepository = roomJpaRepository;
        this.bookingJpaRepository = bookingJpaRepository;
    }

    @Override
    @Transactional
    public Booking save(Booking booking) {

        if(booking == null) {
            throw new IllegalArgumentException("booking must not be null");
        }

        BookingEntity bookingEntity;
        //New Booking Case
        if(booking.getBooking_id() == null) {
            UserEntity userEntity = userJpaRepository
                    .findById(booking.getUser().getUser_id())
                    .orElseThrow(() ->
                            new IllegalArgumentException("User not found"));

            RoomEntity roomEntity = roomJpaRepository
                    .findById(booking.getRoom().getRoom_id())
                    .orElseThrow(() ->
                            new IllegalArgumentException("Room not found"));
            
            bookingEntity = new BookingEntity(
                    userEntity,
                    roomEntity,
                    booking.getBookingperiod().getStartTime(),
                    booking.getBookingperiod().getEndTime());
            //Already existing Booking that needs status update Active --> Canceled
        } else {
            bookingEntity = bookingJpaRepository
                    .findById(booking.getBooking_id())
                    .orElseThrow(() -> new IllegalArgumentException("booking not found"));
        }

        if (bookingEntity.getStatus() == BookingStatus.CANCELLED
                && booking.getStatus() == BookingStatus.ACTIVE) {
            throw new IllegalStateException("Cancelled bookings cannot be reactivated");
        }

        if (bookingEntity.getStatus() == BookingStatus.ACTIVE
                && booking.getStatus() == BookingStatus.CANCELLED) {
            bookingEntity.cancel();
        }

        try {
            BookingEntity savedEntity =
                    bookingJpaRepository.saveAndFlush(bookingEntity);

            return toModel(savedEntity);

        } catch (DataIntegrityViolationException exception) {
            if (isBookingOverlap(exception)) {
                throw new BookingConflictException(
                        "Der Raum wurde inzwischen für diesen Zeitraum gebucht.",
                        exception
                );
            }

            throw exception;
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Booking> findById(int bookingId) {
        return bookingJpaRepository.findById(bookingId).map(this::toModel);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Booking> findByUserId(int userId) {
        List<Booking> bookings = new ArrayList<>();

        for(BookingEntity bookingEntity : bookingJpaRepository.findByUserId(userId)) {
            bookings.add(toModel(bookingEntity));
        }

        return bookings;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Booking> findActiveByRoomId(int roomId) {
        List<Booking> bookings = new ArrayList<>();

        for(BookingEntity bookingEntity : bookingJpaRepository.findByRoomIdAndStatus(roomId, BookingStatus.ACTIVE)) {
            bookings.add(toModel(bookingEntity));
        }
        return bookings;
    }

    private Booking toModel(BookingEntity bookingEntity) {
        return new Booking(bookingEntity.getBooking_id(),
                toModel(bookingEntity.getUser()),
                toModel(bookingEntity.getRoom()),
                new BookingPeriod(bookingEntity.getStartTime(), bookingEntity.getEndTime()),
                bookingEntity.getStatus());
    }

    private User toModel(UserEntity entity) {
        return new User(
                entity.getName(),
                entity.getEmail(),
                entity.getUser_id()
        );
    }

    private Room toModel(RoomEntity entity) {
        return new Room(
                entity.getRoomNr(),
                entity.getRoom_id(),
                entity.getCapacity()
        );
    }

    private boolean isBookingOverlap(Throwable exception) {
        for (Throwable cause = exception;
             cause != null;
             cause = cause.getCause()) {

            if (cause instanceof SQLException sqlException
                    && "23P01".equals(sqlException.getSQLState())) {
                return true;
            }
        }

        return false;
    }
}
