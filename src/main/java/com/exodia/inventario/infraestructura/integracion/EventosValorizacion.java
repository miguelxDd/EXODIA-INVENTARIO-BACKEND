package com.exodia.inventario.infraestructura.integracion;

import java.util.List;
import java.util.HashMap;
import com.exodia.inventario.aplicacion.consulta.DocumentosDeReferencia;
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

/** Un hecho por documento, naturaleza y sucursal: Contabilidad hace una partida por movimiento de negocio. */
@Component
@RequiredArgsConstructor
public class EventosValorizacion {
    private final OutboxEventos outbox;
    private final RespaldoRepository respaldos;
    private final OrdenPickingRepository ordenesPicking;
    private final DocumentosDeReferencia documentos;
    private final com.exodia.inventario.repository.contenedor.OperacionRepository operaciones;

    private record Clave(long empresaId, Long sucursalId, String naturaleza, boolean entrada,
                         TipoReferencia referencia, Long referenciaId) {}

    private static final class Acumulado {
        private final long operacionId;
        private final LocalDate fecha;
        private final String contenedor;
        private BigDecimal valor = BigDecimal.ZERO;

        private Acumulado(long operacionId, LocalDate fecha, String contenedor) {
            this.operacionId = operacionId;
            this.fecha = fecha;
            this.contenedor = contenedor;
        }
    }

    private static final class Pendiente {
        private final Map<Clave, Acumulado> hechos = new LinkedHashMap<>();
        private final Map<String, String> numeros = new HashMap<>();
    }

    /** El número de la venta es de Ventas: Inventario solo lo recibe con la orden de salida. */
    public void nombrar(TipoReferencia tipo, Long referenciaId, String numero) {
        if (numero != null && !numero.isBlank()) pendiente().numeros.put(tipo.name() + ":" + referenciaId, numero.strip());
    }

    public void anotar(Operacion operacion, TipoOperacionCodigo tipo, BigDecimal importe, OrigenCosto origen) {
        if (importe.signum() == 0) return;
        var clave = new Clave(operacion.getEmpresa().getId(), operacion.getBodega().getSucursalId(),
                naturaleza(operacion, tipo, origen), importe.signum() > 0, operacion.getTipoReferencia(),
                operacion.getReferenciaId());
        var acumulado = pendiente().hechos.computeIfAbsent(clave, c -> new Acumulado(operacion.getId(),
                RelojInventario.fecha(operacion.getFechaOperacion()), operacion.getCodigoBarras()));
        acumulado.valor = acumulado.valor.add(importe.abs());
    }

    private Pendiente pendiente() {
        var actual = (Pendiente) TransactionSynchronizationManager.getResource(this);
        if (actual != null) return actual;
        var nuevos = new Pendiente();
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
                nuevos.hechos.forEach((clave, acumulado) -> publicar(clave, acumulado, nuevos.numeros));
            }

            @Override
            public void afterCompletion(int status) {
                TransactionSynchronizationManager.unbindResourceIfPossible(EventosValorizacion.this);
            }
        });
        return nuevos;
    }

    private void publicar(Clave clave, Acumulado acumulado, Map<String, String> numeros) {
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
                "numero", numeros.getOrDefault(tipoReferencia + ":" + referenciaId,
                        numero(clave, referenciaId, acumulado.contenedor))));
        var base = EventoIntegracion.nuevo(clave.entrada() ? "inventario.recepcion.valorizada"
                : "inventario.salida.valorizada", clave.empresaId(), "inventario", datos);
        outbox.guardar(new EventoIntegracion(base.eventoId(), base.tipo(), base.version(), base.versionEsquema(),
                base.empresaId(), clave.sucursalId(), base.ocurridoEn(), base.origen(), base.correlacionId(), datos));
    }

    private String numero(Clave clave, long referenciaId, String contenedor) {
        var tipo = clave.referencia();
        if (tipo != null) {
            var propio = documentos.numeros(clave.empresaId(), tipo, List.of(referenciaId)).get(referenciaId);
            if (propio != null) return propio;
            for (var respaldo : ReferenciaRespaldo.values()) {
                if (!respaldo.name().equals(tipo.name())) continue;
                var externo = respaldos.buscar(clave.empresaId(), respaldo, referenciaId)
                        .map(RespaldoRepository.Respaldo::numeroDocumento).orElse(null);
                if (externo != null) return externo;
            }
        }
        // sin documento numerado se reconoce por el contenedor, nunca por un id
        return contenedor;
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
            case CONSIGNACION_COMPRA -> "COMPRA";
            case CONSIGNACION_CONSUMO -> consumoLiquidado(operacion);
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

    /** El consumo liquidado se contabiliza como lo que fue cuando salió. */
    private String consumoLiquidado(Operacion operacion) {
        var consumo = operaciones.findById(operacion.getReferenciaLineaId()).orElseThrow();
        var tipo = TipoOperacionCodigo.valueOf(consumo.getTipoOperacion().getCodigo());
        return naturaleza(consumo, tipo, null);
    }

    private boolean esDeVenta(Operacion operacion) {
        return operacion.getReferenciaId() != null && ordenesPicking.findById(operacion.getReferenciaId())
                .map(o -> o.getTipoPicking() == TipoPicking.ORDEN_VENTA).orElse(false);
    }
}
