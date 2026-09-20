package com.nqt.nutelyt_be.repository;

import com.nqt.nutelyt_be.entity.User;
import com.nqt.nutelyt_be.constant.Role;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.UUID;
import java.util.Optional;
@Repository
public interface UserRepository extends JpaRepository<User, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.id = :id")
    Optional<User> findByIdForUpdate(@Param("id") UUID id);

    boolean existsByRole(Role role);

    User findUserByEmail(String username);

    boolean existsByPhone(String email);

    boolean existsByEmail(String email);
}
