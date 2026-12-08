package timeeval.web;

import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import timeeval.model.InputException;
import timeeval.rules.ConfigException;

/** Turns invalid input or invalid rules into a 400 response with the reason. */
@RestControllerAdvice
public class ApiExceptionHandler {

    @ExceptionHandler({InputException.class, ConfigException.class})
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Map<String, String> invalidRequest(RuntimeException e) {
        return Map.of("error", e.getMessage());
    }
}
