package com.exodia.inventario.infraestructura.integracion;

import com.exodia.inventario.domain.enums.NivelVencimiento;
import com.exodia.inventario.domain.modelo.ajuste.Ajuste;
import com.exodia.mensajeria.EventoIntegracion;
import com.exodia.mensajeria.outbox.OutboxEventos;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Eventos que Notificaciones atiende; se anotan en la transacción del cambio que los origina. */
@Component
@RequiredArgsConstructor
public class EventosNotificaciones {
    private static final String SIN_FICHA = "Producto sin ficha en Inventario";

    private final OutboxEventos outbox;
    private final FichasProducto fichas;
    private final ProductoAdapter productos;

    public void stockBajoMinimo(Long empresaId, Long productoId, Long bodegaId, String bodega,
                                BigDecimal existencia, BigDecimal minimo, String unidad) {
        var datos = producto(empresaId, productoId);
        datos.put("bodegaId", bodegaId);
        datos.put("bodega", bodega);
        datos.put("existencia", numero(existencia));
        datos.put("minimo", numero(minimo));
        datos.put("unidad", unidad);
        publicar("inventario.stock.bajo-minimo", empresaId, datos);
    }

    public void lotePorVencer(Long empresaId, Long productoId, Long loteId, String lote, String bodega,
                              LocalDate vence, long diasRestantes, BigDecimal cantidad, String unidad,
                              NivelVencimiento nivel) {
        var datos = producto(empresaId, productoId);
        datos.put("loteId", loteId);
        datos.put("lote", lote);
        if (bodega != null) datos.put("bodega", bodega);
        datos.put("fechaVencimiento", vence.toString());
        datos.put("diasRestantes", diasRestantes);
        if (cantidad != null) datos.put("cantidad", numero(cantidad));
        if (unidad != null) datos.put("unidad", unidad);
        datos.put("nivel", nivel.name());
        publicar("inventario.lote.por-vencer", empresaId, datos);
    }

    public void diferenciaConciliacion(Long empresaId, int totalDiferencias, List<?> diferencias) {
        publicar("inventario.conciliacion.diferencia", empresaId,
                Map.of("totalDiferencias", totalDiferencias, "diferencias", diferencias));
    }

    public void ajustePendiente(Ajuste ajuste, BigDecimal unidades) {
        var datos = new LinkedHashMap<String, Object>();
        datos.put("ajusteId", ajuste.getId());
        datos.put("numeroAjuste", ajuste.getNumeroAjuste());
        datos.put("bodegaId", ajuste.getBodega().getId());
        datos.put("bodega", ajuste.getBodega().getNombre());
        datos.put("tipoAjuste", ajuste.getTipoAjuste().getCodigo());
        if (ajuste.getMotivo() != null) datos.put("motivo", ajuste.getMotivo());
        datos.put("lineas", ajuste.getLineas().size());
        datos.put("unidades", numero(unidades));
        if (ajuste.getSolicitadoPor() != null) datos.put("solicitadoPor", ajuste.getSolicitadoPor());
        publicar("inventario.ajuste.pendiente-aprobacion", ajuste.getEmpresa().getId(), datos);
    }

    private Map<String, Object> producto(Long empresaId, Long productoId) {
        var ficha = fichas.buscar(empresaId, productoId)
                .or(() -> java.util.Optional.ofNullable(productos.describir(empresaId, Set.of(productoId))
                        .get(productoId)));
        var datos = new LinkedHashMap<String, Object>();
        datos.put("productoId", productoId);
        var sku = ficha.map(ProductoAdapter.Ficha::sku);
        datos.put("producto", ficha.map(ProductoAdapter.Ficha::nombre).or(() -> sku).orElse(SIN_FICHA));
        sku.ifPresent(valor -> datos.put("sku", valor));
        return datos;
    }

    private static BigDecimal numero(BigDecimal valor) {
        return new BigDecimal(valor.stripTrailingZeros().toPlainString());
    }

    private void publicar(String tipo, Long empresaId, Map<String, Object> datos) {
        outbox.guardar(EventoIntegracion.nuevo(tipo, empresaId, "inventario", datos));
    }
}
