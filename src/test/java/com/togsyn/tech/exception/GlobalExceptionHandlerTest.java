package com.togsyn.tech.exception;

import com.togsyn.tech.dto.ErrorResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.HttpRequestMethodNotSupportedException;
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
        MDC.clear();
        UserNotFoundException ex = new UserNotFoundException("User not found");
        ResponseEntity<ErrorResponse> response = handler.handleUserNotFound(ex, request);
        assertThat(response.getBody().getTraceId()).isNull();
    }

    @ParameterizedTest
    @ValueSource(ints = {401, 403, 404, 405, 409, 429, 503, 499})
    void intentionalHttpStatusesAreNotConvertedTo500(int status) {
        ResponseStatusException ex = new ResponseStatusException(org.springframework.http.HttpStatusCode.valueOf(status), "sensitive diagnostic detail");
        ResponseEntity<ErrorResponse> response = handler.handleException(ex, request);
        assertThat(response.getStatusCode().value()).isEqualTo(status);
        assertThat(response.getBody().getMessage()).doesNotContain("sensitive diagnostic detail");
        assertThat(response.getBody().getPath()).isEqualTo("/api/some-endpoint");
        assertThat(response.getBody().getTraceId()).isEqualTo("trace-123");
        assertThat(response.getBody().getTimestamp()).isNotBlank();
    }

    @Test
    void frameworkMethodRejectionPreserves405AndAllowHeader() {
        var ex = new HttpRequestMethodNotSupportedException("POST", java.util.List.of("GET"));
        ResponseEntity<ErrorResponse> response = handler.handleException(ex, request);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.METHOD_NOT_ALLOWED);
        assertThat(response.getHeaders().getFirst("Allow")).isEqualTo("GET");
        assertThat(response.getBody().getErrorCode()).isEqualTo("METHOD_NOT_ALLOWED");
    }

    @Test
    void frameworkErrorResponseExceptionPreservesStatusAndRetryHeader() {
        var ex = new org.springframework.web.ErrorResponseException(HttpStatus.TOO_MANY_REQUESTS);
        ex.getHeaders().set("Retry-After", "30");
        ResponseEntity<ErrorResponse> response = handler.handleException(ex, request);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
        assertThat(response.getHeaders().getFirst("Retry-After")).isEqualTo("30");
    }

    @Test
    void annotatedIntentionalExceptionPreservesItsStatus() {
        ResponseEntity<ErrorResponse> response = handler.handleException(new RetiredResource(), request);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.GONE);
        assertThat(response.getBody().getErrorCode()).isEqualTo("GONE");
    }

    @ResponseStatus(HttpStatus.GONE)
    private static class RetiredResource extends RuntimeException { }
}