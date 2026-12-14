package com.css.purchase.handler;

import com.css.purchase.domain.DownstreamRejected;
import com.css.purchase.domain.DownstreamUnavailable;
import com.css.purchase.domain.DuplicateRequest;
import com.css.purchase.domain.RequestNotFound;
import com.css.purchase.domain.TransitionNotAllowed;
import java.util.UUID;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/** The only place that knows 400, 401, 403, 404, 409, 415, 422, 503 and 500. */
@RestControllerAdvice
public class ApiExceptionHandler {

  private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

  @ExceptionHandler(MethodArgumentNotValidException.class)
  public ResponseEntity<ErrorResponse> validation(MethodArgumentNotValidException ex) {
    String message = ex.getBindingResult().getFieldErrors().stream()
        .map(FieldError::getDefaultMessage)
        .distinct()
        .sorted()
        .collect(Collectors.joining("; "));
    if (message.isBlank()) {
      message = "validation failed";
    }
    return error(HttpStatus.BAD_REQUEST, "VALIDATION", message);
  }

  @ExceptionHandler(MethodArgumentTypeMismatchException.class)
  public ResponseEntity<ErrorResponse> badPathValue(MethodArgumentTypeMismatchException ex) {
    String message = UUID.class.equals(ex.getRequiredType())
        ? "id must be a UUID" : ex.getName() + " is invalid";
    return error(HttpStatus.BAD_REQUEST, "VALIDATION", message);
  }

  @ExceptionHandler(HttpMessageNotReadableException.class)
  public ResponseEntity<ErrorResponse> notJson(HttpMessageNotReadableException ex) {
    return error(HttpStatus.BAD_REQUEST, "VALIDATION", "body must be JSON");
  }

  @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
  public ResponseEntity<ErrorResponse> unsupportedMedia(HttpMediaTypeNotSupportedException ex) {
    return error(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "UNSUPPORTED", "unsupported media type");
  }

  @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
  public ResponseEntity<ErrorResponse> unsupportedMethod(HttpRequestMethodNotSupportedException ex) {
    return error(HttpStatus.METHOD_NOT_ALLOWED, "UNSUPPORTED", "method not supported");
  }

  @ExceptionHandler(NoResourceFoundException.class)
  public ResponseEntity<ErrorResponse> noResource(NoResourceFoundException ex) {
    return error(HttpStatus.NOT_FOUND, "NOT_FOUND", "not found");
  }

  @ExceptionHandler(RequestNotFound.class)
  public ResponseEntity<ErrorResponse> notFound(RequestNotFound ex) {
    return error(HttpStatus.NOT_FOUND, "NOT_FOUND", "purchase request not found");
  }

  @ExceptionHandler(DuplicateRequest.class)
  public ResponseEntity<ErrorResponse> duplicate(DuplicateRequest ex) {
    return error(HttpStatus.CONFLICT, "DUPLICATE", "business key already exists");
  }

  @ExceptionHandler(TransitionNotAllowed.class)
  public ResponseEntity<ErrorResponse> transition(TransitionNotAllowed ex) {
    return error(HttpStatus.CONFLICT, "INVALID_TRANSITION", "status change not allowed");
  }

  /** Required call timed out, or the other system said 429 / 5xx. The row did not change. */
  @ExceptionHandler(DownstreamUnavailable.class)
  public ResponseEntity<ErrorResponse> downstreamUnavailable(DownstreamUnavailable ex) {
    log.warn("downstream unavailable: {}", ex.getMessage());
    return error(HttpStatus.SERVICE_UNAVAILABLE, "DOWNSTREAM", "downstream unavailable");
  }

  /** Required call answered with a 4xx. The row did not change. */
  @ExceptionHandler(DownstreamRejected.class)
  public ResponseEntity<ErrorResponse> downstreamRejected(DownstreamRejected ex) {
    log.warn("downstream rejected: {}", ex.getMessage());
    return error(HttpStatus.UNPROCESSABLE_ENTITY, "DOWNSTREAM_REJECTED",
        "downstream rejected the request");
  }

  /** Login only: unknown user and wrong password share one message. */
  @ExceptionHandler(BadCredentialsException.class)
  public ResponseEntity<ErrorResponse> badCredentials(BadCredentialsException ex) {
    return error(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "bad username or password");
  }

  @ExceptionHandler(AuthenticationException.class)
  public ResponseEntity<ErrorResponse> unauthenticated(AuthenticationException ex) {
    return error(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "valid token required");
  }

  /** @PreAuthorize is thrown inside the controller call, so the advice sees it. */
  @ExceptionHandler(AccessDeniedException.class)
  public ResponseEntity<ErrorResponse> forbidden(AccessDeniedException ex) {
    return error(HttpStatus.FORBIDDEN, "FORBIDDEN", "not allowed for your role");
  }

  @ExceptionHandler(Exception.class)
  public ResponseEntity<ErrorResponse> unexpected(Exception ex) {
    log.error("Unexpected error", ex);
    return error(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL", "unexpected error");
  }

  private static ResponseEntity<ErrorResponse> error(HttpStatus status, String code, String message) {
    return ResponseEntity.status(status)
        .body(new ErrorResponse(code, message, Correlation.current()));
  }
}
