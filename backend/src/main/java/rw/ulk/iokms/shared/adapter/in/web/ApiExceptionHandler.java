package rw.ulk.iokms.shared.adapter.in.web;

import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import rw.ulk.iokms.shared.domain.DomainException;
import rw.ulk.iokms.shared.domain.DomainException.Detail;
import rw.ulk.iokms.shared.domain.ErrorKind;

/**
 * Turns every failure into an {@link ApiError} (spec D6 §3).
 *
 * <p>Domain errors are mapped by their {@link ErrorKind}, so a new module's exceptions need no
 * change here. Unexpected errors answer 500 with the request id only; the details go to the log.
 */
@RestControllerAdvice
public class ApiExceptionHandler {

  private static final Logger LOG = LoggerFactory.getLogger(ApiExceptionHandler.class);

  private static final Map<ErrorKind, HttpStatus> STATUS_OF =
      Map.of(
          ErrorKind.INVALID, HttpStatus.UNPROCESSABLE_ENTITY,
          ErrorKind.NOT_FOUND, HttpStatus.NOT_FOUND,
          ErrorKind.FORBIDDEN, HttpStatus.FORBIDDEN,
          ErrorKind.CONFLICT, HttpStatus.CONFLICT,
          ErrorKind.UNAVAILABLE, HttpStatus.SERVICE_UNAVAILABLE);

  @ExceptionHandler(DomainException.class)
  ResponseEntity<ApiError> domain(DomainException error, HttpServletRequest request) {
    return answer(
        STATUS_OF.get(error.kind()), error.code(), error.getMessage(), error.details(), request);
  }

  @ExceptionHandler(MethodArgumentNotValidException.class)
  ResponseEntity<ApiError> invalidBody(
      MethodArgumentNotValidException error, HttpServletRequest request) {
    List<Detail> details =
        error.getFieldErrors().stream()
            .map(field -> new Detail(field.getField(), field.getDefaultMessage()))
            .toList();
    return answer(
        HttpStatus.UNPROCESSABLE_ENTITY,
        "FIELD_INVALID",
        "Some fields are not valid",
        details,
        request);
  }

  /** A path or query value of the wrong form, for example {@code /api/items/abc}. */
  @ExceptionHandler(MethodArgumentTypeMismatchException.class)
  ResponseEntity<ApiError> invalidParameter(
      MethodArgumentTypeMismatchException error, HttpServletRequest request) {
    return answer(
        HttpStatus.UNPROCESSABLE_ENTITY,
        "PARAMETER_INVALID",
        "A value in the address is not valid",
        List.of(new Detail(error.getName(), "is not a valid value")),
        request);
  }

  /** An upload over the size limit, refused before it reaches a controller. */
  @ExceptionHandler(MaxUploadSizeExceededException.class)
  ResponseEntity<ApiError> uploadTooLarge(HttpServletRequest request) {
    return answer(
        HttpStatus.UNPROCESSABLE_ENTITY,
        "FILE_TOO_LARGE",
        "The file is too large",
        List.of(new Detail("file", "is larger than 50 MB")),
        request);
  }

  /** A form without the part the call needs, for example an upload without {@code file}. */
  @ExceptionHandler(MissingServletRequestPartException.class)
  ResponseEntity<ApiError> missingPart(
      MissingServletRequestPartException error, HttpServletRequest request) {
    return answer(
        HttpStatus.UNPROCESSABLE_ENTITY,
        "FIELD_INVALID",
        "Some fields are not valid",
        List.of(new Detail(error.getRequestPartName(), "is missing")),
        request);
  }

  @ExceptionHandler(HttpMessageNotReadableException.class)
  ResponseEntity<ApiError> unreadableBody(HttpServletRequest request) {
    return answer(
        HttpStatus.UNPROCESSABLE_ENTITY,
        "BODY_INVALID",
        "The request body could not be read",
        List.of(),
        request);
  }

  /**
   * Anything else. Spring's own request errors (unknown path 404, wrong method 405, ...) keep their
   * status; every other error is unexpected and answers 500.
   */
  @ExceptionHandler(Exception.class)
  ResponseEntity<ApiError> other(Exception error, HttpServletRequest request) {
    if (error instanceof ErrorResponse rejected) {
      return rejectedRequest(rejected.getStatusCode(), request);
    }
    if (LOG.isErrorEnabled()) {
      LOG.error("Unexpected error in {} {}", request.getMethod(), request.getRequestURI(), error);
    }
    return answer(
        HttpStatus.INTERNAL_SERVER_ERROR,
        "INTERNAL",
        "Something went wrong. Please quote the request id when you report it.",
        List.of(),
        request);
  }

  private static ResponseEntity<ApiError> rejectedRequest(
      HttpStatusCode status, HttpServletRequest request) {
    HttpStatus known = HttpStatus.resolve(status.value());
    String code = known == null ? "REQUEST_REJECTED" : known.name();
    String message = known == null ? "The request was rejected" : known.getReasonPhrase();
    return answer(status, code, message, List.of(), request);
  }

  private static ResponseEntity<ApiError> answer(
      HttpStatusCode status,
      String code,
      String message,
      List<Detail> details,
      HttpServletRequest request) {
    // Always JSON, even when the client asked for a stream that never started (POST /api/ask)
    return ResponseEntity.status(status)
        .contentType(MediaType.APPLICATION_JSON)
        .body(new ApiError(code, message, RequestIdFilter.of(request), details));
  }
}
