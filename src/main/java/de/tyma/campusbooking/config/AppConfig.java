package de.tyma.campusbooking.config;

import de.tyma.campusbooking.service.BookingService;
import de.tyma.campusbooking.service.RoomService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.ZoneId;

@Configuration
public class AppConfig {

    @Bean
    public Clock clock() {
        return Clock.system(ZoneId.of("Europe/Berlin"));
    }

    @Bean
    public BookingService bookingService(Clock clock) {
        return new BookingService(clock);
    }

    @Bean
    public RoomService roomService() {
        return new RoomService();
    }

}
