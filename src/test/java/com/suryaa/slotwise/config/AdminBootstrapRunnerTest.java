
package com.suryaa.slotwise.config;

import com.suryaa.slotwise.entity.Role;
import com.suryaa.slotwise.entity.User;
import com.suryaa.slotwise.repository.UserRepository;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdminBootstrapRunnerTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    private AdminBootstrapRunner createRunner(
            String name, String email, String password) {

        AdminBootstrapRunner runner =
                new AdminBootstrapRunner(userRepository, passwordEncoder);

        ReflectionTestUtils.setField(runner, "adminName", name);
        ReflectionTestUtils.setField(runner, "adminEmail", email);
        ReflectionTestUtils.setField(runner, "adminPassword", password);

        return runner;
    }

    @Test
    void shouldNormalizeAdminEmailBeforeLookupAndSave() {

        AdminBootstrapRunner runner = createRunner(
                "  Clinic Admin  ",
                "  ADMIN@Example.COM ",
                "StrongAdminPassword123!"
        );

        when(userRepository.findByEmail("admin@example.com"))
                .thenReturn(Optional.empty());

        when(passwordEncoder.encode("StrongAdminPassword123!"))
                .thenReturn("encoded-admin-password");

        runner.run();

        ArgumentCaptor<User> captor =
                ArgumentCaptor.forClass(User.class);

        verify(userRepository).save(captor.capture());

        User savedAdmin = captor.getValue();

        verify(userRepository).findByEmail("admin@example.com");

        assertEquals("Clinic Admin", savedAdmin.getFullName());
        assertEquals("admin@example.com", savedAdmin.getEmail());
        assertEquals(
                "encoded-admin-password",
                savedAdmin.getPassword()
        );
        assertEquals(Role.ADMIN, savedAdmin.getRole());
    }

    @Test
    void shouldSkipBootstrapWhenNoCredentialsAreConfigured() {

        AdminBootstrapRunner runner = createRunner("", "", "");

        assertDoesNotThrow(() -> runner.run());

        verifyNoInteractions(userRepository, passwordEncoder);
    }

    @Test
    void shouldRejectPartialAdminConfiguration() {

        AdminBootstrapRunner runner = createRunner(
                "Clinic Admin", "", ""
        );

        assertThrows(
                IllegalStateException.class,
                runner::run
        );

        verifyNoInteractions(userRepository, passwordEncoder);
    }

    @Test
    void shouldRejectPasswordShorterThan12Characters() {

        AdminBootstrapRunner runner = createRunner(
                "Clinic Admin",
                "admin@example.com",
                "Short123!"
        );

        assertThrows(
                IllegalStateException.class,
                runner::run
        );

        verifyNoInteractions(userRepository, passwordEncoder);
    }

    @Test
    void shouldRejectExistingNonAdminAccount() {

        AdminBootstrapRunner runner = createRunner(
                "Clinic Admin",
                "staff@example.com",
                "StrongAdminPassword123!"
        );

        User existingUser = new User();
        existingUser.setEmail("staff@example.com");
        existingUser.setRole(Role.STAFF);

        when(userRepository.findByEmail("staff@example.com"))
                .thenReturn(Optional.of(existingUser));

        assertThrows(
                IllegalStateException.class,
                runner::run
        );

        verify(userRepository).findByEmail("staff@example.com");
        verify(userRepository, never()).save(any(User.class));
        verifyNoInteractions(passwordEncoder);
    }
}
