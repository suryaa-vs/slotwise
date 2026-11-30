
package com.suryaa.slotwise.service;

import com.suryaa.slotwise.dto.*;
import com.suryaa.slotwise.entity.Role;
import com.suryaa.slotwise.entity.User;
import com.suryaa.slotwise.exception.BusinessException;
import com.suryaa.slotwise.repository.UserRepository;
import com.suryaa.slotwise.security.CustomUserDetailsService;
import com.suryaa.slotwise.security.JwtService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private CustomUserDetailsService userDetailsService;

    @Mock
    private JwtService jwtService;

    @Mock
    private Clock clock;

    @InjectMocks
    private AuthService authService;

    @BeforeEach
    void setUp() {
        lenient().when(clock.getZone())
                .thenReturn(ZoneId.of("Asia/Kolkata"));

        lenient().when(clock.instant())
                .thenReturn(Instant.now());
    }

    @Test
    void shouldRegisterPatientSuccessfully() {

        RegisterRequest request = new RegisterRequest(
                "Test Patient",
                "TEST@GMAIL.COM",
                "Password123"
        );

        when(userRepository.existsByEmail("test@gmail.com"))
                .thenReturn(false);

        when(userRepository.save(any(User.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        when(passwordEncoder.encode(anyString()))
                .thenReturn("encoded-password");

        UserResponse response = authService.register(request);

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());

        User savedUser = captor.getValue();

        assertEquals("Test Patient", savedUser.getFullName());
        assertEquals("test@gmail.com", savedUser.getEmail());
        assertEquals("encoded-password", savedUser.getPassword());
        assertEquals(Role.PATIENT, savedUser.getRole());
        assertTrue(savedUser.isActive());

        assertEquals("test@gmail.com", response.email());
        assertEquals(Role.PATIENT, response.role());
    }

    @Test
    void shouldNormalizeEmailBeforeCheckingDuplicate() {

        RegisterRequest request = new RegisterRequest(
                "Test Patient",
                " TEST@GMAIL.COM ",
                "Password123"
        );

        when(userRepository.existsByEmail("test@gmail.com"))
                .thenReturn(true);

        assertThrows(
                BusinessException.class,
                () -> authService.register(request)
        );

        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void shouldCreateStaffSuccessfully() {

        CreateStaffRequest request = new CreateStaffRequest(
                "Test Staff",
                "STAFF@GMAIL.COM",
                "StrongPassword123"
        );

        when(userRepository.existsByEmail("staff@gmail.com"))
                .thenReturn(false);

        when(userRepository.save(any(User.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        UserResponse response = authService.createStaff(request);

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());

        User savedStaff = captor.getValue();

        assertEquals("Test Staff", savedStaff.getFullName());
        assertEquals("staff@gmail.com", savedStaff.getEmail());
        assertEquals(Role.STAFF, savedStaff.getRole());
        assertTrue(savedStaff.isActive());

        assertEquals(Role.STAFF, response.role());
        assertEquals("staff@gmail.com", response.email());
    }

    @Test
    void shouldRejectDuplicateStaffEmail() {

        CreateStaffRequest request = new CreateStaffRequest(
                "Test Staff",
                "staff@gmail.com",
                "StrongPassword123"
        );

        when(userRepository.existsByEmail("staff@gmail.com"))
                .thenReturn(true);

        assertThrows(
                BusinessException.class,
                () -> authService.createStaff(request)
        );

        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void shouldLoginSuccessfully() {

        LoginRequest request = new LoginRequest(
                " PATIENT@GMAIL.COM ",
                "Password123"
        );

        User user = new User();
        user.setId(1L);
        user.setFullName("Test Patient");
        user.setEmail("patient@gmail.com");
        user.setPassword("encoded-password");
        user.setRole(Role.PATIENT);
        user.setActive(true);

        UserDetails userDetails = mock(UserDetails.class);

        when(userRepository.findByEmailWithLock("patient@gmail.com"))
                .thenReturn(Optional.of(user));

        when(passwordEncoder.matches("Password123", "encoded-password"))
                .thenReturn(true);

        when(userDetailsService.loadUserByUsername("patient@gmail.com"))
                .thenReturn(userDetails);

        when(jwtService.generateToken(userDetails))
                .thenReturn("test-jwt-token");

        AuthResponse response = authService.login(request);

        verify(userDetailsService)
                .loadUserByUsername("patient@gmail.com");

        verify(jwtService).generateToken(userDetails);

        assertEquals("Login successful", response.message());
        assertEquals("test-jwt-token", response.token());
        assertEquals("Bearer", response.tokenType());
    }

    @Test
    void shouldNotGenerateTokenWhenLoginAuthenticationFails() {

        LoginRequest request = new LoginRequest(
                "patient@gmail.com",
                "WrongPassword123"
        );

        User user = new User();
        user.setId(1L);
        user.setEmail("patient@gmail.com");
        user.setPassword("encoded-password");
        user.setRole(Role.PATIENT);
        user.setActive(true);

        when(userRepository.findByEmailWithLock("patient@gmail.com"))
                .thenReturn(Optional.of(user));

        when(passwordEncoder.matches(
                "WrongPassword123",
                "encoded-password"
        )).thenReturn(false);

        assertThrows(
                BadCredentialsException.class,
                () -> authService.login(request)
        );

        verify(jwtService, never()).generateToken(any());
        verify(userDetailsService, never())
                .loadUserByUsername(anyString());
    }
    @Test
    void shouldIncrementFailedLoginAttempts() {

        LoginRequest request = new LoginRequest(
                "patient@gmail.com",
                "WrongPassword123"
        );

        User user = new User();
        user.setEmail("patient@gmail.com");
        user.setPassword("encoded-password");
        user.setRole(Role.PATIENT);
        user.setActive(true);

        when(userRepository.findByEmailWithLock("patient@gmail.com"))
                .thenReturn(Optional.of(user));

        when(passwordEncoder.matches(
                "WrongPassword123",
                "encoded-password"
        )).thenReturn(false);

        assertThrows(
                BadCredentialsException.class,
                () -> authService.login(request)
        );

        assertEquals(1, user.getFailedLoginAttempts());

        verify(userRepository).saveAndFlush(user);
        verify(jwtService, never()).generateToken(any());
    }
    @Test
    void shouldLockAccountAfterFiveFailedLoginAttempts() {

        LoginRequest request = new LoginRequest(
                "patient@gmail.com",
                "WrongPassword123"
        );

        User user = new User();
        user.setEmail("patient@gmail.com");
        user.setPassword("encoded-password");
        user.setRole(Role.PATIENT);
        user.setActive(true);

        when(userRepository.findByEmailWithLock("patient@gmail.com"))
                .thenReturn(Optional.of(user));

        when(passwordEncoder.matches(
                "WrongPassword123",
                "encoded-password"
        )).thenReturn(false);

        for (int i = 0; i < 5; i++) {
            assertThrows(
                    BadCredentialsException.class,
                    () -> authService.login(request)
            );
        }

        assertEquals(0, user.getFailedLoginAttempts());
        assertNotNull(user.getLockedUntil());

        verify(userRepository, times(5)).saveAndFlush(user);
        verify(jwtService, never()).generateToken(any());
    }
    @Test
    void shouldRejectLoginWhenAccountIsLocked() {

        LoginRequest request = new LoginRequest(
                "patient@gmail.com",
                "Password123"
        );

        User user = new User();
        user.setEmail("patient@gmail.com");
        user.setPassword("encoded-password");
        user.setRole(Role.PATIENT);
        user.setActive(true);
        user.setLockedUntil(
                java.time.LocalDateTime.now(clock).plusMinutes(15)
        );

        when(userRepository.findByEmailWithLock("patient@gmail.com"))
                .thenReturn(Optional.of(user));

        assertThrows(
                BadCredentialsException.class,
                () -> authService.login(request)
        );

        verify(passwordEncoder, never())
                .matches(anyString(), anyString());

        verify(userRepository, never()).saveAndFlush(any(User.class));

        verify(jwtService, never()).generateToken(any());
    }
    @Test
    void shouldResetAttemptsAfterLockoutExpires() {

        LoginRequest request = new LoginRequest(
                "patient@gmail.com",
                "Password123"
        );

        User user = new User();
        user.setEmail("patient@gmail.com");
        user.setPassword("encoded-password");
        user.setRole(Role.PATIENT);
        user.setActive(true);
        user.setFailedLoginAttempts(5);
        user.setLockedUntil(
                java.time.LocalDateTime.now(clock).minusMinutes(1)
        );

        UserDetails userDetails = mock(UserDetails.class);

        when(userRepository.findByEmailWithLock("patient@gmail.com"))
                .thenReturn(Optional.of(user));

        when(passwordEncoder.matches("Password123", "encoded-password"))
                .thenReturn(true);

        when(userDetailsService.loadUserByUsername("patient@gmail.com"))
                .thenReturn(userDetails);

        when(jwtService.generateToken(userDetails))
                .thenReturn("test-jwt-token");

        AuthResponse response = authService.login(request);

        assertEquals(0, user.getFailedLoginAttempts());
        assertNull(user.getLockedUntil());
        assertEquals("test-jwt-token", response.token());

        verify(userRepository).saveAndFlush(user);
    }
    @Test
    void shouldResetFailedAttemptsAfterSuccessfulLogin() {

        LoginRequest request = new LoginRequest(
                "patient@gmail.com",
                "Password123"
        );

        User user = new User();
        user.setEmail("patient@gmail.com");
        user.setPassword("encoded-password");
        user.setRole(Role.PATIENT);
        user.setActive(true);
        user.setFailedLoginAttempts(3);

        UserDetails userDetails = mock(UserDetails.class);

        when(userRepository.findByEmailWithLock("patient@gmail.com"))
                .thenReturn(Optional.of(user));

        when(passwordEncoder.matches("Password123", "encoded-password"))
                .thenReturn(true);

        when(userDetailsService.loadUserByUsername("patient@gmail.com"))
                .thenReturn(userDetails);

        when(jwtService.generateToken(userDetails))
                .thenReturn("test-jwt-token");

        authService.login(request);

        assertEquals(0, user.getFailedLoginAttempts());
        assertNull(user.getLockedUntil());

        verify(userRepository).saveAndFlush(user);
    }
}
