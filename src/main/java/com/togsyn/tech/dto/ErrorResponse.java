package com.togsyn.tech.dto;

import lombok.Data;

@Data
public class ErrorResponse {

    private String timestamp;
    private String errorCode;
    private String message;
    private String path;
    private String traceId;

}