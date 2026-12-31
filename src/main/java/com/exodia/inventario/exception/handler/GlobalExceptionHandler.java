package com.exodia.inventario.exception.handler;

import com.exodia.inventario.exception.InventarioException;
import com.exodia.sesion.cliente.FalloRemoto;
import com.exodia.sesion.error.ProblemaApi;
import jakarta.persistence.OptimisticLockException;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.stream.Collectors;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(InventarioException.class)
    public ResponseEntity<ProblemaApi> manejarInventarioException(InventarioException ex) {
        log.warn("Excepcion de inventario [{}]: {}", ex.getCodigoError(), ex.getMessage());
        var problema = problema(ex.getHttpStatus(), ex.getCodigoError(), ex.getMessage());
        if (ex.getCampo() != null) {
            problema = problema.errores(java.util.List.of(new ProblemaApi.ErrorCampo(ex.getCampo(), ex.getMessage())));
        }
        return problema.respuesta();
    }

    @ExceptionHandler(com.exodia.inventario.exception.NodosFaltantesException.class)
    public ResponseEntity<ProblemaApi> nodosFaltantes(com.exodia.inventario.exception.NodosFaltantesException ex) {
        return problema(ex.getHttpStatus(), ex.getCodigoError(), ex.getMessage())
                .con("nodosFaltantes", ex.getNodos())
                .respuesta();
    }

    @ExceptionHandler(com.exodia.inventario.exception.EtiquetaReemplazadaException.class)
    public ResponseEntity<ProblemaApi> etiquetaReemplazada(
            com.exodia.inventario.exception.EtiquetaReemplazadaException ex) {
        return problema(ex.getHttpStatus(), ex.getCodigoError(), ex.getMessage())
                .con("codigoNuevo", ex.getCodigoNuevo())
                .respuesta();
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ProblemaApi> manejarValidacion(MethodArgumentNotValidException ex) {
        var campos = ex.getBindingResult().getFieldErrors().stream()
            .map(fe -> new ProblemaApi.ErrorCampo(fe.getField(), fe.getDefaultMessage()))
            .toList();
        String errores = campos.stream()
            .map(c -> c.campo() + ": " + c.mensaje())
            .collect(Collectors.joining("; "));
        log.warn("Error de validacion: {}", errores);
        return problema(400, "INV-009", errores).errores(campos).respuesta();
    }

    @ExceptionHandler(OptimisticLockException.class)
    public ResponseEntity<ProblemaApi> manejarOptimisticLock(OptimisticLockException ex) {
        log.warn("Conflicto de concurrencia: {}", ex.getMessage());
        return error(409, "INV-008", "Conflicto de concurrencia: el registro fue modificado por otro usuario");
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ProblemaApi> manejarConstraintViolation(ConstraintViolationException ex) {
        var campos = ex.getConstraintViolations().stream()
            .map(v -> new ProblemaApi.ErrorCampo(v.getPropertyPath().toString(), v.getMessage()))
            .toList();
        String errores = campos.stream().map(ProblemaApi.ErrorCampo::mensaje).collect(Collectors.joining("; "));
        log.warn("Violacion de restriccion: {}", errores);
        return problema(400, "INV-009", errores).errores(campos).respuesta();
    }

    @ExceptionHandler(com.exodia.inventario.aplicacion.comando.ComandoUnico.ClaveInvalida.class)
    public ResponseEntity<ProblemaApi> claveInvalida() {
        return error(400, "INV-400", "Se requiere Idempotency-Key válido");
    }

    @ExceptionHandler(com.exodia.inventario.aplicacion.comando.ComandoUnico.Conflicto.class)
    public ResponseEntity<ProblemaApi> conflicto() {
        return error(409, "INV-409", "Referencia utilizada previamente");
    }

    @ExceptionHandler(com.exodia.inventario.aplicacion.comando.ComandoUnico.Descartado.class)
    public ResponseEntity<ProblemaApi> descartado() {
        return error(409, "INV-409", "El intento anterior no se completó y quedó descartado: vuelva a registrarlo");
    }

    @ExceptionHandler(org.springframework.dao.DataIntegrityViolationException.class)
    public ResponseEntity<ProblemaApi> integridad(org.springframework.dao.DataIntegrityViolationException ex) {
        var cambio = candadoDeCambioUnidad(ex);
        if (cambio != null) {
            return manejarInventarioException(cambio);
        }
        if (ex.getMostSpecificCause() instanceof java.sql.SQLException sql && "23505".equals(sql.getSQLState())) {
            return conflicto();
        }
        return error(422, "INV-422", "Datos incompatibles con el inventario");
    }

    @ExceptionHandler(FalloRemoto.class)
    public ResponseEntity<ProblemaApi> servicioErp(FalloRemoto ex) {
        return problema(ex.estado(), "ERP-" + ex.estado(), ex.getMessage())
            .con("codigoRemoto", ex.codigo().orElse(null))
            .respuesta();
    }

    @ExceptionHandler({org.springframework.http.converter.HttpMessageNotReadableException.class,
            org.springframework.web.method.annotation.MethodArgumentTypeMismatchException.class})
    public ResponseEntity<ProblemaApi> peticionIlegible() {
        return error(400, "INV-400", "La petición no tiene un formato válido");
    }

    @ExceptionHandler(org.springframework.security.access.AccessDeniedException.class)
    public ResponseEntity<ProblemaApi> manejarAccesoDenegado(org.springframework.security.access.AccessDeniedException ex) {
        return manejarInventarioException(new com.exodia.inventario.exception.AccesoDenegadoException());
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ProblemaApi> manejarExcepcionGeneral(Exception ex) {
        if (ex instanceof org.springframework.web.ErrorResponse error && error.getStatusCode().is4xxClientError()) {
            var estado = error.getStatusCode().value();
            var mensaje = switch (estado) {
                case 404 -> "Recurso no encontrado";
                case 405 -> "Método no permitido en este recurso";
                default -> "Petición inválida";
            };
            var problema = ProblemaApi.porEstado("INV", estado, mensaje).servicio("inventario");
            for (var cabecera : error.getHeaders().headerSet()) {
                problema = problema.cabecera(cabecera.getKey(), String.join(", ", cabecera.getValue()));
            }
            return problema.respuesta();
        }
        var cambio = candadoDeCambioUnidad(ex);
        if (cambio != null) {
            return manejarInventarioException(cambio);
        }
        log.error("Error interno no controlado", ex);
        return error(500, "INV-500", "Error interno del servidor");
    }

    private static ResponseEntity<ProblemaApi> error(int estado, String codigo, String mensaje) {
        return problema(estado, codigo, mensaje).respuesta();
    }

    private static ProblemaApi problema(int estado, String codigo, String mensaje) {
        return ProblemaApi.de(estado, codigo, mensaje).servicio("inventario");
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
