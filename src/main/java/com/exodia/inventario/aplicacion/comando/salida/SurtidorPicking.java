package com.exodia.inventario.aplicacion.comando.salida;

import com.exodia.inventario.aplicacion.consulta.Rotulos;

import com.exodia.inventario.aplicacion.comando.OperacionService;
import com.exodia.inventario.domain.enums.EstadoContenedorCodigo;
import com.exodia.inventario.aplicacion.consulta.StockQueryService;
import com.exodia.inventario.domain.enums.TipoOperacionCodigo;
import com.exodia.inventario.domain.enums.TipoReferencia;
import com.exodia.inventario.domain.modelo.contenedor.Contenedor;
import com.exodia.inventario.domain.modelo.contenedor.Operacion;
import com.exodia.inventario.domain.modelo.picking.OrdenPicking;
import com.exodia.inventario.domain.modelo.picking.PickingLinea;
import com.exodia.inventario.domain.modelo.picking.PickingLineaAsignacion;
import com.exodia.inventario.domain.politica.PoliticaDeduccionStock;
import com.exodia.inventario.exception.OperacionInvalidaException;
import com.exodia.inventario.exception.StockInsuficienteException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Set;

/** Saca de un contenedor ya bloqueado lo que se surte a una línea, validando que sirva para ella. */
@Component
@RequiredArgsConstructor
public class SurtidorPicking {

    private static final Set<String> ESTADOS_SURTIBLES = Set.of(
            EstadoContenedorCodigo.DISPONIBLE.getCodigo(), EstadoContenedorCodigo.RESERVADO.getCodigo());

    private final FiltroVendible filtroVendible;
    private final StockQueryService stockQueryService;
    private final PoliticaDeduccionStock politicaDeduccionStock;
    private final OperacionService operacionService;
    private final Rotulos rotulos;

    public void surtir(OrdenPicking orden, PickingLinea linea, Contenedor contenedor, BigDecimal cantidad,
                       ReservasDeReferencia.Libro libro) {
        Long empresaId = orden.getEmpresa().getId();
        validar(orden, linea, contenedor);
        filtroVendible.exigir(empresaId, contenedor);
        BigDecimal disponible = stockQueryService.obtenerStockDisponible(contenedor.getId())
                .add(libro.pendienteEn(contenedor.getId()));

        var resultado = politicaDeduccionStock.evaluar(contenedor.getEstado().getCodigo(), disponible, cantidad);
        if (!resultado.valido()) {
            throw new StockInsuficienteException(contenedor.getId(), cantidad, disponible);
        }

        Operacion operacion = operacionService.crearOperacion(contenedor, TipoOperacionCodigo.PICKING, cantidad,
                "Picking " + orden.getNumeroOrden(), TipoReferencia.PICKING, orden.getId(), linea.getId());

        linea.getAsignaciones().add(PickingLineaAsignacion.builder()
                .pickingLinea(linea)
                .contenedor(contenedor)
                .operacion(operacion)
                .cantidadPickeada(cantidad)
                .build());
        linea.setCantidadPickeada(linea.getCantidadPickeada().add(cantidad));
        libro.consumir(contenedor.getId(), cantidad);

        boolean unica = linea.getAsignaciones().size() == 1;
        linea.setContenedor(unica ? contenedor : null);
        linea.setOperacion(unica ? operacion : null);
    }

    private void validar(OrdenPicking orden, PickingLinea linea, Contenedor contenedor) {
        if (!contenedor.getEmpresa().getId().equals(orden.getEmpresa().getId())) {
            throw new OperacionInvalidaException("El contenedor no pertenece a la empresa");
        }
        String nombre = "El contenedor " + contenedor.getCodigoBarras();
        if (!contenedor.getBodega().getId().equals(orden.getBodega().getId())) {
            throw new OperacionInvalidaException(nombre + " esta en la bodega " + contenedor.getBodega().getCodigo()
                    + ", no en la bodega de la orden");
        }
        if (!contenedor.getProductoId().equals(linea.getProductoId())) {
            Long empresaId = orden.getEmpresa().getId();
            throw new OperacionInvalidaException(nombre + " es del "
                    + rotulos.producto(empresaId, contenedor.getProductoId()) + ": no coincide con "
                    + rotulos.producto(empresaId, linea.getProductoId()) + " de la linea");
        }
        if (!contenedor.getUnidad().getId().equals(linea.getUnidad().getId())) {
            throw new OperacionInvalidaException(nombre + " esta en " + contenedor.getUnidad().getNombre()
                    + " y la linea pide " + linea.getUnidad().getNombre());
        }
        if (!ESTADOS_SURTIBLES.contains(contenedor.getEstado().getCodigo())) {
            throw new OperacionInvalidaException(nombre + " esta en estado " + contenedor.getEstado().getCodigo()
                    + " y no permite picking");
        }
    }
}
