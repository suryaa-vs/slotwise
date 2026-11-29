
package com.suryaa.slotwise.security;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import com.suryaa.slotwise.dto.CreateStaffRequest;
import com.suryaa.slotwise.service.AuthService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import com.suryaa.slotwise.dto.LoginRequest;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import org.springframework.test.context.ActiveProfiles;
@SpringBootTest(properties = {
        "app.jwt.secret=VGhpc0lzQURldmVsb3BtZW50T25seVNlY3JldEtleUZvclNsb3RXaXNl",
        "app.jwt.expiration=86400000"
})
@ActiveProfiles("test")
@AutoConfigureMockMvc
class SecurityIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private CustomUserDetailsService userDetailsService;

    @MockitoBean
    private AuthService authService;

    private String patientToken;
    private String adminToken;

    private final String requestJson = """
        {
            "fullName": "Test Staff",
            "email": "staff@example.com",
            "password": "StrongPassword123"
        }
        """;

    @BeforeEach
    void setUp() {

        UserDetails patient = User.withUsername("patient@example.com")
                .password("password")
                .authorities("ROLE_PATIENT")
                .build();

        UserDetails admin = User.withUsername("admin@example.com")
                .password("password")
                .authorities("ROLE_ADMIN")
                .build();

        when(userDetailsService.loadUserByUsername("patient@example.com"))
                .thenReturn(patient);

        when(userDetailsService.loadUserByUsername("admin@example.com"))
                .thenReturn(admin);

        patientToken = jwtService.generateToken(patient);
        adminToken = jwtService.generateToken(admin);

        when(authService.createStaff(any(CreateStaffRequest.class)))
                .thenReturn(null);
    }

    @Test
    void createStaff_withoutToken_shouldReturn401() throws Exception {

        mockMvc.perform(post("/api/auth/staff")
                        .contentType(MediaType.APPLICATION_JSON)
                .content(requestJson))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void createStaff_withInvalidToken_shouldReturn401() throws Exception {

        mockMvc.perform(post("/api/auth/staff")
                        .header("Authorization", "Bearer invalid.token.value")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void createStaff_withPatientToken_shouldReturn403() throws Exception {

        mockMvc.perform(post("/api/auth/staff")
                        .header("Authorization", "Bearer " + patientToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson))
                .andExpect(status().isForbidden());

        verify(authService, never())
                .createStaff(any(CreateStaffRequest.class));
    }

    @Test
    void createStaff_withAdminToken_shouldReturn201() throws Exception {

        mockMvc.perform(post("/api/auth/staff")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson))
                .andExpect(status().isCreated());

        verify(authService).createStaff(any(CreateStaffRequest.class));
    }

    @Test
    void getAppointments_withoutToken_shouldReturn401() throws Exception {

        mockMvc.perform(get("/api/appointments/my"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void getAppointments_withInvalidToken_shouldReturn401() throws Exception {

        mockMvc.perform(get("/api/appointments/my")
                        .header("Authorization", "Bearer invalid.token.value"))
                .andExpect(status().isUnauthorized());
    }


    @Test
    void login_withWrongPassword_shouldReturn401() throws Exception {

        when(authService.login(any(LoginRequest.class)))
                .thenThrow(
                        new org.springframework.security.authentication.BadCredentialsException(
                                "Bad credentials"
                        )
                );

        String loginJson = """
        {
            "email": "patient@example.com",
            "password": "WrongPassword123"
        }
        """;

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginJson))
                .andExpect(status().isUnauthorized());
    }


    @Test
    void login_withMalformedJson_shouldReturn400() throws Exception {

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ invalid json }"))
                .andExpect(status().isBadRequest());
    }


    @Test
    void unknownEndpoint_withValidToken_shouldReturn404() throws Exception {

        mockMvc.perform(get("/api/unknown-endpoint")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNotFound());
    }


}
