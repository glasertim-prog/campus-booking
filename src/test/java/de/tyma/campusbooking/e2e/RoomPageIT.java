package de.tyma.campusbooking.e2e;

import com.microsoft.playwright.*;
import com.microsoft.playwright.options.AriaRole;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT
)
@ActiveProfiles("test")
class RoomPageIT extends DatabaseE2ETest {

    @LocalServerPort
    private int port;

    @Test
    void opensBookingFormForSelectedRoom() {
        try (Playwright playwright = Playwright.create();
             Browser browser = playwright.chromium().launch();
             BrowserContext context = browser.newContext()) {

            Page page = context.newPage();

            page.navigate("http://localhost:" + port + "/");

            assertThat(
                    page.getByRole(
                            AriaRole.HEADING,
                            new Page.GetByRoleOptions()
                                    .setName("Raum B-501")
                                    .setExact(true)
                    )
            ).isVisible();

            page.locator("a[href='/rooms/1/book']").click();

            assertThat(page).hasURL(
                    "http://localhost:" + port + "/rooms/1/book"
            );

            assertThat(
                    page.getByRole(
                            AriaRole.HEADING,
                            new Page.GetByRoleOptions()
                                    .setName("Raum B-501 buchen")
                                    .setExact(true)
                    )
            ).isVisible();

            assertThat(page.getByLabel("Beginn")).isVisible();
            assertThat(page.getByLabel("Ende")).isVisible();

            assertThat(
                    page.getByRole(
                            AriaRole.BUTTON,
                            new Page.GetByRoleOptions()
                                    .setName("Verbindlich buchen")
                    )
            ).isVisible();
        }
    }
}