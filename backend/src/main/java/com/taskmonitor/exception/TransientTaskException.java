package com.taskmonitor.exception;

public class TransientTaskException extends RuntimeException {
    private final String errorCode;

    public TransientTaskException(String errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    public String getErrorCode() {
        return errorCode;
    }
}
