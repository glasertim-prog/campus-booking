package de.tyma.campusbooking.controller;

import de.tyma.campusbooking.dto.BookingView;
import de.tyma.campusbooking.exception.BookingConflictException;
import de.tyma.campusbooking.model.BookingPeriod;
import de.tyma.campusbooking.model.Room;
import de.tyma.campusbooking.model.User;
import de.tyma.campusbooking.service.BookingService;
import de.tyma.campusbooking.service.RoomService;
import de.tyma.campusbooking.service.UserService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDateTime;
import java.util.List;


@Controller
public class BookingController {

    private final BookingService bookingService;
    private final RoomService roomService;
    private final UserService userService;


    public BookingController(BookingService bookingService, RoomService roomService, UserService userService) {
        this.bookingService = bookingService;
        this.roomService = roomService;
        this.userService = userService;
    }

    @GetMapping("/bookings")
    public String showBookings(Model model) {
        User demoUser = userService.getUserById(1);
        List<BookingView> bookings = bookingService.getBookingsForUser(demoUser);

        model.addAttribute("bookings", bookings);

        return "bookings";

    }

    @PostMapping("/bookings")
    public String createBooking(@RequestParam("roomId") int RoomId,
                                @RequestParam("startTime")
                                @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
                                LocalDateTime StartTime,
                                @RequestParam("endTime")
                                @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
                                    LocalDateTime EndTime,
                                Model model) {

        Room room = roomService.getRoomById(RoomId);
        User demoUser = userService.getUserById(1);

        try {
            BookingPeriod period = new BookingPeriod(StartTime, EndTime);

            bookingService.createBooking(demoUser, room, period);

            return "redirect:/bookings";

        } catch (IllegalArgumentException | IllegalStateException | BookingConflictException exception) {
            model.addAttribute("room", roomService.getRoomViewById(RoomId));
            model.addAttribute("startTime", StartTime.toString());
            model.addAttribute("endTime", EndTime.toString());
            model.addAttribute("errorMessage", exception.getMessage());

            return "book-room";
        }

    }

    @PostMapping("/bookings/{id}/cancel")
    public String cancelBooking(@PathVariable("id") int Booking_id,
                                RedirectAttributes redirectAttributes) {

        User demoUser = userService.getUserById(1);
        try {
            bookingService.cancelBooking(Booking_id, demoUser);
            redirectAttributes.addFlashAttribute("successMessage",
                    "Deine Buchung wurde storniert");
        } catch(IllegalArgumentException | IllegalStateException exception) {
            redirectAttributes.addFlashAttribute(
                    "errorMessage",
                    exception.getMessage()
            );

        }

        return "redirect:/bookings";

    }

}
