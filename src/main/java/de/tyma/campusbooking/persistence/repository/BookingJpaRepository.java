package de.tyma.campusbooking.persistence.repository;

import de.tyma.campusbooking.model.BookingStatus;
import de.tyma.campusbooking.persistence.entity.BookingEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface BookingJpaRepository extends JpaRepository<BookingEntity, Integer> {

    @Query("""
        SELECT b FROM BookingEntity b
        WHERE b.user.User_id = :userId
        """)
    List<BookingEntity> findByUserId(@Param("userId") int userId);

    @Query("""
        SELECT b FROM BookingEntity b
        WHERE b.room.Room_id = :roomId
          AND b.status = :status
        """)
    List<BookingEntity> findByRoomIdAndStatus(
            @Param("roomId") int roomId,
            @Param("status") BookingStatus status
    );
}
