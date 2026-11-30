
package com.suryaa.slotwise.controller;

import com.suryaa.slotwise.dto.AppointmentResponse;
import com.suryaa.slotwise.dto.CreateAppointmentRequest;
import com.suryaa.slotwise.dto.RescheduleAppointmentRequest;
import com.suryaa.slotwise.entity.AppointmentStatus;
import com.suryaa.slotwise.security.CustomUserDetailsService;
import com.suryaa.slotwise.security.JwtService;
import com.suryaa.slotwise.service.AppointmentService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Collections;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "app.jwt.secret=VGhpc0lzQURldmVsb3BtZW50T25seVNlY3JldEtleUZvclNsb3RXaXNl",
        "app.jwt.expiration=86400000"
})
@ActiveProfiles("test")
@AutoConfigureMockMvc
class AppointmentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private CustomUserDetailsService userDetailsService;

    @MockitoBean
    private AppointmentService appointmentService;

    private String patientToken;
    private String staffToken;

    private static final String PATIENT_EMAIL = "patient@example.com";

    @BeforeEach
    void setUp() {

        UserDetails patient = User.withUsername(PATIENT_EMAIL)
                .password("password")
                .authorities("ROLE_PATIENT")
                .build();

        UserDetails staff = User.withUsername("staff@example.com")
                .password("password")
                .authorities("ROLE_STAFF")
                .build();

        when(userDetailsService.loadUserByUsername(PATIENT_EMAIL))
                .thenReturn(patient);

        when(userDetailsService.loadUserByUsername("staff@example.com"))
                .thenReturn(staff);

        patientToken = jwtService.generateToken(patient);
        staffToken = jwtService.generateToken(staff);
    }

    private AppointmentResponse sampleResponse() {
        return new AppointmentResponse(
                10L,
                1L,
                "Test Patient",
                3L,
                "Test Staff",
                1L,
                "General Consultation",
                LocalDate.now().plusDays(7),
                LocalTime.of(10, 0),
                LocalTime.of(10, 30),
                AppointmentStatus.BOOKED,
                LocalDateTime.now()
        );
    }

    @Test
    void createAppointment_withoutToken_shouldReturn401() throws Exception {

        mockMvc.perform(post("/api/appointments"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void createAppointment_withStaffToken_shouldReturn403() throws Exception {

        mockMvc.perform(post("/api/appointments")
                        .header("Authorization", "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "staffId": 3,
                                  "serviceId": 1,
                                  "appointmentDate": "2026-12-10",
                                  "startTime": "10:00:00"
                                }
                                """))
                .andExpect(status().isForbidden());

        verifyNoInteractions(appointmentService);
    }

    @Test
    void createAppointment_withPatientToken_shouldReturn201() throws Exception {

        when(appointmentService.createAppointment(
                any(CreateAppointmentRequest.class),
                eq(PATIENT_EMAIL)))
                .thenReturn(sampleResponse());

        mockMvc.perform(post("/api/appointments")
                        .header("Authorization", "Bearer " + patientToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "staffId": 3,
                                  "serviceId": 1,
                                  "appointmentDate": "2026-12-10",
                                  "startTime": "10:00:00"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.status").value("BOOKED"));

        verify(appointmentService).createAppointment(
                any(CreateAppointmentRequest.class),
                eq(PATIENT_EMAIL));
    }

    @Test
    void createAppointment_withMissingFields_shouldReturn400() throws Exception {

        mockMvc.perform(post("/api/appointments")
                        .header("Authorization", "Bearer " + patientToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "staffId": 3,
                                  "serviceId": 1
                                }
                                """))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(appointmentService);
    }

    @Test
    void cancelAppointment_withPatientToken_shouldReturn200() throws Exception {

        when(appointmentService.cancelAppointment(10L, PATIENT_EMAIL))
                .thenReturn(sampleResponse());

        mockMvc.perform(patch("/api/appointments/10/cancel")
                        .header("Authorization", "Bearer " + patientToken))
                .andExpect(status().isOk());

        verify(appointmentService)
                .cancelAppointment(10L, PATIENT_EMAIL);
    }

    @Test
    void rescheduleAppointment_withPatientToken_shouldReturn200() throws Exception {

        when(appointmentService.rescheduleAppointment(
                eq(10L),
                any(RescheduleAppointmentRequest.class),
                eq(PATIENT_EMAIL)))
                .thenReturn(sampleResponse());

        mockMvc.perform(patch("/api/appointments/10/reschedule")
                        .header("Authorization", "Bearer " + patientToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "appointmentDate": "2026-12-12",
                                  "startTime": "11:00:00"
                                }
                                """))
                .andExpect(status().isOk());

        verify(appointmentService).rescheduleAppointment(
                eq(10L),
                any(RescheduleAppointmentRequest.class),
                eq(PATIENT_EMAIL));
    }

    @Test
    void getMyAppointments_withoutToken_shouldReturn401() throws Exception {

        mockMvc.perform(get("/api/appointments/my"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void getMyAppointments_shouldUseDefaultPageSize10() throws Exception {

        when(appointmentService.getPatientAppointments(
                eq(PATIENT_EMAIL), any(Pageable.class)))
                .thenReturn(Page.empty());

        mockMvc.perform(get("/api/appointments/my")
                        .header("Authorization", "Bearer " + patientToken))
                .andExpect(status().isOk());

        verify(appointmentService).getPatientAppointments(
                eq(PATIENT_EMAIL),
                argThat(pageable -> pageable.getPageSize() == 10));
    }

    @Test
    void getMyAppointments_shouldLimitPageSizeTo50() throws Exception {

        when(appointmentService.getPatientAppointments(
                eq(PATIENT_EMAIL), any(Pageable.class)))
                .thenReturn(Page.empty());

        mockMvc.perform(get("/api/appointments/my")
                        .param("size", "500")
                        .header("Authorization", "Bearer " + patientToken))
                .andExpect(status().isOk());

        verify(appointmentService).getPatientAppointments(
                eq(PATIENT_EMAIL),
                argThat(pageable -> pageable.getPageSize() == 50));
    }
}
