package co.lupa.facturas.web;

import co.lupa.facturas.application.ArchivoNoValido;
import co.lupa.facturas.application.LimiteAlcanzado;
import co.lupa.facturas.domain.LectorDeFacturas.LecturaFallida;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;

import java.util.Map;

/** Todos los errores salen con un mensaje que la pantalla muestra tal cual. */
@RestControllerAdvice
public class ManejadorDeErrores {

    @ExceptionHandler(LimiteAlcanzado.class)
    ResponseEntity<Map<String, Object>> limite(LimiteAlcanzado e) {
        return error(HttpStatus.TOO_MANY_REQUESTS, e.getMessage(), false);
    }

    @ExceptionHandler(ArchivoNoValido.class)
    ResponseEntity<Map<String, Object>> archivo(ArchivoNoValido e) {
        return error(HttpStatus.BAD_REQUEST, e.getMessage(), false);
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    ResponseEntity<Map<String, Object>> pesado() {
        return error(HttpStatus.PAYLOAD_TOO_LARGE, "El archivo pesa más de 5 MB.", false);
    }

    @ExceptionHandler(MissingServletRequestPartException.class)
    ResponseEntity<Map<String, Object>> sinArchivo() {
        return error(HttpStatus.BAD_REQUEST, "No llegó ningún archivo.", false);
    }

    @ExceptionHandler(LecturaFallida.class)
    ResponseEntity<Map<String, Object>> lectura(LecturaFallida e) {
        return error(e.reintentable() ? HttpStatus.SERVICE_UNAVAILABLE : HttpStatus.UNPROCESSABLE_ENTITY, e.getMessage(), e.reintentable());
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<Map<String, Object>> malFormado() {
        return error(HttpStatus.BAD_REQUEST, "Los datos de la factura no tienen el formato esperado.", false);
    }

    private static ResponseEntity<Map<String, Object>> error(HttpStatus estado, String mensaje, boolean reintentable) {
        return ResponseEntity.status(estado).body(Map.of("mensaje", mensaje, "reintentable", reintentable));
    }
}
