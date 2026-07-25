package com.togsyn.tech.exception;

import com.togsyn.tech.dto.ErrorResponse;

import jakarta.servlet.http.HttpServletRequest;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GlobalExceptionHandlerTest {

    @Mock
    private HttpServletRequest request;

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @BeforeEach
    void setUp() {
        when(request.getRequestURI()).thenReturn("/api/some-endpoint");
        MDC.put("traceId", "trace-123");
    }

    @AfterEach
    void tearDown() {
        MDC.clear();
    }

    @Test
    void handleUserNotFound_ShouldReturn404_WithCorrectErrorCode() {
        UserNotFoundException ex = new UserNotFoundException("User not found");

        ResponseEntity<ErrorResponse> response = handler.handleUserNotFound(ex, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody().getErrorCode()).isEqualTo("USER_NOT_FOUND");
        assertThat(response.getBody().getMessage()).isEqualTo("User not found");
        assertThat(response.getBody().getPath()).isEqualTo("/api/some-endpoint");
        assertThat(response.getBody().getTraceId()).isEqualTo("trace-123");
        assertThat(response.getBody().getTimestamp()).isNotNull();
    }

    @Test
    void handleException_ShouldReturn500_WithGenericMessage() {
        Exception ex = new RuntimeException("something exploded internally");

        ResponseEntity<ErrorResponse> response = handler.handleException(ex, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody().getErrorCode()).isEqualTo("INTERNAL_SERVER_ERROR");
        // Deliberately generic - shouldn't leak the raw exception message to the client
        assertThat(response.getBody().getMessage()).isEqualTo("Something went wrong");
        assertThat(response.getBody().getPath()).isEqualTo("/api/some-endpoint");
    }

    @Test
    void handleInsufficientBalance_ShouldReturn400_WithCorrectErrorCode() {
        InsufficientBalanceException ex = new InsufficientBalanceException("Need at least ₹10");

        ResponseEntity<ErrorResponse> response = handler.handleInsufficientBalance(ex, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody().getErrorCode()).isEqualTo("INSUFFICIENT_BALANCE");
        assertThat(response.getBody().getMessage()).isEqualTo("Need at least ₹10");
    }

    @Test
    void handleWalletNotFound_ShouldReturn404_WithCorrectErrorCode() {
        WalletNotFoundException ex = new WalletNotFoundException("Wallet not found");

        ResponseEntity<ErrorResponse> response = handler.handleWalletNotFound(ex, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody().getErrorCode()).isEqualTo("WALLET_NOT_FOUND");
        assertThat(response.getBody().getMessage()).isEqualTo("Wallet not found");
    }

    @Test
    void handleUserAlreadyExists_ShouldReturn400_WithCorrectErrorCode() {
        UserAlreadyExistsException ex = new UserAlreadyExistsException("Email already exists");

        ResponseEntity<ErrorResponse> response = handler.handleUserAlreadyExists(ex, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody().getErrorCode()).isEqualTo("USER_ALREADY_EXISTS");
        assertThat(response.getBody().getMessage()).isEqualTo("Email already exists");
    }

    @Test
    void handleNotificationNotFound_ShouldReturn404_WithCorrectErrorCode() {
        NotificationNotFoundException ex = new NotificationNotFoundException("Notification not found");

        ResponseEntity<ErrorResponse> response = handler.handleNotificationNotFound(ex, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody().getErrorCode()).isEqualTo("NOTIFICATION_NOT_FOUND");
        assertThat(response.getBody().getMessage()).isEqualTo("Notification not found");
    }

    @Test
    void handleUserNotFound_ShouldReturnNullTraceId_WhenMdcHasNoTraceId() {
        MDC.clear(); // simulate a request that never passed through TraceFilter
        UserNotFoundException ex = new UserNotFoundException("User not found");

        ResponseEntity<ErrorResponse> response = handler.handleUserNotFound(ex, request);

        assertThat(response.getBody().getTraceId()).isNull();
    }
}