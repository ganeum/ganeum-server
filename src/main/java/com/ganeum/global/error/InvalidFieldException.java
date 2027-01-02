package com.ganeum.global.error;

import java.util.List;

public class InvalidFieldException extends ApiException {

    private final FieldViolation violation;

    public InvalidFieldException(String field, String message) {
        super(ErrorCode.VALIDATION, message);
        this.violation = new FieldViolation(field, message);
    }

    public List<FieldViolation> getViolations() {
        return List.of(violation);
    }
}
