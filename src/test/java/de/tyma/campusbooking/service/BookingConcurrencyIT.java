package de.tyma.campusbooking.service;

import de.tyma.campusbooking.dto.BookingView;
import de.tyma.campusbooking.model.Booking;
import de.tyma.campusbooking.model.BookingPeriod;
import de.tyma.campusbooking.model.Room;
import de.tyma.campusbooking.model.User;
import de.tyma.campusbooking.repository.BookingRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:postgresql://localhost:5432/campus_booking_test",
        "spring.datasource.hikari.maximum-pool-size=4"
})
@ActiveProfiles("test")
class BookingConcurrencyIT {

    @Autowired
    private BookingRepository bookingRepository;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void onlyOneConcurrentBookingForSameRoomAndPeriodSucceeds()
            throws Exception {

        assertEquals(
                "campus_booking_test",
                jdbcTemplate.queryForObject(
                        "SELECT current_database()",
                        String.class
                )
        );

        TransactionTemplate transactions =
                new TransactionTemplate(transactionManager);

        transactions.setPropagationBehavior(
                TransactionDefinition.PROPAGATION_REQUIRES_NEW
        );
        transactions.setIsolationLevel(
                TransactionDefinition.ISOLATION_READ_COMMITTED
        );
        transactions.setTimeout(30);

        // Diese Daten werden committed, damit beide Threads sie sehen.
        TestData data = createTestData(transactions);
        assertNotNull(data);

        CyclicBarrier bothReadyToSave = new CyclicBarrier(2);
        CountDownLatch firstInsertFinished = new CountDownLatch(1);

        BookingRepository coordinatedRepository = new BookingRepository() {

            @Override
            public Booking save(Booking booking) {
                // createBooking() hat alle Prüfungen bereits durchlaufen.
                awaitBarrier(bothReadyToSave);

                boolean firstUser =
                        booking.getUser().getUser_id()
                                == data.firstUser().getUser_id();

                if (!firstUser) {
                    awaitLatch(firstInsertFinished);
                }

                try {
                    return bookingRepository.save(booking);
                } finally {
                    if (firstUser) {
                        firstInsertFinished.countDown();
                    }
                }
            }

            @Override
            public Optional<Booking> findById(int bookingId) {
                return bookingRepository.findById(bookingId);
            }

            @Override
            public List<Booking> findByUserId(int userId) {
                return bookingRepository.findByUserId(userId);
            }

            @Override
            public List<Booking> findActiveByRoomId(int roomId) {
                return bookingRepository.findActiveByRoomId(roomId);
            }
        };

        ZoneId zone = ZoneId.of("Europe/Berlin");
        LocalDateTime now = LocalDateTime.of(2026, 12, 10, 9, 0);

        Clock clock = Clock.fixed(
                now.atZone(zone).toInstant(),
                zone
        );

        BookingService service =
                new BookingService(clock, coordinatedRepository);

        BookingPeriod period = new BookingPeriod(
                now.plusHours(1),
                now.plusHours(3)
        );

        ExecutorService executor = Executors.newFixedThreadPool(2);

        try {
            Future<Attempt> firstFuture = executor.submit(() ->
                    attemptBooking(
                            transactions,
                            service,
                            data.firstUser(),
                            data.room(),
                            period
                    )
            );

            Future<Attempt> secondFuture = executor.submit(() ->
                    attemptBooking(
                            transactions,
                            service,
                            data.secondUser(),
                            data.room(),
                            period
                    )
            );

            Attempt first = firstFuture.get(40, TimeUnit.SECONDS);
            Attempt second = secondFuture.get(40, TimeUnit.SECONDS);

            List<Attempt> attempts = List.of(first, second);

            List<Attempt> successes = attempts.stream()
                    .filter(attempt -> attempt.error() == null)
                    .toList();

            List<Attempt> failures = attempts.stream()
                    .filter(attempt -> attempt.error() != null)
                    .toList();

            assertEquals(
                    1,
                    successes.size(),
                    () -> "Erwartet: genau ein Erfolg. Ergebnisse: " + attempts
            );

            assertEquals(1, failures.size());

            assertTrue(
                    hasSqlState(failures.getFirst().error(), "23P01"),
                    () -> "Erwartet: PostgreSQL-Überschneidungskonflikt. "
                            + "Tatsächlicher Fehler: "
                            + failures.getFirst().error()
            );

            // Beide Transaktionen sind jetzt abgeschlossen.
            Long count = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM bookings WHERE room_id = ?",
                    Long.class,
                    data.room().getRoom_id()
            );

            assertEquals(Long.valueOf(1), count);

            Integer storedId = jdbcTemplate.queryForObject(
                    """
                    SELECT booking_id
                    FROM bookings
                    WHERE room_id = ? AND status = 'ACTIVE'
                    """,
                    Integer.class,
                    data.room().getRoom_id()
            );

            BookingView successfulBooking =
                    successes.getFirst().booking();

            assertNotNull(successfulBooking);
            assertEquals(
                    Integer.valueOf(successfulBooking.BookingId()),
                    storedId
            );

        } finally {
            executor.shutdownNow();

            // Erst aufräumen, wenn kein Thread mehr Daten schreibt.
            if (executor.awaitTermination(40, TimeUnit.SECONDS)) {
                deleteTestData(transactions, data);
            } else {
                fail(
                        "Test-Threads wurden nicht beendet. "
                                + "Testdaten für Raum "
                                + data.room().getRoom_id()
                                + " wurden deshalb nicht gelöscht."
                );
            }
        }
    }

    private Attempt attemptBooking(
            TransactionTemplate transactions,
            BookingService service,
            User user,
            Room room,
            BookingPeriod period
    ) {
        try {
            BookingView booking = transactions.execute(status -> {
                // Verhindert unbegrenztes Warten auf Datenbanksperren.
                jdbcTemplate.execute(
                        "SET LOCAL statement_timeout = '15s'"
                );

                return service.createBooking(user, room, period);
            });

            // execute() kehrt erst nach erfolgreichem Commit zurück.
            return new Attempt(booking, null);

        } catch (RuntimeException exception) {
            // Auch Fehler beim Commit werden hier erfasst.
            return new Attempt(null, exception);
        }
    }

    private TestData createTestData(TransactionTemplate transactions) {
        return transactions.execute(status -> {
            String suffix = UUID.randomUUID().toString();

            String firstEmail = "first-" + suffix + "@example.com";
            String secondEmail = "second-" + suffix + "@example.com";
            String roomNumber = "IT-" + suffix;

            Integer firstUserId = jdbcTemplate.queryForObject(
                    """
                    INSERT INTO users (name, email)
                    VALUES (?, ?)
                    RETURNING user_id
                    """,
                    Integer.class,
                    "First User",
                    firstEmail
            );

            Integer secondUserId = jdbcTemplate.queryForObject(
                    """
                    INSERT INTO users (name, email)
                    VALUES (?, ?)
                    RETURNING user_id
                    """,
                    Integer.class,
                    "Second User",
                    secondEmail
            );

            Integer roomId = jdbcTemplate.queryForObject(
                    """
                    INSERT INTO rooms (room_number, capacity)
                    VALUES (?, ?)
                    RETURNING room_id
                    """,
                    Integer.class,
                    roomNumber,
                    25
            );

            return new TestData(
                    new User("First User", firstEmail, firstUserId),
                    new User("Second User", secondEmail, secondUserId),
                    new Room(roomNumber, roomId, 25)
            );
        });
    }

    private void deleteTestData(
            TransactionTemplate transactions,
            TestData data
    ) {
        transactions.executeWithoutResult(status -> {
            jdbcTemplate.update(
                    "DELETE FROM bookings WHERE room_id = ?",
                    data.room().getRoom_id()
            );

            jdbcTemplate.update(
                    "DELETE FROM rooms WHERE room_id = ?",
                    data.room().getRoom_id()
            );

            jdbcTemplate.update(
                    "DELETE FROM users WHERE user_id IN (?, ?)",
                    data.firstUser().getUser_id(),
                    data.secondUser().getUser_id()
            );
        });
    }

    private static void awaitBarrier(CyclicBarrier barrier) {
        try {
            barrier.await(10, TimeUnit.SECONDS);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(
                    "Thread wurde beim Warten unterbrochen",
                    exception
            );
        } catch (BrokenBarrierException | TimeoutException exception) {
            throw new IllegalStateException(
                    "Nicht beide Buchungen haben die Prüfung bestanden",
                    exception
            );
        }
    }

    private static void awaitLatch(CountDownLatch latch) {
        try {
            if (!latch.await(20, TimeUnit.SECONDS)) {
                throw new IllegalStateException(
                        "Die erste Buchung wurde nicht rechtzeitig gespeichert"
                );
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(
                    "Thread wurde beim Warten unterbrochen",
                    exception
            );
        }
    }

    private static boolean hasSqlState(Throwable error, String sqlState) {
        for (Throwable cause = error; cause != null; cause = cause.getCause()) {
            if (cause instanceof SQLException sqlException
                    && sqlState.equals(sqlException.getSQLState())) {
                return true;
            }
        }

        return false;
    }

    private record TestData(User firstUser, User secondUser, Room room) {
    }

    private record Attempt(BookingView booking, Throwable error) {
    }
}