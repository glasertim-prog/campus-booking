package de.tyma.campusbooking.config;

import de.tyma.campusbooking.persistence.repository.BookingJpaRepository;
import de.tyma.campusbooking.persistence.repository.RoomJpaRepository;
import de.tyma.campusbooking.persistence.repository.UserJpaRepository;
import de.tyma.campusbooking.repository.BookingRepository;
import de.tyma.campusbooking.service.BookingService;
import de.tyma.campusbooking.service.RoomService;
import de.tyma.campusbooking.service.UserService;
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
    public BookingService bookingService(Clock clock, BookingRepository bookingRepository) {
        return new BookingService(clock, bookingRepository);
    }

    @Bean
    public RoomService roomService(RoomJpaRepository roomJpaRepository) {
        return new RoomService(roomJpaRepository);
    }

    @Bean
    public UserService userService(UserJpaRepository userJpaRepository) {
        return new UserService(userJpaRepository);
    }

}
