package de.tyma.campusbooking.persistence.repository;

import de.tyma.campusbooking.persistence.entity.RoomEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RoomJpaRepository extends JpaRepository<RoomEntity, Integer> {

}
