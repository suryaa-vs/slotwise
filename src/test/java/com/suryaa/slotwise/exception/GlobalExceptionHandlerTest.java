
package com.suryaa.slotwise.exception;

import com.suryaa.slotwise.dto.ApiErrorResponse;
import com.suryaa.slotwise.entity.Appointment;

import jakarta.servlet.http.HttpServletRequest;

import org.junit.jupiter.api.Test;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.http.ResponseEntity;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler =
            new GlobalExceptionHandler();

    @Test
    void optimisticLockFailureShouldReturn409() {

        HttpServletRequest request = request();

        ResponseEntity<ApiErrorResponse> response =
                handler.handleConcurrencyFailure(
                        new ObjectOptimisticLockingFailureException(
                                Appointment.class,
                                42L
                        ),
                        request
                );

        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
        assertEquals(409, response.getBody().status());

        assertEquals(
                "This record was modified by another request. Please retry.",
                response.getBody().message()
        );
    }

    @Test
    void pessimisticLockFailureShouldReturn409() {

        HttpServletRequest request = request();

        ResponseEntity<ApiErrorResponse> response =
                handler.handleConcurrencyFailure(
                        new PessimisticLockingFailureException(
                                "Lock wait timeout"
                        ),
                        request
                );

        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
        assertEquals(409, response.getBody().status());
    }

    private MockHttpServletRequest request() {

        MockHttpServletRequest request =
                new MockHttpServletRequest();

        request.setRequestURI(
                "/api/appointments/42/reschedule"
        );

        return request;
    }
}
