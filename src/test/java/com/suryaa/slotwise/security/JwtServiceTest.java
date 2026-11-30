
package com.suryaa.slotwise.security;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Date;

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

    // 1. Generate valid JWT
    @Test
    void generateToken_shouldGenerateValidToken() {

        String token = jwtService.generateToken(userDetails);

        assertNotNull(token);
        assertFalse(token.isBlank());
    }

    // 2. Extract username
    @Test
    void extractUsername_shouldReturnCorrectEmail() {

        String token = jwtService.generateToken(userDetails);

        String username = jwtService.extractUsername(token);

        assertEquals("patient@example.com", username);
    }

    // 3. Validate correct user
    @Test
    void isTokenValid_shouldReturnTrueForValidToken() {

        String token = jwtService.generateToken(userDetails);

        assertTrue(jwtService.isTokenValid(token, userDetails));
    }

    // 4. Reject different user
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

    // 5. Reject malformed token
    @Test
    void extractUsername_shouldRejectInvalidToken() {

        assertThrows(
                RuntimeException.class,
                () -> jwtService.extractUsername("invalid.token.value")
        );
    }

    // 6. Reject missing secret
    @Test
    void validateJwtConfiguration_shouldRejectMissingSecret() {

        JwtService service = new JwtService();

        ReflectionTestUtils.setField(service, "secret", "");
        ReflectionTestUtils.setField(service, "expiration", 86400000L);

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                service::validateJwtConfiguration
        );

        assertEquals(
                "JWT secret is not configured",
                exception.getMessage()
        );
    }

    // 7. Reject invalid Base64 secret
    @Test
    void validateJwtConfiguration_shouldRejectInvalidBase64Secret() {

        JwtService service = new JwtService();

        ReflectionTestUtils.setField(
                service, "secret", "not-valid-base64!!!"
        );

        ReflectionTestUtils.setField(service, "expiration", 86400000L);

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                service::validateJwtConfiguration
        );

        assertEquals(
                "JWT secret must be a valid Base64-encoded key",
                exception.getMessage()
        );
    }

    // 8. Reject secret shorter than 32 bytes
    @Test
    void validateJwtConfiguration_shouldRejectShortSecret() {

        JwtService service = new JwtService();

        ReflectionTestUtils.setField(service, "secret", "c2hvcnQ=");
        ReflectionTestUtils.setField(service, "expiration", 86400000L);

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                service::validateJwtConfiguration
        );

        assertEquals(
                "JWT secret must contain at least 256 bits (32 bytes)",
                exception.getMessage()
        );
    }

    // 9. Reject zero expiration
    @Test
    void validateJwtConfiguration_shouldRejectZeroExpiration() {

        JwtService service = new JwtService();

        ReflectionTestUtils.setField(service, "secret", SECRET);
        ReflectionTestUtils.setField(service, "expiration", 0L);

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                service::validateJwtConfiguration
        );

        assertEquals(
                "JWT expiration must be greater than zero",
                exception.getMessage()
        );
    }

    // 10. Reject negative expiration
    @Test
    void validateJwtConfiguration_shouldRejectNegativeExpiration() {

        JwtService service = new JwtService();

        ReflectionTestUtils.setField(service, "secret", SECRET);
        ReflectionTestUtils.setField(service, "expiration", -1000L);

        assertThrows(
                IllegalStateException.class,
                service::validateJwtConfiguration
        );
    }

    // 11. Reject expired token
    @Test
    void isTokenValid_shouldRejectExpiredToken() {

        Date now = new Date();

        Date issuedAt = new Date(now.getTime() - 120000);
        Date expiry = new Date(now.getTime() - 60000);

        String expiredToken = Jwts.builder()
                .subject(userDetails.getUsername())
                .issuedAt(issuedAt)
                .expiration(expiry)
                .signWith(
                        Keys.hmacShaKeyFor(
                                Decoders.BASE64.decode(SECRET)
                        )
                )
                .compact();

        assertThrows(
                RuntimeException.class,
                () -> jwtService.isTokenValid(expiredToken, userDetails)
        );
    }
}
