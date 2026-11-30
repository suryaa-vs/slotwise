
package com.suryaa.slotwise.service;

import com.suryaa.slotwise.dto.AuthResponse;
import com.suryaa.slotwise.dto.CreateStaffRequest;
import com.suryaa.slotwise.dto.LoginRequest;
import com.suryaa.slotwise.dto.RegisterRequest;
import com.suryaa.slotwise.dto.UserResponse;
import com.suryaa.slotwise.entity.Role;
import com.suryaa.slotwise.entity.User;
import com.suryaa.slotwise.exception.BusinessException;
import com.suryaa.slotwise.repository.UserRepository;
import com.suryaa.slotwise.security.CustomUserDetailsService;
import com.suryaa.slotwise.security.JwtService;

import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final CustomUserDetailsService userDetailsService;
    private final JwtService jwtService;
    private final Clock clock;

    public AuthService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            CustomUserDetailsService userDetailsService,
            JwtService jwtService,
            Clock clock) {

        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.userDetailsService = userDetailsService;
        this.jwtService = jwtService;
        this.clock = clock;
    }

    @Transactional
    public UserResponse register(RegisterRequest request) {

        String email = request.email().trim().toLowerCase();

        if (userRepository.existsByEmail(email)) {
            throw new BusinessException(
                    "Email is already registered");
        }

        User user = new User();

        user.setFullName(request.fullName().trim());
        user.setEmail(email);
        user.setPassword(passwordEncoder.encode(request.password()));
        user.setRole(Role.PATIENT);
        user.setActive(true);

        User savedUser = userRepository.save(user);

        return new UserResponse(
                savedUser.getId(),
                savedUser.getFullName(),
                savedUser.getEmail(),
                savedUser.getRole(),
                savedUser.isActive()
        );
    }

    @Transactional(noRollbackFor = BadCredentialsException.class)
    public AuthResponse login(LoginRequest request) {

        String email = request.email().trim().toLowerCase();
        LocalDateTime now = LocalDateTime.now(clock);

        User user = userRepository.findByEmailWithLock(email)
                .orElseThrow(() ->
                        new BadCredentialsException(
                                "Invalid email or password"));

        if (!user.isActive()) {
            throw new BadCredentialsException(
                    "Invalid email or password");
        }

        if (user.getLockedUntil() != null) {

            if (user.getLockedUntil().isAfter(now)) {
                throw new BadCredentialsException(
                        "Invalid email or password");
            }

            // Reset attempts after lockout expires.
            user.setLockedUntil(null);
            user.setFailedLoginAttempts(0);
        }

        if (!passwordEncoder.matches(
                request.password(),
                user.getPassword())) {

            int attempts = user.getFailedLoginAttempts() + 1;
            user.setFailedLoginAttempts(attempts);

            if (attempts >= 5) {
                user.setLockedUntil(now.plusMinutes(15));
                user.setFailedLoginAttempts(0);
            }

            userRepository.saveAndFlush(user);

            throw new BadCredentialsException(
                    "Invalid email or password");
        }

        // Reset failed attempts after successful login.
        user.setFailedLoginAttempts(0);
        user.setLockedUntil(null);

        userRepository.saveAndFlush(user);

        UserDetails userDetails =
                userDetailsService.loadUserByUsername(email);

        String token = jwtService.generateToken(userDetails);

        return new AuthResponse(
                "Login successful",
                token,
                "Bearer"
        );
    }

    @Transactional
    public UserResponse createStaff(CreateStaffRequest request) {

        String email = request.email().trim().toLowerCase();

        if (userRepository.existsByEmail(email)) {
            throw new BusinessException(
                    "Email is already registered");
        }

        User staff = new User();

        staff.setFullName(request.fullName().trim());
        staff.setEmail(email);
        staff.setPassword(passwordEncoder.encode(request.password()));
        staff.setRole(Role.STAFF);
        staff.setActive(true);

        User savedStaff = userRepository.save(staff);

        return new UserResponse(
                savedStaff.getId(),
                savedStaff.getFullName(),
                savedStaff.getEmail(),
                savedStaff.getRole(),
                savedStaff.isActive()
        );
    }
}
