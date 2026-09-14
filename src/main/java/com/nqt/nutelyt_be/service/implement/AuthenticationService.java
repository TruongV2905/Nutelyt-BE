package com.nqt.nutelyt_be.service.implement;

import com.nqt.nutelyt_be.mapper.UserMapper;
import com.nqt.nutelyt_be.model.request.LoginRequest;
import com.nqt.nutelyt_be.model.request.RegisterRequest;
import com.nqt.nutelyt_be.model.response.UserResponse;
import com.nqt.nutelyt_be.repository.UserRepository;
import com.nqt.nutelyt_be.service.interfaces.IAuthentication;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@FieldDefaults(level = lombok.AccessLevel.PRIVATE, makeFinal = true)
public class AuthenticationService  implements UserDetailsService, IAuthentication {
    UserMapper userMapper;
    UserRepository userRepository;
    PasswordEncoder passwordEncoder;


    public UserResponse login(@Valid LoginRequest request) {


        return null;
    }

    public UserResponse register(@Valid RegisterRequest request) {


        return null;
    }

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        return userRepository.findUserByEmail(username);
    }
}
