package mx.edu.utez.inventlab.common;

import org.springframework.http.HttpStatus;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice
public class ApiErrors {
    public record ErrorBody(String code, String message) {}

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ErrorBody> validation() {
        return ResponseEntity.badRequest().body(new ErrorBody("VALIDATION_ERROR", "Datos inválidos"));
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    ResponseEntity<ErrorBody> malformed() {
        return ResponseEntity.badRequest().body(new ErrorBody("VALIDATION_ERROR", "Datos inválidos"));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<ErrorBody> conflict() {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(new ErrorBody("CONFLICT", "El registro ya existe o no se puede modificar"));
    }

    @ExceptionHandler(ResponseStatusException.class)
    ResponseEntity<ErrorBody> responseStatus(ResponseStatusException ex) {
        if (ex.getStatusCode().value() == 401) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(new ErrorBody("UNAUTHORIZED", "Credenciales inválidas"));
        }
        return ResponseEntity.status(ex.getStatusCode()).body(new ErrorBody("REQUEST_ERROR", "No fue posible procesar la solicitud"));
    }
}
