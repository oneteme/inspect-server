package org.usf.inspect.server.exception;

import static org.springframework.http.HttpStatus.CONTENT_TOO_LARGE;
import static org.springframework.http.ResponseEntity.status;

import java.util.HashMap;
import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.usf.jquery.core.LimitExceededException;

@ControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(LimitExceededException.class)
    public ResponseEntity<Map<String, String>> handlePayloadTooLargeException(LimitExceededException ex) {
        Map<String, String> body = new HashMap<>();
        body.put("error", "PAYLOAD_TOO_LARGE");
        body.put("message", "Données trop volumineuses, Veuillez affiner votre requête"); //TODO i18n
        return status(CONTENT_TOO_LARGE).body(body);
    }
}
