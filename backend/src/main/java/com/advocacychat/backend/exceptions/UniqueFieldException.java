package com.advocacychat.backend.exceptions;

import java.util.Map;

public class UniqueFieldException extends RuntimeException {
    private final Map<String, String> fieldErrors;

    public UniqueFieldException(String field, String message) {
        super(message);
        this.fieldErrors = Map.of(field, message);
    }

    public UniqueFieldException(Map<String, String> fieldErrors) {
        super("Campos com valores já cadastrados.");
        this.fieldErrors = Map.copyOf(fieldErrors);
    }

    public Map<String, String> getFieldErrors() {
        return fieldErrors;
    }
}
