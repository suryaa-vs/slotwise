package com.suryaa.slotwise.service;

import com.suryaa.slotwise.dto.AuthResponse;
import com.suryaa.slotwise.dto.LoginRequest;
import com.suryaa.slotwise.dto.RegisterRequest;
import com.suryaa.slotwise.dto.UserResponse;
import com.suryaa.slotwise.entity.Role;
import com.suryaa.slotwise.entity.User;
import com.suryaa.slotwise.exception.BusinessException;
import com.suryaa.slotwise.repository.UserRepository;
import com.suryaa.slotwise.security.CustomUserDetailsService;
import com.suryaa.slotwise.security.JwtService;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.suryaa.slotwise.dto.CreateStaffRequest;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final CustomUserDetailsService userDetailsService;
    private final JwtService jwtService;

    public AuthService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            AuthenticationManager authenticationManager,
            CustomUserDetailsService userDetailsService,
            JwtService jwtService) {

        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.userDetailsService = userDetailsService;
        this.jwtService = jwtService;
    }

    @Transactional
    public UserResponse register(RegisterRequest request) {

        String email = request.email().trim().toLowerCase();

        if (userRepository.existsByEmail(email)) {
            throw new BusinessException("Email is already registered");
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

    public AuthResponse login(LoginRequest request) {

        String email = request.email().trim().toLowerCase();

        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(
                        email,
                        request.password()
                )
        );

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
            throw new BusinessException("Email is already registered");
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