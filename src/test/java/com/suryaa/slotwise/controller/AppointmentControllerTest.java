
package com.suryaa.slotwise.controller;

import com.suryaa.slotwise.dto.AppointmentResponse;
import com.suryaa.slotwise.dto.CreateAppointmentRequest;
import com.suryaa.slotwise.dto.RescheduleAppointmentRequest;
import com.suryaa.slotwise.service.AppointmentService;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AppointmentControllerTest {

    @Mock
    private AppointmentService appointmentService;

    @Mock
    private Authentication authentication;

    @InjectMocks
    private AppointmentController appointmentController;


    // 1. Create appointment

    @Test
    void createAppointment_shouldReturnCreated() {

        CreateAppointmentRequest request =
                new CreateAppointmentRequest(
                        3L,
                        1L,
                        LocalDate.now().plusDays(7),
                        LocalTime.of(10, 0)
                );

        when(authentication.getName())
                .thenReturn("patient@example.com");

        when(appointmentService.createAppointment(
                request, "patient@example.com"))
                .thenReturn(null);

        ResponseEntity<AppointmentResponse> response =
                appointmentController.createAppointment(
                        request, authentication);

        assertEquals(HttpStatus.CREATED, response.getStatusCode());

        verify(appointmentService).createAppointment(
                request, "patient@example.com");
    }


    // 2. Cancel appointment

    @Test
    void cancelAppointment_shouldReturnOk() {

        when(authentication.getName())
                .thenReturn("patient@example.com");

        when(appointmentService.cancelAppointment(
                10L, "patient@example.com"))
                .thenReturn(null);

        ResponseEntity<AppointmentResponse> response =
                appointmentController.cancelAppointment(
                        10L, authentication);

        assertEquals(HttpStatus.OK, response.getStatusCode());

        verify(appointmentService).cancelAppointment(
                10L, "patient@example.com");
    }


    // 3. Get patient appointments

    @Test
    void getMyAppointments_shouldReturnOk() {

        when(authentication.getName())
                .thenReturn("patient@example.com");

        when(appointmentService.getPatientAppointments(
                "patient@example.com"))
                .thenReturn(List.of());

        ResponseEntity<List<AppointmentResponse>> response =
                appointmentController.getMyAppointments(
                        authentication);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().isEmpty());

        verify(appointmentService).getPatientAppointments(
                "patient@example.com");
    }


    // 4. Reschedule appointment

    @Test
    void rescheduleAppointment_shouldReturnOk() {

        RescheduleAppointmentRequest request =
                new RescheduleAppointmentRequest(
                        LocalDate.now().plusDays(10),
                        LocalTime.of(11, 0)
                );

        when(authentication.getName())
                .thenReturn("patient@example.com");

        when(appointmentService.rescheduleAppointment(
                10L, request, "patient@example.com"))
                .thenReturn(null);

        ResponseEntity<AppointmentResponse> response =
                appointmentController.rescheduleAppointment(
                        10L, request, authentication);

        assertEquals(HttpStatus.OK, response.getStatusCode());

        verify(appointmentService).rescheduleAppointment(
                10L, request, "patient@example.com");
    }
}
