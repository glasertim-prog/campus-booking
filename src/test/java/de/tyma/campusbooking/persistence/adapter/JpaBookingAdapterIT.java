package de.tyma.campusbooking.persistence.adapter;

import de.tyma.campusbooking.exception.BookingConflictException;
import de.tyma.campusbooking.model.Booking;
import de.tyma.campusbooking.model.BookingPeriod;
import de.tyma.campusbooking.model.BookingStatus;
import de.tyma.campusbooking.model.Room;
import de.tyma.campusbooking.model.User;
import de.tyma.campusbooking.persistence.entity.RoomEntity;
import de.tyma.campusbooking.persistence.entity.UserEntity;
import de.tyma.campusbooking.persistence.repository.BookingJpaRepository;
import de.tyma.campusbooking.persistence.repository.RoomJpaRepository;
import de.tyma.campusbooking.persistence.repository.UserJpaRepository;
import de.tyma.campusbooking.repository.BookingRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.InvalidDataAccessApiUsageException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class JpaBookingAdapterIT {

    private static final LocalDateTime START =
            LocalDateTime.of(2026, 12, 10, 10, 0);

    @Autowired
    private BookingRepository bookingRepository;

    @Autowired
    private BookingJpaRepository bookingJpaRepository;

    @Autowired
    private UserJpaRepository userJpaRepository;

    @Autowired
    private RoomJpaRepository roomJpaRepository;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private User user;
    private User otherUser;
    private Room room;
    private Room otherRoom;

    @BeforeEach
    void setUp() {
        // Prüfen, bevor Testdaten angelegt werden.
        assertEquals(
                "campus_booking_test",
                jdbcTemplate.queryForObject(
                        "SELECT current_database()",
                        String.class
                ),
                "Integrationstests müssen die Testdatenbank verwenden"
        );

        String suffix = UUID.randomUUID().toString();

        user = createUser("Tyma", "tyma-" + suffix + "@example.com");
        otherUser = createUser("Alex", "alex-" + suffix + "@example.com");

        room = createRoom("B-" + suffix, 25);
        otherRoom = createRoom("A-" + suffix, 30);

        flushAndClear();
    }

    @Test
    void savesBookingAndLoadsAllFields() {
        Booking original = newBooking(user, room, 0, 2);

        assertNull(original.getBooking_id());

        Booking saved = bookingRepository.save(original);

        assertNotNull(saved.getBooking_id());
        assertNull(original.getBooking_id());

        flushAndClear();

        Booking loaded = bookingRepository
                .findById(saved.getBooking_id())
                .orElseThrow();

        assertAll(
                () -> assertEquals(
                        saved.getBooking_id(),
                        loaded.getBooking_id()
                ),
                () -> assertEquals(
                        user.getUser_id(),
                        loaded.getUser().getUser_id()
                ),
                () -> assertEquals(
                        user.getName(),
                        loaded.getUser().getName()
                ),
                () -> assertEquals(
                        user.getEmail(),
                        loaded.getUser().getEmail()
                ),
                () -> assertEquals(
                        room.getRoom_id(),
                        loaded.getRoom().getRoom_id()
                ),
                () -> assertEquals(
                        room.getRoomNr(),
                        loaded.getRoom().getRoomNr()
                ),
                () -> assertEquals(
                        room.getCapacity(),
                        loaded.getRoom().getCapacity()
                ),
                () -> assertEquals(
                        START,
                        loaded.getBookingperiod().getStartTime()
                ),
                () -> assertEquals(
                        START.plusHours(2),
                        loaded.getBookingperiod().getEndTime()
                ),
                () -> assertEquals(
                        BookingStatus.ACTIVE,
                        loaded.getStatus()
                )
        );
    }

    @Test
    void assignsDifferentIdsToNewBookings() {
        Booking first = saveBooking(user, room, 0, 2);
        Booking second = saveBooking(user, room, 2, 4);

        assertNotNull(first.getBooking_id());
        assertNotNull(second.getBooking_id());
        assertNotEquals(first.getBooking_id(), second.getBooking_id());
    }

    @Test
    void returnsEmptyOptionalForUnknownBooking() {
        assertTrue(bookingRepository.findById(-1).isEmpty());
    }

    @Test
    void rejectsNullBooking() {
        assertThrows(
                InvalidDataAccessApiUsageException.class,
                () -> bookingRepository.save(null)
        );
    }

    @Test
    void rejectsUnknownUser() {
        User unknownUser = new User(
                "Unknown",
                "unknown@example.com",
                -1
        );

        Booking booking = newBooking(unknownUser, room, 0, 2);

        assertThrows(
                InvalidDataAccessApiUsageException.class,
                () -> bookingRepository.save(booking)
        );
    }

    @Test
    void rejectsUnknownRoom() {
        Room unknownRoom = new Room("UNKNOWN", -1, 10);
        Booking booking = newBooking(user, unknownRoom, 0, 2);

        assertThrows(
                InvalidDataAccessApiUsageException.class,
                () -> bookingRepository.save(booking)
        );
    }

    @Test
    void rejectsUpdateOfUnknownBooking() {
        Booking booking = new Booking(
                -1,
                user,
                room,
                period(0, 2),
                BookingStatus.ACTIVE
        );

        assertThrows(
                InvalidDataAccessApiUsageException.class,
                () -> bookingRepository.save(booking)
        );
    }

    @Test
    void updatesCancellationWithoutCreatingAnotherBooking() {
        Booking saved = saveBooking(user, room, 0, 2);
        long countBefore = bookingJpaRepository.count();

        saved.cancel();
        Booking updated = bookingRepository.save(saved);

        flushAndClear();

        Booking loaded = bookingRepository
                .findById(saved.getBooking_id())
                .orElseThrow();

        assertEquals(saved.getBooking_id(), updated.getBooking_id());
        assertEquals(BookingStatus.CANCELLED, loaded.getStatus());
        assertEquals(countBefore, bookingJpaRepository.count());

        assertEquals(user.getUser_id(), loaded.getUser().getUser_id());
        assertEquals(room.getRoom_id(), loaded.getRoom().getRoom_id());
        assertEquals(START, loaded.getBookingperiod().getStartTime());
        assertEquals(
                START.plusHours(2),
                loaded.getBookingperiod().getEndTime()
        );
    }

    @Test
    void savesCancelledBookingAgainWithoutError() {
        Booking saved = saveBooking(user, room, 0, 2);
        cancelAndSave(saved);

        Booking cancelled = bookingRepository
                .findById(saved.getBooking_id())
                .orElseThrow();

        long countBefore = bookingJpaRepository.count();

        bookingRepository.save(cancelled);
        flushAndClear();

        Booking loaded = bookingRepository
                .findById(saved.getBooking_id())
                .orElseThrow();

        assertEquals(BookingStatus.CANCELLED, loaded.getStatus());
        assertEquals(countBefore, bookingJpaRepository.count());
    }

    @Test
    void rejectsReactivationOfCancelledBooking() {
        Booking saved = saveBooking(user, room, 0, 2);
        cancelAndSave(saved);

        Booking reactivated = new Booking(
                saved.getBooking_id(),
                user,
                room,
                period(0, 2),
                BookingStatus.ACTIVE
        );

        assertThrows(
                InvalidDataAccessApiUsageException.class,
                () -> bookingRepository.save(reactivated)
        );
    }

    @Test
    void changingModelDoesNotPersistWithoutSave() {
        Booking saved = saveBooking(user, room, 0, 2);

        Booking loaded = bookingRepository
                .findById(saved.getBooking_id())
                .orElseThrow();

        loaded.cancel();
        flushAndClear();

        Booking loadedAgain = bookingRepository
                .findById(saved.getBooking_id())
                .orElseThrow();

        assertEquals(BookingStatus.CANCELLED, loaded.getStatus());
        assertEquals(BookingStatus.ACTIVE, loadedAgain.getStatus());
    }

    @Test
    void findsOnlyBookingsOfRequestedUserIncludingCancelledBookings() {
        Booking active = saveBooking(user, room, 0, 2);
        Booking cancelled = saveBooking(user, room, 2, 4);
        cancelAndSave(cancelled);

        saveBooking(otherUser, otherRoom, 0, 2);

        List<Booking> result = bookingRepository
                .findByUserId(user.getUser_id());

        assertEquals(2, result.size());
        assertEquals(
                Set.of(active.getBooking_id(), cancelled.getBooking_id()),
                idsOf(result)
        );

        assertTrue(result.stream().anyMatch(
                booking -> booking.getBooking_id()
                        .equals(cancelled.getBooking_id())
                        && booking.getStatus() == BookingStatus.CANCELLED
        ));
    }

    @Test
    void returnsEmptyListForUserWithoutBookings() {
        saveBooking(user, room, 0, 2);

        assertTrue(
                bookingRepository
                        .findByUserId(otherUser.getUser_id())
                        .isEmpty()
        );
    }

    @Test
    void findsOnlyActiveBookingsOfRequestedRoom() {
        Booking first = saveBooking(user, room, 0, 2);
        Booking second = saveBooking(otherUser, room, 2, 4);
        Booking cancelled = saveBooking(user, room, 4, 6);
        cancelAndSave(cancelled);

        saveBooking(user, otherRoom, 0, 2);

        List<Booking> result = bookingRepository
                .findActiveByRoomId(room.getRoom_id());

        assertEquals(2, result.size());
        assertEquals(
                Set.of(first.getBooking_id(), second.getBooking_id()),
                idsOf(result)
        );

        assertTrue(result.stream().allMatch(
                booking -> booking.getStatus() == BookingStatus.ACTIVE
        ));
    }

    @Test
    void returnsEmptyListForRoomWithoutActiveBookings() {
        Booking saved = saveBooking(user, room, 0, 2);
        cancelAndSave(saved);

        assertTrue(
                bookingRepository
                        .findActiveByRoomId(room.getRoom_id())
                        .isEmpty()
        );
    }

    @ParameterizedTest
    @CsvSource({
            "0, 2",
            "-1, 1",
            "1, 3",
            "-1, 3"
    })
    void databaseRejectsOverlappingActiveBookings(
            int startOffset,
            int endOffset
    ) {
        saveBooking(user, room, 0, 2);

        Booking conflicting = newBooking(
                otherUser,
                room,
                startOffset,
                endOffset
        );

        assertThrows(BookingConflictException.class, () -> {
            bookingRepository.save(conflicting);
            bookingJpaRepository.flush();
        });

        // Nach einem Datenbankfehler keine weiteren Abfragen:
        // Die Test-Transaktion wird anschließend zurückgerollt.
    }

    @Test
    void allowsAdjacentBookingsBeforeAndAfterExistingBooking() {
        Booking middle = saveBooking(user, room, 0, 2);
        Booking before = saveBooking(otherUser, room, -2, 0);
        Booking after = saveBooking(otherUser, room, 2, 4);

        List<Booking> result = bookingRepository
                .findActiveByRoomId(room.getRoom_id());

        assertEquals(3, result.size());
        assertEquals(
                Set.of(
                        middle.getBooking_id(),
                        before.getBooking_id(),
                        after.getBooking_id()
                ),
                idsOf(result)
        );
    }

    @Test
    void allowsSamePeriodInDifferentRooms() {
        Booking first = saveBooking(user, room, 0, 2);
        Booking second = saveBooking(otherUser, otherRoom, 0, 2);

        assertTrue(
                bookingRepository.findById(first.getBooking_id()).isPresent()
        );
        assertTrue(
                bookingRepository.findById(second.getBooking_id()).isPresent()
        );
    }

    @Test
    void allowsRebookingCancelledPeriod() {
        Booking original = saveBooking(user, room, 0, 2);
        cancelAndSave(original);

        Booking replacement = saveBooking(otherUser, room, 0, 2);

        Booking loadedOriginal = bookingRepository
                .findById(original.getBooking_id())
                .orElseThrow();

        assertEquals(
                BookingStatus.CANCELLED,
                loadedOriginal.getStatus()
        );
        assertEquals(BookingStatus.ACTIVE, replacement.getStatus());
        assertNotEquals(
                original.getBooking_id(),
                replacement.getBooking_id()
        );

        List<Booking> active = bookingRepository
                .findActiveByRoomId(room.getRoom_id());

        assertEquals(1, active.size());
        assertEquals(
                replacement.getBooking_id(),
                active.getFirst().getBooking_id()
        );
    }

    private User createUser(String name, String email) {
        UserEntity entity = userJpaRepository.save(
                new UserEntity(name, email)
        );

        return new User(
                entity.getName(),
                entity.getEmail(),
                entity.getUser_id()
        );
    }

    private Room createRoom(String number, int capacity) {
        RoomEntity entity = roomJpaRepository.save(
                new RoomEntity(number, capacity)
        );

        return new Room(
                entity.getRoomNr(),
                entity.getRoom_id(),
                entity.getCapacity()
        );
    }

    private BookingPeriod period(int startOffset, int endOffset) {
        return new BookingPeriod(
                START.plusHours(startOffset),
                START.plusHours(endOffset)
        );
    }

    private Booking newBooking(
            User bookingUser,
            Room bookingRoom,
            int startOffset,
            int endOffset
    ) {
        return new Booking(
                bookingUser,
                bookingRoom,
                period(startOffset, endOffset)
        );
    }

    private Booking saveBooking(
            User bookingUser,
            Room bookingRoom,
            int startOffset,
            int endOffset
    ) {
        Booking saved = bookingRepository.save(
                newBooking(
                        bookingUser,
                        bookingRoom,
                        startOffset,
                        endOffset
                )
        );

        flushAndClear();
        return saved;
    }

    private void cancelAndSave(Booking booking) {
        booking.cancel();
        bookingRepository.save(booking);
        flushAndClear();
    }

    private Set<Integer> idsOf(List<Booking> bookings) {
        return bookings.stream()
                .map(Booking::getBooking_id)
                .collect(Collectors.toSet());
    }

    private void flushAndClear() {
        entityManager.flush();
        entityManager.clear();
    }
}