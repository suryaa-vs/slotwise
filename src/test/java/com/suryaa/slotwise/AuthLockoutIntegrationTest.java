
package com.suryaa.slotwise;

import com.suryaa.slotwise.dto.LoginRequest;
import com.suryaa.slotwise.entity.Role;
import com.suryaa.slotwise.entity.User;
import com.suryaa.slotwise.repository.UserRepository;
import com.suryaa.slotwise.service.AuthService;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
class AuthLockoutIntegrationTest {

    @Autowired
    private AuthService authService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private Clock clock;

    @Test
    void failedLoginAttemptsShouldPersistAndLockAccountInMySql() {

        String email =
                "lockout-" + UUID.randomUUID() + "@test.com";

        String correctPassword = "CorrectPassword123!";

        User user = new User();

        user.setFullName("Lockout Integration Test");
        user.setEmail(email);
        user.setPassword(
                passwordEncoder.encode(correctPassword)
        );
        user.setRole(Role.PATIENT);
        user.setActive(true);

        userRepository.saveAndFlush(user);

        LocalDateTime testStartedAt =
                LocalDateTime.now(clock);

        for (int attempt = 1; attempt <= 5; attempt++) {

            assertThrows(
                    BadCredentialsException.class,
                    () -> authService.login(
                            new LoginRequest(
                                    email,
                                    "WrongPassword123!"
                            )
                    ),
                    "Wrong password attempt " + attempt
                            + " must be rejected"
            );

            User persistedUser =
                    userRepository.findByEmail(email)
                            .orElseThrow();

            if (attempt < 5) {

                assertEquals(
                        attempt,
                        persistedUser.getFailedLoginAttempts(),
                        "Failed attempt count must persist in MySQL"
                );

                assertNull(persistedUser.getLockedUntil());

            } else {

                assertEquals(
                        0,
                        persistedUser.getFailedLoginAttempts()
                );

                assertNotNull(persistedUser.getLockedUntil());

                assertTrue(
                        persistedUser.getLockedUntil()
                                .isAfter(testStartedAt)
                );

                assertTrue(
                        !persistedUser.getLockedUntil()
                                .isAfter(testStartedAt.plusMinutes(16)),
                        "Lockout should be approximately 15 minutes"
                );
            }
        }

        User lockedUserBeforeCorrectPassword =
                userRepository.findByEmail(email)
                        .orElseThrow();

        LocalDateTime lockedUntil =
                lockedUserBeforeCorrectPassword.getLockedUntil();

        assertThrows(
                BadCredentialsException.class,
                () -> authService.login(
                        new LoginRequest(email, correctPassword)
                ),
                "Correct password must still be rejected during active lockout"
        );

        User lockedUserAfterCorrectPassword =
                userRepository.findByEmail(email)
                        .orElseThrow();

        assertEquals(
                lockedUntil,
                lockedUserAfterCorrectPassword.getLockedUntil()
        );

        assertEquals(
                0,
                lockedUserAfterCorrectPassword.getFailedLoginAttempts()
        );
    }
}
