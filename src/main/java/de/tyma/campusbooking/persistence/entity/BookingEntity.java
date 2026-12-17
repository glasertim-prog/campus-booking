package de.tyma.campusbooking.persistence.entity;

import de.tyma.campusbooking.model.BookingStatus;
import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "bookings")
public class BookingEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "booking_id")
    private Integer booking_id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private UserEntity user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "room_id", nullable = false)
    private RoomEntity room;

    @Column(name = "start_time", nullable = false)
    private LocalDateTime startTime;

    @Column(name = "end_time", nullable = false)
    private LocalDateTime endTime;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private BookingStatus status;

    protected BookingEntity() {

    }

    public BookingEntity(
            UserEntity user,
            RoomEntity room,
            LocalDateTime startTime,
            LocalDateTime endTime
    ) {
        this.user = user;
        this.room = room;
        this.startTime = startTime;
        this.endTime = endTime;
        this.status = BookingStatus.ACTIVE;
    }

    public Integer getBooking_id() {
        return booking_id;
    }

    public UserEntity getUser() {
        return user;
    }

    public RoomEntity getRoom() {
        return room;
    }

    public LocalDateTime getStartTime() {
        return startTime;
    }

    public LocalDateTime getEndTime() {
        return endTime;
    }

    public BookingStatus getStatus() {
        return status;
    }

    public void cancel() {
        if (status != BookingStatus.ACTIVE) {
            throw new IllegalStateException("Booking is already cancelled");
        }

        status = BookingStatus.CANCELLED;
    }
}
