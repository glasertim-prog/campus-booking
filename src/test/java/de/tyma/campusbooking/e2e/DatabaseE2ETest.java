package de.tyma.campusbooking.e2e;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import static org.junit.jupiter.api.Assertions.assertEquals;

abstract class DatabaseE2ETest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @BeforeEach
    void prepareDatabase() {
        assertTestDatabase();

        TransactionTemplate transaction =
                new TransactionTemplate(transactionManager);

        transaction.executeWithoutResult(status -> {
            clearTables();

            jdbcTemplate.update("""
                    INSERT INTO users (name, email)
                    VALUES ('Tyma', 'tyma@example.com')
                    """);

            jdbcTemplate.update("""
                    INSERT INTO rooms (room_number, capacity)
                    VALUES ('B-501', 25), ('A-200', 30)
                    """);
        });
    }

    @AfterEach
    void cleanDatabase() {
        assertTestDatabase();

        TransactionTemplate transaction =
                new TransactionTemplate(transactionManager);

        transaction.executeWithoutResult(status -> clearTables());
    }

    private void assertTestDatabase() {
        assertEquals(
                "campus_booking_test",
                jdbcTemplate.queryForObject(
                        "SELECT current_database()",
                        String.class
                ),
                "E2E-Testdaten dürfen nur in campus_booking_test verändert werden"
        );
    }

    private void clearTables() {
        jdbcTemplate.execute("""
                TRUNCATE TABLE bookings, rooms, users
                RESTART IDENTITY
                """);
    }
}