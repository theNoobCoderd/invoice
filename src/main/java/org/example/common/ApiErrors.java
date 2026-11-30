package org.example.common;


import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.*;
import org.springframework.http.*;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice
public class ApiErrors {
    private static final Logger log = LoggerFactory.getLogger(ApiErrors.class);

    @ExceptionHandler(ApiException.class)
    ResponseEntity<ErrorApi.Error> business(ApiException ex) {
        return ResponseEntity.status(ex.status).body(new ErrorApi.Error(ex.code, ex.getMessage()));
    }

    @ExceptionHandler({MethodArgumentNotValidException.class, HttpMessageNotReadableException.class,
            MethodArgumentTypeMismatchException.class})
    ResponseEntity<ErrorApi.Error> invalid(Exception ex) {
        return ResponseEntity.badRequest().body(new ErrorApi.Error("INVALID_INPUT",
                "Check the required fields, quantities, and prices (up to two decimal places)."));
    }

    @ExceptionHandler({ConcurrencyFailureException.class})
    ResponseEntity<ErrorApi.Error> concurrent(ConcurrencyFailureException ex) {
        log.warn("Database concurrency failure", ex);
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(
                new ErrorApi.Error("BUSY", "The shop is busy. Retry the same save."));
    }

    @ExceptionHandler(DataAccessException.class)
    ResponseEntity<ErrorApi.Error> database(DataAccessException ex) {
        log.error("Database operation failed", ex);
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(
                new ErrorApi.Error("DATABASE_UNAVAILABLE", "Data could not be confirmed. Retry your request."));
    }
}
