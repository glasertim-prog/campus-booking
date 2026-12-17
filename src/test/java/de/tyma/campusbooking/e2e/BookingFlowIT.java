package de.tyma.campusbooking.e2e;

import com.microsoft.playwright.*;
import com.microsoft.playwright.options.AriaRole;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.concurrent.atomic.AtomicBoolean;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT
)
@ActiveProfiles("test")
@Import(BookingFlowIT.FixedClockConfig.class)
@Execution(ExecutionMode.SAME_THREAD)
class BookingFlowIT extends DatabaseE2ETest {

    private static final String START = "2026-12-01T11:00";
    private static final String END = "2026-12-01T13:00";

    @LocalServerPort
    private int port;

    private Playwright playwright;
    private Browser browser;
    private BrowserContext context;
    private Page page;

    @TestConfiguration(proxyBeanMethods = false)
    static class FixedClockConfig {

        @Bean
        @Primary
        Clock e2eClock() {
            ZoneId zone = ZoneId.of("Europe/Berlin");

            LocalDateTime now =
                    LocalDateTime.of(2026, 12, 1, 10, 0);

            return Clock.fixed(
                    now.atZone(zone).toInstant(),
                    zone
            );
        }
    }

    @BeforeEach
    void openBrowser() {
        playwright = Playwright.create();
        browser = playwright.chromium().launch();

        context = browser.newContext(
                new Browser.NewContextOptions()
                        .setLocale("de-DE")
                        .setTimezoneId("Europe/Berlin")
        );

        page = context.newPage();
    }

    @AfterEach
    void closeBrowser() {
        // Auch bei einem fehlgeschlagenen Test Ressourcen schließen.
        try {
            if (context != null) {
                context.close();
            }
        } finally {
            try {
                if (browser != null) {
                    browser.close();
                }
            } finally {
                if (playwright != null) {
                    playwright.close();
                }
            }
        }
    }

    @Test
    void showsEmptyBookingOverview() {
        openBookings();

        assertThat(page.locator("main h1"))
                .hasText("Meine Buchungen");

        assertThat(page.getByText(
                "Du hast bisher keine Räume gebucht.",
                new Page.GetByTextOptions().setExact(true)
        )).isVisible();

        assertThat(bookingCards()).hasCount(0);

        page.getByRole(
                AriaRole.LINK,
                new Page.GetByRoleOptions().setName("Räume entdecken")
        ).click();

        assertThat(page).hasURL(baseUrl() + "/");
        assertThat(page.locator(".room-card")).hasCount(2);
    }

    @Test
    void createsBookingAndDoesNotDuplicateItAfterReload() {
        openBookingForm(1);
        submitPeriod(START, END);

        assertThat(page).hasURL(baseUrl() + "/bookings");
        assertThat(bookingCards()).hasCount(1);

        Locator card = bookingCards().first();

        assertThat(card.locator("h2")).hasText("Raum-ID 1");
        assertThat(card.locator(".badge")).hasText("Bestätigt");

        assertThat(card.locator("time").nth(0))
                .hasText("01.12.2026 · 11:00");

        assertThat(card.locator("time").nth(1))
                .hasText("01.12.2026 · 13:00");

        assertThat(card.getByRole(
                AriaRole.BUTTON,
                new Locator.GetByRoleOptions()
                        .setName("Buchung 1 stornieren")
        )).isVisible();

        page.reload();

        assertThat(bookingCards()).hasCount(1);
        assertThat(bookingCards().first().locator(".badge"))
                .hasText("Bestätigt");
    }

    @Test
    void showsConflictKeepsInputsAndAllowsCorrection() {
        createDefaultBooking();

        openBookingForm(1);
        submitPeriod(
                "2026-12-01T12:00",
                "2026-12-01T14:00"
        );

        assertThat(page.getByRole(AriaRole.ALERT)).hasText(
                "Der Raum wurde inzwischen für diesen Zeitraum gebucht."
        );

        assertThat(page.locator("main h1"))
                .hasText("Raum B-501 buchen");

        assertThat(page.getByLabel("Beginn"))
                .hasValue("2026-12-01T12:00");

        assertThat(page.getByLabel("Ende"))
                .hasValue("2026-12-01T14:00");

        // Prüfen, dass der fehlgeschlagene Versuch nichts gespeichert hat.
        openBookings();
        assertThat(bookingCards()).hasCount(1);

        // Zurück zum Formular mit der Fehlermeldung.
        page.goBack();

        assertThat(page.getByLabel("Beginn"))
                .hasValue("2026-12-01T12:00");

        // Direkt anschließender Zeitraum ist erlaubt.
        submitPeriod(
                "2026-12-01T13:00",
                "2026-12-01T15:00"
        );

        assertThat(page).hasURL(baseUrl() + "/bookings");
        assertThat(bookingCards()).hasCount(2);
        assertThat(page.locator(".booking-item .badge"))
                .hasText(new String[]{"Bestätigt", "Bestätigt"});
    }

    @Test
    void allowsSamePeriodForDifferentRooms() {
        createDefaultBooking();

        openBookingForm(2);
        submitPeriod(START, END);

        assertThat(page).hasURL(baseUrl() + "/bookings");
        assertThat(bookingCards()).hasCount(2);

        assertThat(page.locator(".booking-item h2"))
                .hasText(new String[]{"Raum-ID 1", "Raum-ID 2"});
    }

    @Test
    void showsInvalidPeriodErrorAndKeepsInputs() {
        openBookingForm(1);

        // Mehr als die erlaubten sechs Stunden.
        submitPeriod(
                "2026-12-01T11:00",
                "2026-12-01T17:01"
        );

        assertThat(page.getByRole(AriaRole.ALERT))
                .hasText("Invalid Time Period");

        assertThat(page.getByLabel("Beginn"))
                .hasValue("2026-12-01T11:00");

        assertThat(page.getByLabel("Ende"))
                .hasValue("2026-12-01T17:01");

        openBookings();
        assertThat(bookingCards()).hasCount(0);
    }

    @Test
    void rejectsBookingStartingInPast() {
        openBookingForm(1);

        // Die Test-Uhr steht auf 10:00 Uhr.
        submitPeriod(
                "2026-12-01T09:00",
                "2026-12-01T11:00"
        );

        assertThat(page.getByRole(AriaRole.ALERT))
                .hasText("Booking must not start in the past");

        assertThat(page.getByLabel("Beginn"))
                .hasValue("2026-12-01T09:00");

        openBookings();
        assertThat(bookingCards()).hasCount(0);
    }

    @Test
    void dismissingConfirmationKeepsBookingActive() {
        createDefaultBooking();

        AtomicBoolean dialogSeen = new AtomicBoolean(false);

        page.onceDialog(dialog -> {
            dialogSeen.set(true);
            dialog.dismiss();
        });

        cancellationButton().click();

        assertTrue(dialogSeen.get(), "Der Bestätigungsdialog fehlt.");

        // Neu laden, um den gespeicherten Zustand zu überprüfen.
        page.reload();

        assertThat(bookingCards()).hasCount(1);
        assertThat(bookingCards().first().locator(".badge"))
                .hasText("Bestätigt");
        assertThat(cancellationButton()).isVisible();
    }

    @Test
    void confirmsCancellationAndAllowsRebooking() {
        createDefaultBooking();

        AtomicBoolean dialogSeen = new AtomicBoolean(false);

        page.onceDialog(dialog -> {
            dialogSeen.set(true);
            dialog.accept();
        });

        cancellationButton().click();

        assertTrue(dialogSeen.get(), "Der Bestätigungsdialog fehlt.");

        assertThat(page.getByRole(AriaRole.STATUS))
                .hasText("Deine Buchung wurde storniert");

        assertThat(bookingCards()).hasCount(1);
        assertThat(bookingCards().first().locator(".badge"))
                .hasText("Storniert");

        assertThat(bookingCards().first().getByRole(AriaRole.BUTTON))
                .hasCount(0);

        // Stornierung muss auch nach erneutem Laden bestehen bleiben.
        page.reload();

        assertThat(bookingCards().first().locator(".badge"))
                .hasText("Storniert");

        // Derselbe Zeitraum ist wieder verfügbar.
        openBookingForm(1);
        submitPeriod(START, END);

        assertThat(page).hasURL(baseUrl() + "/bookings");
        assertThat(bookingCards()).hasCount(2);

        assertThat(page.locator(".booking-item .badge"))
                .hasText(new String[]{"Storniert", "Bestätigt"});
    }

    @Test
    void unknownRoomReturns404() {
        Response response =
                page.navigate(baseUrl() + "/rooms/999999/book");

        assertNotNull(response);
        assertEquals(404, response.status());
    }

    private String baseUrl() {
        return "http://localhost:" + port;
    }

    private void openBookings() {
        page.navigate(baseUrl() + "/bookings");
        assertThat(page.locator("main h1"))
                .hasText("Meine Buchungen");
    }

    private void openBookingForm(int RoomId) {
        page.navigate(baseUrl() + "/");

        page.locator(
                "a[href='/rooms/" + RoomId + "/book']"
        ).click();

        assertThat(page).hasURL(
                baseUrl() + "/rooms/" + RoomId + "/book"
        );

        assertThat(page.getByLabel("Beginn")).isVisible();
        assertThat(page.getByLabel("Ende")).isVisible();
    }

    private void submitPeriod(String StartTime, String EndTime) {
        page.getByLabel("Beginn").fill(StartTime);
        page.getByLabel("Ende").fill(EndTime);

        page.getByRole(
                AriaRole.BUTTON,
                new Page.GetByRoleOptions()
                        .setName("Verbindlich buchen")
                        .setExact(true)
        ).click();
    }

    private void createDefaultBooking() {
        openBookingForm(1);
        submitPeriod(START, END);

        assertThat(page).hasURL(baseUrl() + "/bookings");
        assertThat(bookingCards()).hasCount(1);
    }

    private Locator bookingCards() {
        return page.locator("article.booking-item");
    }

    private Locator cancellationButton() {
        return bookingCards().first().getByRole(
                AriaRole.BUTTON,
                new Locator.GetByRoleOptions()
                        .setName("Buchung 1 stornieren")
                        .setExact(true)
        );
    }
}