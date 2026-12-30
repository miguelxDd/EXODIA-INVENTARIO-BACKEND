package com.exodia.inventario.infraestructura.integracion;

import com.exodia.inventario.aplicacion.comando.costeo.RelojInventario;
import com.exodia.inventario.domain.enums.OrigenCosto;
import com.exodia.inventario.domain.enums.ReferenciaRespaldo;
import com.exodia.inventario.domain.enums.TipoOperacionCodigo;
import com.exodia.inventario.domain.enums.TipoPicking;
import com.exodia.inventario.domain.enums.TipoReferencia;
import com.exodia.inventario.domain.modelo.contenedor.Operacion;
import com.exodia.inventario.repository.costeo.RespaldoRepository;
import com.exodia.inventario.repository.picking.OrdenPickingRepository;
import com.exodia.mensajeria.EventoIntegracion;
import com.exodia.mensajeria.outbox.OutboxEventos;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * El valor que entra o sale del inventario, al costo con que se asentó: un hecho por documento, naturaleza y
 * sucursal de cada transacción, para que Contabilidad haga una sola partida por movimiento de negocio.
 */
@Component
@RequiredArgsConstructor
public class EventosValorizacion {
    private final OutboxEventos outbox;
    private final RespaldoRepository respaldos;
    private final OrdenPickingRepository ordenesPicking;

    private record Clave(long empresaId, Long sucursalId, String naturaleza, boolean entrada,
                         TipoReferencia referencia, Long referenciaId) {}

    private static final class Acumulado {
        private final long operacionId;
        private final LocalDate fecha;
        private BigDecimal valor = BigDecimal.ZERO;

        private Acumulado(long operacionId, LocalDate fecha) {
            this.operacionId = operacionId;
            this.fecha = fecha;
        }
    }

    /** @param importe variación del valor del inventario, con signo */
    public void anotar(Operacion operacion, TipoOperacionCodigo tipo, BigDecimal importe, OrigenCosto origen) {
        if (importe.signum() == 0) return;
        var clave = new Clave(operacion.getEmpresa().getId(), operacion.getBodega().getSucursalId(),
                naturaleza(operacion, tipo, origen), importe.signum() > 0, operacion.getTipoReferencia(),
                operacion.getReferenciaId());
        pendientes().computeIfAbsent(clave, c -> new Acumulado(operacion.getId(),
                RelojInventario.fecha(operacion.getFechaOperacion()))).valor =
                pendientes().get(clave).valor.add(importe.abs());
    }

    @SuppressWarnings("unchecked")
    private Map<Clave, Acumulado> pendientes() {
        var actuales = (Map<Clave, Acumulado>) TransactionSynchronizationManager.getResource(this);
        if (actuales != null) return actuales;
        var nuevos = new LinkedHashMap<Clave, Acumulado>();
        TransactionSynchronizationManager.bindResource(this, nuevos);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void suspend() {
                TransactionSynchronizationManager.unbindResource(EventosValorizacion.this);
            }

            @Override
            public void resume() {
                TransactionSynchronizationManager.bindResource(EventosValorizacion.this, nuevos);
            }

            @Override
            public void beforeCommit(boolean readOnly) {
                nuevos.forEach(EventosValorizacion.this::publicar);
            }

            @Override
            public void afterCompletion(int status) {
                TransactionSynchronizationManager.unbindResourceIfPossible(EventosValorizacion.this);
            }
        });
        return nuevos;
    }

    private void publicar(Clave clave, Acumulado acumulado) {
        BigDecimal costo = acumulado.valor.setScale(2, RoundingMode.HALF_UP);
        if (costo.signum() == 0) return;
        String tipoReferencia = clave.referencia() == null ? "OPERACION" : clave.referencia().name();
        long referenciaId = clave.referenciaId() == null ? acumulado.operacionId : clave.referenciaId();
        var datos = new LinkedHashMap<String, Object>();
        datos.put("hechoId", tipoReferencia + ":" + referenciaId + ":" + clave.naturaleza() + ":"
                + acumulado.operacionId);
        datos.put("fechaContable", acumulado.fecha.toString());
        datos.put("moneda", "USD");
        datos.put("importes", Map.of("costo", costo.toPlainString()));
        datos.put("atributos", Map.of("naturaleza", clave.naturaleza()));
        datos.put("documento", Map.of("tipo", tipoReferencia, "id", referenciaId,
                "numero", numero(clave.empresaId(), tipoReferencia, referenciaId)));
        var base = EventoIntegracion.nuevo(clave.entrada() ? "inventario.recepcion.valorizada"
                : "inventario.salida.valorizada", clave.empresaId(), "inventario", datos);
        outbox.guardar(new EventoIntegracion(base.eventoId(), base.tipo(), base.version(), base.versionEsquema(),
                base.empresaId(), clave.sucursalId(), base.ocurridoEn(), base.origen(), base.correlacionId(), datos));
    }

    private String numero(long empresaId, String tipo, long id) {
        String propio = tipo + " " + id;
        for (var respaldo : ReferenciaRespaldo.values()) {
            if (respaldo.name().equals(tipo)) {
                return respaldos.buscar(empresaId, respaldo, id)
                        .map(RespaldoRepository.Respaldo::numeroDocumento).orElse(propio);
            }
        }
        return propio;
    }

    private String naturaleza(Operacion operacion, TipoOperacionCodigo tipo, OrigenCosto origen) {
        return switch (tipo) {
            case RECEPCION -> switch (origen) {
                case DEVOLUCION -> "DEVOLUCION_CLIENTE";
                case PRODUCCION -> "PRODUCCION";
                case SALDO_INICIAL -> "SALDO_INICIAL";
                case null, default -> "COMPRA";
            };
            case SALDO_INICIAL -> "SALDO_INICIAL";
            case INGRESO_PRODUCCION -> "PRODUCCION";
            case DEVOLUCION_ANULADA -> "DEVOLUCION_PROVEEDOR_ANULADA";
            case AJUSTE_POSITIVO, CONTEO_POSITIVO -> "SOBRANTE";
            case AJUSTE_NEGATIVO, CONTEO_NEGATIVO -> "FALTANTE";
            case AJUSTE_VENTA -> "VENTA";
            case PICKING -> esDeVenta(operacion) ? "VENTA" : "CONSUMO";
            case MERMA -> "MERMA";
            case DEVOLUCION_PROVEEDOR -> "DEVOLUCION_PROVEEDOR";
            case AJUSTE_INFORMATIVO -> origen == OrigenCosto.AJUSTE_COSTO_COMPRA ? "COSTO_COMPRA" : "REVALUACION";
            default -> tipo.name();
        };
    }

    private boolean esDeVenta(Operacion operacion) {
        return operacion.getReferenciaId() != null && ordenesPicking.findById(operacion.getReferenciaId())
                .map(o -> o.getTipoPicking() == TipoPicking.ORDEN_VENTA).orElse(false);
    }
}
