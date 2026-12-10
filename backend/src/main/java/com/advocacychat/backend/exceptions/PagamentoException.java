package com.advocacychat.backend.exceptions;

import org.springframework.http.HttpStatus;

public class PagamentoException extends RuntimeException {

    private final HttpStatus status;
    private final String code;
    private final String details;

    public PagamentoException(String message, String code, String details, HttpStatus status) {
        super(message);
        this.code = code;
        this.details = details;
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getCode() {
        return code;
    }

    public String getDetails() {
        return details;
    }
}
