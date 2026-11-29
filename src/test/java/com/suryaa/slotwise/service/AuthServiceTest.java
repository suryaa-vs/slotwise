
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
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private AuthenticationManager authenticationManager;

    @Mock
    private CustomUserDetailsService userDetailsService;

    @Mock
    private JwtService jwtService;

    @InjectMocks
    private AuthService authService;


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

        UserDetails userDetails = mock(UserDetails.class);

        when(userDetailsService.loadUserByUsername("patient@gmail.com"))
                .thenReturn(userDetails);

        when(jwtService.generateToken(userDetails))
                .thenReturn("test-jwt-token");

        AuthResponse response = authService.login(request);

        verify(authenticationManager).authenticate(
                any(UsernamePasswordAuthenticationToken.class)
        );

        verify(userDetailsService)
                .loadUserByUsername("patient@gmail.com");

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

        when(authenticationManager.authenticate(
                any(UsernamePasswordAuthenticationToken.class)
        )).thenThrow(new RuntimeException("Authentication failed"));

        assertThrows(
                RuntimeException.class,
                () -> authService.login(request)
        );

        verifyNoInteractions(jwtService);
        verify(userDetailsService, never())
                .loadUserByUsername(anyString());
    }
}
