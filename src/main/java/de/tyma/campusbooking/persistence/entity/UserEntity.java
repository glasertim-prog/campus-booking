package de.tyma.campusbooking.persistence.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "users")
public class UserEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "user_id")
    private Integer User_id;

    @Column(name = "name", nullable = false, length = 100)
    private String name;

    @Column(name = "email", nullable = false, length = 254)
    private String email;

    protected UserEntity() {

    }
    public UserEntity(String name, String email) {
        this.name = name;
        this.email = email;
    }

    public int getUser_id() {
        return User_id;
    }

    public String getName() {
        return name;
    }

    public String getEmail() {
        return email;
    }

}
