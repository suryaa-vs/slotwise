package com.suryaa.slotwise.exception;

import org.springframework.http.HttpStatus;

public class BusinessException extends RuntimeException {

    private final HttpStatus status;

    public BusinessException(String message) {
        this(message, HttpStatus.CONFLICT);
    }

    public BusinessException(String message, HttpStatus status) {
        super(message);
        this.status = java.util.Objects.requireNonNull(
                status, "status must not be null"
        );
    }

    public HttpStatus getStatus() {
        return status;
    }
}