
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdminBootstrapRunnerTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Test
    void shouldNormalizeAdminEmailBeforeLookupAndSave() {

        AdminBootstrapRunner runner =
                new AdminBootstrapRunner(
                        userRepository,
                        passwordEncoder
                );

        ReflectionTestUtils.setField(
                runner, "adminName", "  Clinic Admin  "
        );

        ReflectionTestUtils.setField(
                runner, "adminEmail", "  ADMIN@Example.COM "
        );

        ReflectionTestUtils.setField(
                runner, "adminPassword", "StrongAdminPassword123!"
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
}
