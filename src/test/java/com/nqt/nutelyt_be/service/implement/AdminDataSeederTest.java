package com.nqt.nutelyt_be.service.implement;

import com.nqt.nutelyt_be.config.AdminSeedProperties;
import com.nqt.nutelyt_be.constant.Gender;
import com.nqt.nutelyt_be.constant.Role;
import com.nqt.nutelyt_be.constant.UserStatus;
import com.nqt.nutelyt_be.entity.User;
import com.nqt.nutelyt_be.exception.GlobalException;
import com.nqt.nutelyt_be.repository.UserRepository;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AdminDataSeederTest {
    private static final ValidatorFactory FACTORY = Validation.buildDefaultValidatorFactory();
    private final UserRepository repository = mock(UserRepository.class);
    private final PasswordEncoder encoder = spy(new BCryptPasswordEncoder());
    private final AdminSeedProperties properties = new AdminSeedProperties();
    private final AdminDataSeeder seeder = new AdminDataSeeder(repository, encoder, properties, FACTORY.getValidator());

    @AfterAll
    static void closeValidator() {
        FACTORY.close();
    }

    @Test
    void createsActiveAdminWithEncodedPasswordAndSkipsNextStartup() {
        configure();
        when(repository.existsByRole(Role.ADMIN)).thenReturn(false, true);
        seeder.run(new DefaultApplicationArguments());
        seeder.run(new DefaultApplicationArguments());

        var captured = ArgumentCaptor.forClass(User.class);
        verify(repository, times(1)).saveAndFlush(captured.capture());
        User admin = captured.getValue();
        assertEquals(Role.ADMIN, admin.getRole());
        assertEquals(UserStatus.ACTIVE, admin.getStatus());
        assertEquals(Gender.UNKNOWN, admin.getGender());
        assertEquals("admin@example.com", admin.getEmail());
        assertEquals("Administrator", admin.getFullName());
        assertNull(admin.getHealthProfile());
        assertNotEquals(properties.getPassword(), admin.getPassword());
        assertTrue(encoder.matches(properties.getPassword(), admin.getPassword()));
    }

    @Test
    void existingAdminRequiresNoSeedConfiguration() {
        when(repository.existsByRole(Role.ADMIN)).thenReturn(true);
        seeder.run(new DefaultApplicationArguments());
        verify(repository).existsByRole(Role.ADMIN);
        verifyNoMoreInteractions(repository);
        verifyNoInteractions(encoder);
    }

    @Test
    void rejectsMissingConfigurationWithoutCreatingAccount() {
        assertThrows(GlobalException.class, () -> seeder.run(new DefaultApplicationArguments()));
        verify(repository, never()).saveAndFlush(any());
        verifyNoInteractions(encoder);
    }

    @Test
    void doesNotPromoteAccountUsingSeedEmail() {
        configure();
        when(repository.existsByEmail(properties.getEmail())).thenReturn(true);
        assertThrows(GlobalException.class, () -> seeder.run(new DefaultApplicationArguments()));
        verify(repository, never()).saveAndFlush(any());
        verifyNoInteractions(encoder);
    }

    @Test
    void rejectsPasswordsExceedingBcryptByteLimit() {
        configure();
        properties.setPassword("á".repeat(40));
        assertThrows(GlobalException.class, () -> seeder.run(new DefaultApplicationArguments()));
        verify(repository, never()).saveAndFlush(any());
        verifyNoInteractions(encoder);
    }

    private void configure() {
        properties.setEmail("admin@example.com");
        properties.setPassword("TestAdmin123!");
    }
}
