package de.tyma.campusbooking.persistence.repository;

import de.tyma.campusbooking.persistence.entity.UserEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserJpaRepository extends JpaRepository<UserEntity, Integer> {
}
