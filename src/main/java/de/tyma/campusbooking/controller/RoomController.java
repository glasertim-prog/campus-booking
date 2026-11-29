package de.tyma.campusbooking.controller;

import de.tyma.campusbooking.dto.RoomView;
import de.tyma.campusbooking.model.Room;
import de.tyma.campusbooking.service.RoomService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.server.ResponseStatusException;


@Controller
public class RoomController {

    private final RoomService roomService;

    public RoomController(RoomService roomService) {
        this.roomService = roomService;
    }

    @GetMapping("/")
    public String showRooms(Model model) {
        model.addAttribute("rooms", roomService.getRooms());
        return "home";
    }

    @GetMapping("/rooms/{id}/book")
    public String showBookingForm(@PathVariable("id") int RoomId, Model model) {
        RoomView roomView;
        try {
            roomView = roomService.getRoomViewById(RoomId);
        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Room not found",
                    exception
            );

        }
        model.addAttribute("room", roomView);
        return "book-room";


    }

}