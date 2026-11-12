package com.togsyn.tech.exception;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.MDC;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import com.togsyn.tech.dto.ErrorResponse;

import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger logger = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidation(MethodArgumentNotValidException ex, HttpServletRequest request) {
        StringBuilder errors = new StringBuilder();
        for (FieldError fieldError : ex.getBindingResult().getFieldErrors()) {
            errors.append(fieldError.getField()).append(": ").append(fieldError.getDefaultMessage()).append("; ");
        }
        ErrorResponse error = new ErrorResponse();
        error.setTimestamp(LocalDateTime.now().toString());
        error.setErrorCode("VALIDATION_FAILED");
        error.setMessage(errors.toString());
        error.setPath(request.getRequestURI());
        error.setTraceId(MDC.get("traceId"));
        return ResponseEntity.badRequest().body(error);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorResponse> handleDataIntegrity(DataIntegrityViolationException ex, HttpServletRequest request) {
        logger.error("HandleDataIntegrity :: {}", ex.getMessage());
        ErrorResponse error = new ErrorResponse();
        error.setTimestamp(LocalDateTime.now().toString());
        error.setErrorCode("DATA_INTEGRITY_VIOLATION");
        error.setMessage("Duplicate or invalid data detected.");
        error.setPath(request.getRequestURI());
        error.setTraceId(MDC.get("traceId"));
        return ResponseEntity.status(HttpStatus.CONFLICT).body(error);
    }

    @ExceptionHandler(CountryNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleCountryNotFound(CountryNotFoundException ex, HttpServletRequest request) {
        ErrorResponse error = new ErrorResponse();
        error.setTimestamp(LocalDateTime.now().toString());
        error.setErrorCode("COUNTRY_NOT_FOUND");
        error.setMessage(ex.getMessage());
        error.setPath(request.getRequestURI());
        error.setTraceId(MDC.get("traceId"));
        return ResponseEntity.badRequest().body(error);
    }

    @ExceptionHandler(RoleNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleRoleNotFound(RoleNotFoundException ex, HttpServletRequest request) {
        ErrorResponse error = new ErrorResponse();
        error.setTimestamp(LocalDateTime.now().toString());
        error.setErrorCode("ROLE_NOT_FOUND");
        error.setMessage("One or more selected roles are invalid.");
        error.setPath(request.getRequestURI());
        error.setTraceId(MDC.get("traceId"));
        return ResponseEntity.badRequest().body(error);
    }

    @ExceptionHandler(UserNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleUserNotFound(UserNotFoundException ex, HttpServletRequest request) {
        logger.error(" HandleUserNotFound :: {}", ex.getMessage());
        ErrorResponse error = new ErrorResponse();
        error.setTimestamp(LocalDateTime.now().toString());
        error.setErrorCode("USER_NOT_FOUND");
        error.setMessage(ex.getMessage());
        error.setPath(request.getRequestURI());
        error.setTraceId(MDC.get("traceId"));
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(error);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleException(Exception ex, HttpServletRequest request) {
        // Keep intentional framework HTTP failures out of the unexpected-error path.
        if (ex instanceof org.springframework.web.ErrorResponse httpError) {
            return httpStatusResponse(httpError.getStatusCode(), httpError.getHeaders(), request);
        }
        ResponseStatus responseStatus = AnnotatedElementUtils.findMergedAnnotation(ex.getClass(), ResponseStatus.class);
        if (responseStatus != null) {
            return httpStatusResponse(responseStatus.code(), HttpHeaders.EMPTY, request);
        }
        logger.error("HandleException :: Unexpected exception occured", ex);
        ErrorResponse error = new ErrorResponse();
        error.setTimestamp(LocalDateTime.now().toString());
        error.setErrorCode("INTERNAL_SERVER_ERROR");
        error.setMessage("Something went wrong");
        error.setPath(request.getRequestURI());
        error.setTraceId(MDC.get("traceId"));
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(error);
    }

    private ResponseEntity<ErrorResponse> httpStatusResponse(HttpStatusCode status, HttpHeaders headers, HttpServletRequest request) {
        HttpStatus standardStatus = HttpStatus.resolve(status.value());
        ErrorResponse error = new ErrorResponse();
        error.setTimestamp(LocalDateTime.now().toString());
        error.setErrorCode(standardStatus == null ? "HTTP_ERROR" : standardStatus.name());
        error.setMessage(standardStatus == null ? "Request could not be completed" : standardStatus.getReasonPhrase());
        error.setPath(request.getRequestURI());
        error.setTraceId(MDC.get("traceId"));
        return ResponseEntity.status(status).headers(headers).body(error);
    }

    @ExceptionHandler(InsufficientBalanceException.class)
    public ResponseEntity<ErrorResponse> handleInsufficientBalance(InsufficientBalanceException ex, HttpServletRequest request) {
        logger.error("HandleInsufficientBalance :: {}", ex.getMessage());
        ErrorResponse error = new ErrorResponse();
        error.setTimestamp(LocalDateTime.now().toString());
        error.setErrorCode("INSUFFICIENT_BALANCE");
        error.setMessage(ex.getMessage());
        error.setPath(request.getRequestURI());
        error.setTraceId(MDC.get("traceId"));
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(error);
    }

    @ExceptionHandler(WalletNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleWalletNotFound(WalletNotFoundException ex, HttpServletRequest request) {
        logger.error("HandleWalletNotFound :: {}", ex.getMessage());
        ErrorResponse error = new ErrorResponse();
        error.setTimestamp(LocalDateTime.now().toString());
        error.setErrorCode("WALLET_NOT_FOUND");
        error.setMessage(ex.getMessage());
        error.setPath(request.getRequestURI());
        error.setTraceId(MDC.get("traceId"));
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(error);
    }

    @ExceptionHandler(UserAlreadyExistsException.class)
    public ResponseEntity<ErrorResponse> handleUserAlreadyExists(UserAlreadyExistsException ex, HttpServletRequest request) {
        logger.error("HandleUserAlreadyExists :: {}", ex.getMessage());
        ErrorResponse error = new ErrorResponse();
        error.setTimestamp(LocalDateTime.now().toString());
        error.setErrorCode("USER_ALREADY_EXISTS");
        error.setMessage(ex.getMessage());
        error.setPath(request.getRequestURI());
        error.setTraceId(MDC.get("traceId"));
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(error);
    }

    @ExceptionHandler(NotificationNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleNotificationNotFound(NotificationNotFoundException ex, HttpServletRequest request) {
        logger.error("HandleNotificationNotFound :: {}", ex.getMessage());
        ErrorResponse error = new ErrorResponse();
        error.setTimestamp(LocalDateTime.now().toString());
        error.setErrorCode("NOTIFICATION_NOT_FOUND");
        error.setMessage(ex.getMessage());
        error.setPath(request.getRequestURI());
        error.setTraceId(MDC.get("traceId"));
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(error);
    }

    @ExceptionHandler(KeycloakException.class)
    public ResponseEntity<ErrorResponse> handleKeycloakException(KeycloakException ex, HttpServletRequest request) {
        logger.error("HandleKeycloakException :: {}", ex.getMessage(), ex);
        ErrorResponse error = new ErrorResponse();
        error.setTimestamp(LocalDateTime.now().toString());
        error.setErrorCode("KEYCLOAK_ERROR");
        error.setMessage("Something went wrong processing your request. Please try again later.");
        error.setPath(request.getRequestURI());
        error.setTraceId(MDC.get("traceId"));
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(error);
    }

    @ExceptionHandler(KeycloakProvisioningException.class)
    public ResponseEntity<ErrorResponse> handleKeycloakProvisioning(KeycloakProvisioningException ex, HttpServletRequest request) {
        // Previously fell through to the generic Exception handler with an
        // undifferentiated "Something went wrong" — this is almost always
        // either a transient identity-provider failure or (most commonly)
        // a stale Keycloak user left behind by a prior failed signup whose
        // compensating delete also failed. Both are worth a distinct code
        // so the frontend/support can tell it apart from a real server bug.
        logger.error("HandleKeycloakProvisioning :: {}", ex.getMessage(), ex);
        ErrorResponse error = new ErrorResponse();
        error.setTimestamp(LocalDateTime.now().toString());
        error.setErrorCode("SIGNUP_PROVISIONING_FAILED");
        error.setMessage("We couldn't complete your registration. If this keeps happening with the " +
                "same email, please contact support.");
        error.setPath(request.getRequestURI());
        error.setTraceId(MDC.get("traceId"));
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(error);
    }

    @ExceptionHandler(RateLimitExceededException.class)
    public ResponseEntity<ErrorResponse> handleRateLimitExceeded(RateLimitExceededException ex, HttpServletRequest request) {
        logger.warn("HandleRateLimitExceeded :: {}", ex.getMessage());
        ErrorResponse error = new ErrorResponse();
        error.setTimestamp(LocalDateTime.now().toString());
        error.setErrorCode("RATE_LIMIT_EXCEEDED");
        error.setMessage(ex.getMessage());
        error.setPath(request.getRequestURI());
        error.setTraceId(MDC.get("traceId"));
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).body(error);
    }

    @ExceptionHandler(AccountDeletedException.class)
    public ResponseEntity<ErrorResponse> handleAccountDeleted(AccountDeletedException ex, HttpServletRequest request) {
        logger.warn("HandleAccountDeleted :: {}", ex.getMessage());
        ErrorResponse error = new ErrorResponse();
        error.setTimestamp(LocalDateTime.now().toString());
        error.setErrorCode("ACCOUNT_DELETED");
        error.setMessage("This account no longer exists. Please sign up to create a new account.");
        error.setPath(request.getRequestURI());
        error.setTraceId(MDC.get("traceId"));
        return ResponseEntity.status(HttpStatus.GONE).body(error);
    }

    @ExceptionHandler(InvalidRequestException.class)
    public ResponseEntity<ErrorResponse> handleInvalidRequest(InvalidRequestException ex, HttpServletRequest request) {
        logger.warn("HandleInvalidRequest :: {}", ex.getMessage());
        ErrorResponse error = new ErrorResponse();
        error.setTimestamp(LocalDateTime.now().toString());
        error.setErrorCode("INVALID_REQUEST");
        error.setMessage(ex.getMessage());
        error.setPath(request.getRequestURI());
        error.setTraceId(MDC.get("traceId"));
        return ResponseEntity.badRequest().body(error);
    }

    @ExceptionHandler(ProfileNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleProfileNotFound(ProfileNotFoundException ex, HttpServletRequest request) {
        logger.warn("HandleProfileNotFound :: {}", ex.getMessage());
        ErrorResponse error = new ErrorResponse();
        error.setTimestamp(LocalDateTime.now().toString());
        error.setErrorCode("PROFILE_NOT_FOUND");
        error.setMessage(ex.getMessage());
        error.setPath(request.getRequestURI());
        error.setTraceId(MDC.get("traceId"));
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(error);
    }

    @ExceptionHandler(UnauthorizedAccessException.class)
    public ResponseEntity<ErrorResponse> handleUnauthorizedAccess(UnauthorizedAccessException ex, HttpServletRequest request) {
        // WARN, not ERROR — this is a security control blocking an
        // unauthorized attempt, not an application bug.
        logger.warn("HandleUnauthorizedAccess :: {}", ex.getMessage());
        ErrorResponse error = new ErrorResponse();
        error.setTimestamp(LocalDateTime.now().toString());
        error.setErrorCode("UNAUTHORIZED_ACCESS");
        error.setMessage("You are not authorized to perform this action.");
        error.setPath(request.getRequestURI());
        error.setTraceId(MDC.get("traceId"));
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(error);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ErrorResponse> handleIllegalArgument(IllegalArgumentException ex, HttpServletRequest request) {
        logger.warn("HandleIllegalArgument :: {}", ex.getMessage());
        ErrorResponse error = new ErrorResponse();
        error.setTimestamp(LocalDateTime.now().toString());
        error.setErrorCode("INVALID_REQUEST");
        error.setMessage(ex.getMessage());
        error.setPath(request.getRequestURI());
        error.setTraceId(MDC.get("traceId"));
        return ResponseEntity.badRequest().body(error);
    }

    @ExceptionHandler(SkillNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleSkillNotFound(SkillNotFoundException ex, HttpServletRequest request) {
        logger.warn("HandleSkillNotFound :: {}", ex.getMessage());
        ErrorResponse error = new ErrorResponse();
        error.setTimestamp(LocalDateTime.now().toString());
        error.setErrorCode("SKILL_NOT_FOUND");
        error.setMessage(ex.getMessage());
        error.setPath(request.getRequestURI());
        error.setTraceId(MDC.get("traceId"));
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(error);
    }

    @ExceptionHandler(JobNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleJobNotFound(JobNotFoundException ex, HttpServletRequest request) {
        logger.warn("HandleJobNotFound :: {}", ex.getMessage());
        ErrorResponse error = new ErrorResponse();
        error.setTimestamp(LocalDateTime.now().toString());
        error.setErrorCode("JOB_NOT_FOUND");
        error.setMessage(ex.getMessage());
        error.setPath(request.getRequestURI());
        error.setTraceId(MDC.get("traceId"));
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(error);
    }

    @ExceptionHandler(QualificationNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleQualificationNotFound(QualificationNotFoundException ex, HttpServletRequest request) {
        logger.warn("HandleQualificationNotFound :: {}", ex.getMessage());
        ErrorResponse error = new ErrorResponse();
        error.setTimestamp(LocalDateTime.now().toString());
        error.setErrorCode("QUALIFICATION_NOT_FOUND");
        error.setMessage(ex.getMessage());
        error.setPath(request.getRequestURI());
        error.setTraceId(MDC.get("traceId"));
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(error);
    }

    @ExceptionHandler(QuizNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleQuizNotFound(QuizNotFoundException ex, HttpServletRequest request) {
        logger.warn("HandleQuizNotFound :: {}", ex.getMessage());
        ErrorResponse error = new ErrorResponse();
        error.setTimestamp(LocalDateTime.now().toString());
        error.setErrorCode("QUIZ_NOT_FOUND");
        error.setMessage(ex.getMessage());
        error.setPath(request.getRequestURI());
        error.setTraceId(MDC.get("traceId"));
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(error);
    }

    @ExceptionHandler(AttemptNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleAttemptNotFound(AttemptNotFoundException ex, HttpServletRequest request) {
        logger.warn("HandleAttemptNotFound :: {}", ex.getMessage());
        ErrorResponse error = new ErrorResponse();
        error.setTimestamp(LocalDateTime.now().toString());
        error.setErrorCode("ATTEMPT_NOT_FOUND");
        error.setMessage(ex.getMessage());
        error.setPath(request.getRequestURI());
        error.setTraceId(MDC.get("traceId"));
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(error);
    }

    @ExceptionHandler(AttemptExpiredException.class)
    public ResponseEntity<ErrorResponse> handleAttemptExpired(AttemptExpiredException ex, HttpServletRequest request) {
        // WARN, not ERROR -- a candidate running past their own deadline is
        // expected behavior the server correctly rejected, not a bug.
        logger.warn("HandleAttemptExpired :: {}", ex.getMessage());
        ErrorResponse error = new ErrorResponse();
        error.setTimestamp(LocalDateTime.now().toString());
        error.setErrorCode("ATTEMPT_EXPIRED");
        error.setMessage(ex.getMessage());
        error.setPath(request.getRequestURI());
        error.setTraceId(MDC.get("traceId"));
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(error);
    }

    @ExceptionHandler(QuizAlreadyAttemptedException.class)
    public ResponseEntity<ErrorResponse> handleQuizAlreadyAttempted(QuizAlreadyAttemptedException ex, HttpServletRequest request) {
        logger.warn("HandleQuizAlreadyAttempted :: {}", ex.getMessage());
        ErrorResponse error = new ErrorResponse();
        error.setTimestamp(LocalDateTime.now().toString());
        error.setErrorCode("QUIZ_ALREADY_ATTEMPTED");
        error.setMessage(ex.getMessage());
        error.setPath(request.getRequestURI());
        error.setTraceId(MDC.get("traceId"));
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(error);
    }

    @ExceptionHandler(PaymentVerificationException.class)
    public ResponseEntity<ErrorResponse> handlePaymentVerification(PaymentVerificationException ex, HttpServletRequest request) {
        ErrorResponse error = new ErrorResponse();
        error.setTimestamp(LocalDateTime.now().toString());
        error.setErrorCode("PAYMENT_PROCESSING_ERROR");
        error.setMessage("We are unable to complete the payment request at the moment. If your payment was deducted, the amount will either be credited to your wallet or refunded automatically. No action is required from your side at this time.");
        error.setPath(request.getRequestURI());
        error.setTraceId(MDC.get("traceId"));
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(error);
    }

}

