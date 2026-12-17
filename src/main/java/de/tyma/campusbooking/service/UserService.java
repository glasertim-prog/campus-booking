package de.tyma.campusbooking.service;

import de.tyma.campusbooking.model.User;
import de.tyma.campusbooking.persistence.entity.UserEntity;
import de.tyma.campusbooking.persistence.repository.UserJpaRepository;

public class UserService {

    private final UserJpaRepository userJpaRepository;

    public UserService(UserJpaRepository userJpaRepository) {
        this.userJpaRepository = userJpaRepository;
    }

    public User getUserById(int UserId) {
        UserEntity userentity = userJpaRepository.findById(UserId)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));

        return new User(userentity.getName(), userentity.getEmail(), userentity.getUser_id());
    }


}
