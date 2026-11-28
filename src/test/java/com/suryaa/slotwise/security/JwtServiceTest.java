
package com.suryaa.slotwise.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;

class JwtServiceTest {

    private JwtService jwtService;
    private UserDetails userDetails;

    private static final String SECRET =
            "VGhpc0lzQURldmVsb3BtZW50T25seVNlY3JldEtleUZvclNsb3RXaXNl";

    @BeforeEach
    void setUp() {

        jwtService = new JwtService();

        ReflectionTestUtils.setField(jwtService, "secret", SECRET);
        ReflectionTestUtils.setField(jwtService, "expiration", 86400000L);

        userDetails = User.withUsername("patient@example.com")
                .password("password")
                .authorities("ROLE_PATIENT")
                .build();
    }

    @Test
    void generateToken_shouldGenerateValidToken() {

        String token = jwtService.generateToken(userDetails);

        assertNotNull(token);
        assertFalse(token.isBlank());
    }

    @Test
    void extractUsername_shouldReturnCorrectEmail() {

        String token = jwtService.generateToken(userDetails);

        String username = jwtService.extractUsername(token);

        assertEquals("patient@example.com", username);
    }

    @Test
    void isTokenValid_shouldReturnTrueForValidToken() {

        String token = jwtService.generateToken(userDetails);

        assertTrue(jwtService.isTokenValid(token, userDetails));
    }

    @Test
    void isTokenValid_shouldReturnFalseForDifferentUser() {

        String token = jwtService.generateToken(userDetails);

        UserDetails anotherUser =
                User.withUsername("another@example.com")
                        .password("password")
                        .authorities("ROLE_PATIENT")
                        .build();

        assertFalse(jwtService.isTokenValid(token, anotherUser));
    }

    @Test
    void extractUsername_shouldRejectInvalidToken() {

        assertThrows(RuntimeException.class,
                () -> jwtService.extractUsername("invalid.token.value"));
    }
}
