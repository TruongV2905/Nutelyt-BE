package com.nqt.nutelyt_be.repository;

import com.nqt.nutelyt_be.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.UUID;
@Repository
public interface UserRepository extends JpaRepository<User, UUID> {

    User findUserByEmail(String username);

    boolean existsByPhone(String email);

    boolean existsByEmail(String email);
}
