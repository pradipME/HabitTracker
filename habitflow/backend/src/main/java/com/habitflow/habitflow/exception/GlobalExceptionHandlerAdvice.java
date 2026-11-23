package com.habitflow.habitflow.exception;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.server.ResponseStatusException;

import java.util.LinkedHashMap;
import java.util.Map;

/** Structured error responses for validation, auth failures and unexpected errors. */
@RestControllerAdvice
public class GlobalExceptionHandlerAdvice {

    private static final Logger LOG = LoggerFactory.getLogger(GlobalExceptionHandlerAdvice.class);

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> handleValidationException(
            MethodArgumentNotValidException exception,
            HttpServletRequest request
    ) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        for (FieldError error : exception.getBindingResult().getFieldErrors()) {
            fieldErrors.putIfAbsent(error.getField(), error.getDefaultMessage());
        }
        return ResponseEntity.badRequest().body(ApiError.of(
                HttpStatus.BAD_REQUEST.value(),
                "Validation failed",
                "Please correct the highlighted fields.",
                request.getRequestURI(),
                fieldErrors
        ));
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ApiError> handleConstraintViolationException(
            ConstraintViolationException exception,
            HttpServletRequest request
    ) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        exception.getConstraintViolations().forEach(violation -> {
            String property = violation.getPropertyPath().toString();
            String field = property.substring(property.lastIndexOf('.') + 1);
            fieldErrors.putIfAbsent(field, violation.getMessage());
        });
        return ResponseEntity.badRequest().body(ApiError.of(
                HttpStatus.BAD_REQUEST.value(),
                "Validation failed",
                "Please correct the highlighted fields.",
                request.getRequestURI(),
                fieldErrors
        ));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiError> handleUnreadableBody(
            HttpMessageNotReadableException exception,
            HttpServletRequest request
    ) {
        return ResponseEntity.badRequest().body(ApiError.of(
                HttpStatus.BAD_REQUEST.value(),
                "Malformed request body",
                "Check that the request is valid JSON.",
                request.getRequestURI()
        ));
    }

    @ExceptionHandler(DuplicateEmailException.class)
    public ResponseEntity<ApiError> handleDuplicateEmail(
            DuplicateEmailException exception,
            HttpServletRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(ApiError.of(
                HttpStatus.CONFLICT.value(),
                exception.getMessage(),
                "Choose a different email address and try again.",
                request.getRequestURI()
        ));
    }

    @ExceptionHandler(HabitNotFoundException.class)
    public ResponseEntity<ApiError> handleHabitNotFound(
            HabitNotFoundException exception,
            HttpServletRequest request
    ) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiError.of(
                HttpStatus.NOT_FOUND.value(),
                exception.getMessage(),
                "The habit does not exist or belongs to another account.",
                request.getRequestURI()
        ));
    }

    @ExceptionHandler(GoalNotFoundException.class)
    public ResponseEntity<ApiError> handleGoalNotFound(
            GoalNotFoundException exception,
            HttpServletRequest request
    ) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiError.of(
                HttpStatus.NOT_FOUND.value(),
                exception.getMessage(),
                "The goal does not exist or belongs to another account.",
                request.getRequestURI()
        ));
    }

    @ExceptionHandler({NotificationNotFoundException.class, ReminderNotFoundException.class})
    public ResponseEntity<ApiError> handleNotificationResourceNotFound(
            RuntimeException exception,
            HttpServletRequest request
    ) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiError.of(
                HttpStatus.NOT_FOUND.value(),
                exception.getMessage(),
                "The item does not exist or belongs to another account.",
                request.getRequestURI()
        ));
    }

    @ExceptionHandler(DuplicateHabitNameException.class)
    public ResponseEntity<ApiError> handleDuplicateHabitName(
            DuplicateHabitNameException exception,
            HttpServletRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(ApiError.of(
                HttpStatus.CONFLICT.value(),
                exception.getMessage(),
                "Choose a different habit name and try again.",
                request.getRequestURI()
        ));
    }

    @ExceptionHandler(CategoryNotFoundException.class)
    public ResponseEntity<ApiError> handleCategoryNotFound(
            CategoryNotFoundException exception,
            HttpServletRequest request
    ) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiError.of(
                HttpStatus.NOT_FOUND.value(),
                exception.getMessage(),
                "The category does not exist or belongs to another account.",
                request.getRequestURI()
        ));
    }

    @ExceptionHandler(DuplicateCategoryNameException.class)
    public ResponseEntity<ApiError> handleDuplicateCategoryName(
            DuplicateCategoryNameException exception,
            HttpServletRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(ApiError.of(
                HttpStatus.CONFLICT.value(),
                exception.getMessage(),
                "Choose a different category name and try again.",
                request.getRequestURI()
        ));
    }

    @ExceptionHandler(CategoryInUseException.class)
    public ResponseEntity<ApiError> handleCategoryInUse(
            CategoryInUseException exception,
            HttpServletRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(ApiError.of(
                HttpStatus.CONFLICT.value(),
                exception.getMessage(),
                "Reassign the dependent habits to another category, then delete this one.",
                request.getRequestURI()
        ));
    }

    @ExceptionHandler(DuplicateCompletionException.class)
    public ResponseEntity<ApiError> handleDuplicateCompletion(
            DuplicateCompletionException exception,
            HttpServletRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(ApiError.of(
                HttpStatus.CONFLICT.value(),
                exception.getMessage(),
                "Use the existing completion or undo it before completing again.",
                request.getRequestURI()
        ));
    }

    @ExceptionHandler(CompletionNotFoundException.class)
    public ResponseEntity<ApiError> handleCompletionNotFound(
            CompletionNotFoundException exception,
            HttpServletRequest request
    ) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiError.of(
                HttpStatus.NOT_FOUND.value(),
                exception.getMessage(),
                "Only existing completions can be undone.",
                request.getRequestURI()
        ));
    }

    @ExceptionHandler({HabitNotScheduledException.class, FutureDateException.class})
    public ResponseEntity<ApiError> handleInvalidTrackingDate(
            RuntimeException exception,
            HttpServletRequest request
    ) {
        return ResponseEntity.badRequest().body(ApiError.of(
                HttpStatus.BAD_REQUEST.value(),
                exception.getMessage(),
                "Choose a scheduled date on or before today in your timezone.",
                request.getRequestURI()
        ));
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ApiError> handleMissingParameter(
            MissingServletRequestParameterException exception,
            HttpServletRequest request
    ) {
        return ResponseEntity.badRequest().body(ApiError.of(
                HttpStatus.BAD_REQUEST.value(),
                "Missing required parameter: " + exception.getParameterName(),
                "Check the query parameters and try again.",
                request.getRequestURI()
        ));
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiError> handleTypeMismatch(
            MethodArgumentTypeMismatchException exception,
            HttpServletRequest request
    ) {
        return ResponseEntity.badRequest().body(ApiError.of(
                HttpStatus.BAD_REQUEST.value(),
                "Invalid query parameter: " + exception.getName(),
                "Check the supplied filter or sort value.",
                request.getRequestURI()
        ));
    }

    @ExceptionHandler(InvalidCredentialsException.class)
    public ResponseEntity<ApiError> handleInvalidCredentials(
            InvalidCredentialsException exception,
            HttpServletRequest request
    ) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(ApiError.of(
                HttpStatus.UNAUTHORIZED.value(),
                exception.getMessage(),
                "Check your email and password.",
                request.getRequestURI()
        ));
    }

    @ExceptionHandler(UnauthenticatedException.class)
    public ResponseEntity<ApiError> handleUnauthenticated(
            UnauthenticatedException exception,
            HttpServletRequest request
    ) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(ApiError.of(
                HttpStatus.UNAUTHORIZED.value(),
                exception.getMessage(),
                "Sign in to continue.",
                request.getRequestURI()
        ));
    }

    @ExceptionHandler(InvalidTokenException.class)
    public ResponseEntity<ApiError> handleInvalidToken(
            InvalidTokenException exception,
            HttpServletRequest request
    ) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(ApiError.of(
                HttpStatus.UNAUTHORIZED.value(),
                exception.getMessage(),
                "Sign in again to continue.",
                request.getRequestURI()
        ));
    }

    @ExceptionHandler(IncorrectPasswordException.class)
    public ResponseEntity<ApiError> handleIncorrectPassword(
            IncorrectPasswordException exception,
            HttpServletRequest request
    ) {
        return ResponseEntity.badRequest().body(ApiError.of(
                HttpStatus.BAD_REQUEST.value(),
                exception.getMessage(),
                "Check your current password and try again.",
                request.getRequestURI()
        ));
    }

    @ExceptionHandler({InvalidFileException.class, InvalidSettingException.class})
    public ResponseEntity<ApiError> handleInvalidInput(RuntimeException exception, HttpServletRequest request) {
        return ResponseEntity.badRequest().body(ApiError.of(
                HttpStatus.BAD_REQUEST.value(),
                exception.getMessage(),
                "Please check the submitted value.",
                request.getRequestURI()
        ));
    }

    @ExceptionHandler({MissingServletRequestPartException.class, MaxUploadSizeExceededException.class})
    public ResponseEntity<ApiError> handleMissingUpload(Exception exception, HttpServletRequest request) {
        return ResponseEntity.badRequest().body(ApiError.of(
                HttpStatus.BAD_REQUEST.value(),
                "A valid image file is required.",
                "Attach a JPEG, PNG or WebP image as the 'file' field.",
                request.getRequestURI()
        ));
    }

    @ExceptionHandler(AvatarNotFoundException.class)
    public ResponseEntity<ApiError> handleAvatarNotFound(
            AvatarNotFoundException exception,
            HttpServletRequest request
    ) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiError.of(
                HttpStatus.NOT_FOUND.value(),
                exception.getMessage(),
                "Upload a profile picture first.",
                request.getRequestURI()
        ));
    }

    @ExceptionHandler(AvatarStorageException.class)
    public ResponseEntity<ApiError> handleAvatarStorage(
            AvatarStorageException exception,
            HttpServletRequest request
    ) {
        LOG.error("Avatar storage failed for {}", request.getRequestURI(), exception);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(ApiError.of(
                HttpStatus.INTERNAL_SERVER_ERROR.value(),
                "Could not process the image.",
                "Please try again later.",
                request.getRequestURI()
        ));
    }

    @ExceptionHandler(HttpStatusCodeException.class)
    public ResponseEntity<ApiError> handleHttpStatusCodeException(
            HttpStatusCodeException exception,
            HttpServletRequest request
    ) {
        HttpStatusCode status = exception.getStatusCode();
        // Upstream bodies/reason phrases are untrusted: keep them server-side only.
        LOG.warn("Upstream HTTP error {} for {}: {}", status.value(), request.getRequestURI(), exception.getMessage());
        return ResponseEntity.status(status).body(ApiError.of(
                status.value(),
                "Upstream service error",
                "The request could not be completed. Please try again later.",
                request.getRequestURI()
        ));
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ApiError> handleResponseStatusException(
            ResponseStatusException exception,
            HttpServletRequest request
    ) {
        HttpStatusCode status = exception.getStatusCode();
        LOG.warn("Response status {} for {}: {}", status.value(), request.getRequestURI(), exception.getMessage());
        return ResponseEntity.status(status).body(ApiError.of(
                status.value(),
                "Request could not be completed",
                "Check the request and try again.",
                request.getRequestURI()
        ));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> handleUnexpectedException(Exception exception, HttpServletRequest request) {
        LOG.error("Unexpected error while handling request {}", request.getRequestURI(), exception);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiError.of(HttpStatus.INTERNAL_SERVER_ERROR.value(),
                        "Internal server error",
                        "An unexpected error occurred.",
                        request.getRequestURI()));
    }
}
