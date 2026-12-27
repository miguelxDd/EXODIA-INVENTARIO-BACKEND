package com.exodia.inventario.exception.handler;

import com.exodia.inventario.exception.InventarioException;
import com.exodia.inventario.interfaz.dto.response.ApiResponse;
import jakarta.persistence.OptimisticLockException;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.stream.Collectors;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(InventarioException.class)
    public ResponseEntity<ApiResponse<Void>> manejarInventarioException(InventarioException ex) {
        log.warn("Excepcion de inventario [{}]: {}", ex.getCodigoError(), ex.getMessage());
        return ResponseEntity
            .status(ex.getHttpStatus())
            .body(ApiResponse.error(ex.getCodigoError(), ex.getMessage()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<Void>> manejarValidacion(MethodArgumentNotValidException ex) {
        String errores = ex.getBindingResult().getFieldErrors().stream()
            .map(fe -> fe.getField() + ": " + fe.getDefaultMessage())
            .collect(Collectors.joining("; "));
        log.warn("Error de validacion: {}", errores);
        return ResponseEntity
            .status(HttpStatus.BAD_REQUEST)
            .body(ApiResponse.error("INV-009", errores));
    }

    @ExceptionHandler(OptimisticLockException.class)
    public ResponseEntity<ApiResponse<Void>> manejarOptimisticLock(OptimisticLockException ex) {
        log.warn("Conflicto de concurrencia: {}", ex.getMessage());
        return ResponseEntity
            .status(HttpStatus.CONFLICT)
            .body(ApiResponse.error("INV-008", "Conflicto de concurrencia: el registro fue modificado por otro usuario"));
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ApiResponse<Void>> manejarConstraintViolation(ConstraintViolationException ex) {
        String errores = ex.getConstraintViolations().stream()
            .map(ConstraintViolation::getMessage)
            .collect(Collectors.joining("; "));
        log.warn("Violacion de restriccion: {}", errores);
        return ResponseEntity
            .status(HttpStatus.BAD_REQUEST)
            .body(ApiResponse.error("INV-009", errores));
    }

    @ExceptionHandler(com.exodia.inventario.aplicacion.comando.ComandoUnico.ClaveInvalida.class)
    public ResponseEntity<ApiResponse<Void>> claveInvalida() {
        return ResponseEntity.badRequest().body(ApiResponse.error("INV-400", "Se requiere Idempotency-Key válido"));
    }

    @ExceptionHandler(com.exodia.inventario.aplicacion.comando.ComandoUnico.Conflicto.class)
    public ResponseEntity<ApiResponse<Void>> conflicto() {
        return ResponseEntity.status(409).body(ApiResponse.error("INV-409", "Referencia utilizada previamente"));
    }

    @ExceptionHandler(org.springframework.dao.DataIntegrityViolationException.class)
    public ResponseEntity<ApiResponse<Void>> integridad(org.springframework.dao.DataIntegrityViolationException ex) {
        var cambio = candadoDeCambioUnidad(ex);
        if (cambio != null) {
            return manejarInventarioException(cambio);
        }
        if (ex.getMostSpecificCause() instanceof java.sql.SQLException sql && "23505".equals(sql.getSQLState())) {
            return conflicto();
        }
        return ResponseEntity.status(422).body(ApiResponse.error("INV-422", "Datos incompatibles con el inventario"));
    }

    @ExceptionHandler(com.exodia.sesion.ClienteErp.Fallo.class)
    public ResponseEntity<ApiResponse<Void>> servicioErp(com.exodia.sesion.ClienteErp.Fallo ex) {
        return ResponseEntity.status(ex.estado()).body(ApiResponse.error("ERP-" + ex.estado(), ex.getMessage()));
    }

    @ExceptionHandler({org.springframework.http.converter.HttpMessageNotReadableException.class,
            org.springframework.web.method.annotation.MethodArgumentTypeMismatchException.class})
    public ResponseEntity<ApiResponse<Void>> peticionIlegible() {
        return ResponseEntity.badRequest().body(ApiResponse.error("INV-400", "La petición no tiene un formato válido"));
    }

    @ExceptionHandler(org.springframework.security.access.AccessDeniedException.class)
    public ResponseEntity<ApiResponse<Void>> manejarAccesoDenegado(org.springframework.security.access.AccessDeniedException ex) {
        return manejarInventarioException(new com.exodia.inventario.exception.AccesoDenegadoException());
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> manejarExcepcionGeneral(Exception ex) {
        if (ex instanceof org.springframework.web.ErrorResponse error && error.getStatusCode().is4xxClientError()) {
            var estado = error.getStatusCode().value();
            var mensaje = switch (estado) {
                case 404 -> "Recurso no encontrado";
                case 405 -> "Método no permitido en este recurso";
                default -> "Petición inválida";
            };
            return ResponseEntity.status(estado).headers(error.getHeaders()).body(ApiResponse.error("INV-" + estado, mensaje));
        }
        var cambio = candadoDeCambioUnidad(ex);
        if (cambio != null) {
            return manejarInventarioException(cambio);
        }
        log.error("Error interno no controlado", ex);
        return ResponseEntity
            .status(HttpStatus.INTERNAL_SERVER_ERROR)
            .body(ApiResponse.error("INV-500", "Error interno del servidor"));
    }

    /** El disparador de V452 cierra la carrera que la política de la aplicación no ve. */
    private static InventarioException candadoDeCambioUnidad(Throwable error) {
        for (Throwable causa = error; causa != null; causa = causa.getCause()) {
            if (causa instanceof java.sql.SQLException sql && "EXCU1".equals(sql.getSQLState())) {
                var numero = java.util.regex.Pattern.compile("\\((CU-\\d+|en preparación)\\)").matcher(sql.getMessage());
                return new com.exodia.inventario.exception.ProductoEnCambioUnidadException(
                        numero.find() ? numero.group(1) : "en preparación", null);
            }
        }
        return null;
    }
}
