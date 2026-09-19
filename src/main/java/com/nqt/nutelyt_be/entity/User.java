package com.nqt.nutelyt_be.entity;

import com.nqt.nutelyt_be.constant.Gender;
import com.nqt.nutelyt_be.constant.Role;
import com.nqt.nutelyt_be.constant.UserStatus;
import com.nqt.nutelyt_be.utils.IdGenerator;

import jakarta.persistence.*;

import lombok.*;
import lombok.experimental.FieldDefaults;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.annotations.UuidGenerator;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "users")
@Builder
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class User implements UserDetails {

    @Id
    @GeneratedValue
    @UuidGenerator
    UUID id;

    @Column(
            unique = true,
            nullable = false,
            updatable = false
    )
    String code;

    @Column(nullable = false, unique = true)
    String email;

    @Column(unique = true)
    String phone;

    LocalDate dateOfBirth;

    @Column(nullable = false)
    String password;

    @Column(nullable = false)
    String fullName;




    String avatarUrl;


    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    Gender gender;


    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    UserStatus status = UserStatus.ACTIVE;


    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    Role role;


    @CreationTimestamp
    @Column(
            nullable = false,
            updatable = false
    )
    LocalDateTime createdAt;


    @UpdateTimestamp
    LocalDateTime updatedAt;

    @OneToOne(
            mappedBy = "user",
            cascade = CascadeType.ALL,
            orphanRemoval = true,
            fetch = FetchType.LAZY
    )
    HealthProfile healthProfile;


    @PrePersist
    void generateCode() {

        if (code != null) {
            return;
        }

        if (role == null) {
            throw new IllegalStateException(
                    "Role must not be null"
            );
        }

        String prefix = switch (role) {

            case CLIENT -> "CLI";

            case ADMIN -> "ADM";
        };

        code =
                prefix
                        + "-"
                        + IdGenerator.randomCode(10);
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + this.role.name()));
    }


    @Override
    public String getUsername() {
        return this.email;
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return this.status != UserStatus.BANNED;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return this.status == UserStatus.ACTIVE;
    }
}
