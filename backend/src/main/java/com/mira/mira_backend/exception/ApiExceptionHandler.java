package com.mira.mira_backend.exception;

import com.mira.mira_backend.ai.AIProviderException;
import com.mira.mira_backend.dto.ApiErrorResponse;
import com.mira.mira_backend.security.RequestIdFilter;
import com.mira.mira_backend.service.DuplicateEmailException;
import com.mira.mira_backend.service.InvalidCredentialsException;
import com.mira.mira_backend.service.InvalidRegistrationException;
import com.mira.mira_backend.service.UserNotFoundException;
import com.mira.mira_backend.service.ConversationNotFoundException;
import com.mira.mira_backend.service.InvalidRequestException;
import com.mira.mira_backend.service.IdempotencyConflictException;
import com.mira.mira_backend.service.RateLimitExceededException;
import com.mira.mira_backend.service.VersionConflictException;
import com.mira.mira_backend.service.MemoryCandidateNotFoundException;

import jakarta.servlet.http.HttpServletRequest;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;

import java.util.List;

@RestControllerAdvice
public class ApiExceptionHandler {

    private static final Logger log =
            LoggerFactory.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler({MissingServletRequestParameterException.class,
            MissingServletRequestPartException.class})
    public ResponseEntity<ApiErrorResponse> handleMissingFormField(HttpServletRequest request) {
        return error(request, HttpStatus.BAD_REQUEST, "invalid_request",
                "A required form field is missing.", null);
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ApiErrorResponse> handleLargeUpload(HttpServletRequest request) {
        return error(request, HttpStatus.valueOf(413), "invalid_request",
                "Choose a photo under 2 MB.", null);
    }

    @ExceptionHandler(AIProviderException.class)
    public ResponseEntity<ApiErrorResponse> handleProviderFailure(HttpServletRequest request) {
        return error(request, HttpStatus.BAD_GATEWAY, "playground_unavailable",
                "The comparison could not finish. Please try again.", null);
    }

    @ExceptionHandler(InvalidRegistrationException.class)
    public ResponseEntity<ApiErrorResponse> handleInvalidRegistration(
            InvalidRegistrationException exception,
            HttpServletRequest request
    ) {
        return error(
                request,
                HttpStatus.BAD_REQUEST,
                "invalid_registration",
                exception.getMessage()
        );
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiErrorResponse> handleValidationFailure(
            MethodArgumentNotValidException exception,
            HttpServletRequest request
    ) {
        List<ApiErrorResponse.Detail> details =
                exception.getBindingResult()
                        .getFieldErrors()
                        .stream()
                        .map(fieldError -> new ApiErrorResponse.Detail(
                                fieldError.getField(),
                                fieldError.getDefaultMessage() == null
                                        ? "is invalid"
                                        : fieldError.getDefaultMessage()
                        ))
                        .toList();

        return error(
                request,
                HttpStatus.BAD_REQUEST,
                "invalid_request",
                "Request fields are missing or invalid.",
                details
        );
    }

    @ExceptionHandler(MissingRequestHeaderException.class)
    public ResponseEntity<ApiErrorResponse> handleMissingHeader(
            MissingRequestHeaderException exception,
            HttpServletRequest request
    ) {
        return error(
                request,
                HttpStatus.BAD_REQUEST,
                "invalid_request",
                "Required header '" + exception.getHeaderName() + "' is missing."
        );
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiErrorResponse> handleMalformedRequest(
            HttpMessageNotReadableException exception,
            HttpServletRequest request
    ) {
        return error(
                request,
                HttpStatus.BAD_REQUEST,
                "malformed_request",
                "The request body is missing or malformed."
        );
    }

    @ExceptionHandler(DuplicateEmailException.class)
    public ResponseEntity<ApiErrorResponse> handleDuplicateEmail(
            DuplicateEmailException exception,
            HttpServletRequest request
    ) {
        return error(
                request,
                HttpStatus.CONFLICT,
                "email_already_registered",
                exception.getMessage()
        );
    }

    @ExceptionHandler(InvalidCredentialsException.class)
    public ResponseEntity<ApiErrorResponse> handleInvalidCredentials(
            InvalidCredentialsException exception,
            HttpServletRequest request
    ) {
        return error(
                request,
                HttpStatus.UNAUTHORIZED,
                "invalid_credentials",
                "Invalid email or password."
        );
    }

    @ExceptionHandler(UserNotFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleUserNotFound(
            UserNotFoundException exception,
            HttpServletRequest request
    ) {
        return error(
                request,
                HttpStatus.NOT_FOUND,
                "resource_not_found",
                "The requested resource was not found."
        );
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleNoResource(
            NoResourceFoundException exception,
            HttpServletRequest request
    ) {
        return error(
                request,
                HttpStatus.NOT_FOUND,
                "resource_not_found",
                "The requested resource was not found."
        );
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiErrorResponse> handleUnexpected(
            Exception exception,
            HttpServletRequest request
    ) {
        log.error(
                "Unhandled request failure requestId={} exception={}",
                RequestIdFilter.requestId(request),
                exception.getClass().getName()
        );

        return error(
                request,
                HttpStatus.INTERNAL_SERVER_ERROR,
                "internal_error",
                "An unexpected error occurred."
        );
    }

    @ExceptionHandler(InvalidRequestException.class)
    public ResponseEntity<ApiErrorResponse> handleInvalidRequest(
            InvalidRequestException exception,
            HttpServletRequest request
    ) {
        return error(
                request,
                HttpStatus.BAD_REQUEST,
                "invalid_request",
                exception.getMessage()
        );
    }
    
    @ExceptionHandler(ConversationNotFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleConversationNotFound(
            ConversationNotFoundException exception,
            HttpServletRequest request
    ) {
        return error(
                request,
                HttpStatus.NOT_FOUND,
                "resource_not_found",
                "The requested resource was not found."
        );
    }
    
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiErrorResponse> handleTypeMismatch(
            MethodArgumentTypeMismatchException exception,
            HttpServletRequest request
    ) {
        return error(
                request,
                HttpStatus.BAD_REQUEST,
                "invalid_request",
                "Parameter '" + exception.getName() + "' is invalid."
        );
    }

    @ExceptionHandler(IdempotencyConflictException.class)
    public ResponseEntity<ApiErrorResponse> handleIdempotencyConflict(
            IdempotencyConflictException exception,
            HttpServletRequest request
    ) {
        return error(
                request,
                HttpStatus.CONFLICT,
                "idempotency_conflict",
                exception.getMessage()
        );
    }

    @ExceptionHandler(RateLimitExceededException.class)
    public ResponseEntity<ApiErrorResponse> handleRateLimit(
            RateLimitExceededException exception,
            HttpServletRequest request
    ) {
        return error(
                request,
                HttpStatus.TOO_MANY_REQUESTS,
                "rate_limited",
                "Too many requests. Try again shortly."
        );
    }

    @ExceptionHandler(VersionConflictException.class)
    public ResponseEntity<ApiErrorResponse> handleVersionConflict(
            VersionConflictException exception,
            HttpServletRequest request
    ) {
        return error(
                request,
                HttpStatus.CONFLICT,
                "version_conflict",
                "The style profile was updated by another request.",
                List.of(
                        new ApiErrorResponse.Detail(
                                "expectedVersion",
                                "current version is "
                                        + exception.currentVersion()
                        )
                )
        );
    }

    @ExceptionHandler(MemoryCandidateNotFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleCandidateNotFound(
            MemoryCandidateNotFoundException exception,
            HttpServletRequest request
    ) {
        return error(
                request,
                HttpStatus.NOT_FOUND,
                "resource_not_found",
                "The requested resource was not found."
        );
    }

    private ResponseEntity<ApiErrorResponse> error(
            HttpServletRequest request,
            HttpStatus status,
            String code,
            String message
    ) {
        return error(request, status, code, message, List.of());
    }

    private ResponseEntity<ApiErrorResponse> error(
            HttpServletRequest request,
            HttpStatus status,
            String code,
            String message,
            List<ApiErrorResponse.Detail> details
    ) {
        return ResponseEntity.status(status).body(
                new ApiErrorResponse(
                        code,
                        message,
                        RequestIdFilter.requestId(request),
                        details
                )
        );
    }
}
