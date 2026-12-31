package com.exodia.inventario.domain.servicio;

import com.exodia.inventario.domain.enums.EstadoTransferenciaCodigo;

import java.util.Map;
import java.util.Set;

public class ValidadorEstadoTransferencia {

    private static final Map<EstadoTransferenciaCodigo, Set<EstadoTransferenciaCodigo>> TRANSICIONES_VALIDAS =
            Map.of(
                    EstadoTransferenciaCodigo.BORRADOR,
                    Set.of(EstadoTransferenciaCodigo.CONFIRMADO, EstadoTransferenciaCodigo.CANCELADO),

                    EstadoTransferenciaCodigo.CONFIRMADO,
                    Set.of(EstadoTransferenciaCodigo.DESPACHADO, EstadoTransferenciaCodigo.CANCELADO),

                    EstadoTransferenciaCodigo.DESPACHADO,
                    Set.of(EstadoTransferenciaCodigo.EN_TRANSITO),

                    EstadoTransferenciaCodigo.EN_TRANSITO,
                    Set.of(EstadoTransferenciaCodigo.RECIBIDO_PARCIAL,
                            EstadoTransferenciaCodigo.RECIBIDO_COMPLETO,
                            EstadoTransferenciaCodigo.CIERRE_FORZADO),

                    EstadoTransferenciaCodigo.RECIBIDO_PARCIAL,
                    Set.of(EstadoTransferenciaCodigo.RECIBIDO_COMPLETO,
                            EstadoTransferenciaCodigo.CIERRE_FORZADO),

                    EstadoTransferenciaCodigo.RECIBIDO_COMPLETO,
                    Set.of(),

                    EstadoTransferenciaCodigo.CANCELADO,
                    Set.of(),

                    EstadoTransferenciaCodigo.CIERRE_FORZADO,
                    Set.of()
            );

    public boolean esTransicionValida(EstadoTransferenciaCodigo actual,
                                       EstadoTransferenciaCodigo nuevo) {
        if (actual == null || nuevo == null) {
            return false;
        }
        Set<EstadoTransferenciaCodigo> permitidos = TRANSICIONES_VALIDAS.get(actual);
        return permitidos != null && permitidos.contains(nuevo);
    }

    public void validarTransicion(EstadoTransferenciaCodigo actual,
                                   EstadoTransferenciaCodigo nuevo) {
        if (!esTransicionValida(actual, nuevo)) {
            throw new IllegalStateException(String.format(
                    "Transición de estado inválida: %s -> %s", actual, nuevo));
        }
    }

    public Set<EstadoTransferenciaCodigo> obtenerTransicionesPermitidas(
            EstadoTransferenciaCodigo actual) {
        if (actual == null) {
            return Set.of();
        }
        return TRANSICIONES_VALIDAS.getOrDefault(actual, Set.of());
    }

    public boolean permiteCancelacion(EstadoTransferenciaCodigo actual) {
        return esTransicionValida(actual, EstadoTransferenciaCodigo.CANCELADO);
    }
}
