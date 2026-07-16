package com.togsyn.tech.dto;

public class ErrorResponse {

    private String timestamp;
    private String errorCode;
    private String message;
    private String path;
    private String traceId;

    public ErrorResponse() {
    }

    public ErrorResponse(String timestamp,
                         String errorCode,
                         String message,
                         String path,
                         String traceId) {
        this.timestamp = timestamp;
        this.errorCode = errorCode;
        this.message = message;
        this.path = path;
        this.traceId = traceId;
    }

    public String getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(String timestamp) {
        this.timestamp = timestamp;
    }

    public String getErrorCode() {
        return errorCode;
    }

    public void setErrorCode(String errorCode) {
        this.errorCode = errorCode;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public String getPath() {
        return path;
    }

    public void setPath(String path) {
        this.path = path;
    }

    public String getTraceId() {
        return traceId;
    }

    public void setTraceId(String traceId) {
        this.traceId = traceId;
    }
}