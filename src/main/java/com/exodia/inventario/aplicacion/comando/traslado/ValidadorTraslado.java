package com.exodia.inventario.aplicacion.comando.traslado;

import com.exodia.inventario.aplicacion.comando.ingreso.GuardiaIngreso;
import com.exodia.inventario.aplicacion.comando.ingreso.Ingreso;
import com.exodia.inventario.aplicacion.consulta.StockQueryService;
import com.exodia.inventario.domain.enums.TipoTransferencia;
import com.exodia.inventario.domain.modelo.contenedor.Contenedor;
import com.exodia.inventario.domain.modelo.transferencia.Transferencia;
import com.exodia.inventario.domain.modelo.transferencia.TransferenciaLinea;
import com.exodia.inventario.domain.politica.PoliticaDeduccionStock;
import com.exodia.inventario.exception.EntidadNoEncontradaException;
import com.exodia.inventario.exception.OperacionInvalidaException;
import com.exodia.inventario.exception.StockInsuficienteException;
import com.exodia.inventario.repository.contenedor.ContenedorRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class ValidadorTraslado {

    private final ContenedorRepository contenedores;
    private final StockQueryService stock;
    private final PoliticaDeduccionStock politicaDeduccion;
    private final GuardiaIngreso guardia;
    private final com.exodia.inventario.aplicacion.comando.consignacion.PoliticaPropiedad propiedad;

    public void exigirContenedores(Transferencia transferencia) {
        if (transferencia.getTipoTransferencia() != TipoTransferencia.POR_CONTENEDOR) {
            return;
        }
        Map<Long, BigDecimal> pedido = new HashMap<>();
        for (TransferenciaLinea linea : transferencia.getLineas()) {
            Contenedor contenedor = contenedor(transferencia, linea);
            guardia.exigir(new Ingreso(contenedor, contenedor.getUbicacion(), null, transferencia.getComentarios()));
            propiedad.exigir(contenedor, transferencia.getBodegaDestino());
            BigDecimal total = pedido.merge(contenedor.getId(), linea.getCantidadSolicitada(), BigDecimal::add);
            BigDecimal disponible = stock.obtenerStockDisponible(contenedor.getId());
            if (!politicaDeduccion.evaluar(contenedor.getEstado().getCodigo(), disponible, total).valido()) {
                throw new StockInsuficienteException(contenedor.getId(), total, disponible);
            }
        }
    }

    /** Al crear no se exige: el despacho sigue siendo quien rechaza producto o unidad distintos. */
    public void exigirLineasCoherentes(Transferencia transferencia) {
        if (transferencia.getTipoTransferencia() != TipoTransferencia.POR_CONTENEDOR) {
            return;
        }
        for (TransferenciaLinea linea : transferencia.getLineas()) {
            Contenedor contenedor = contenedor(transferencia, linea);
            if (!contenedor.getProductoId().equals(linea.getProductoId())) {
                throw new OperacionInvalidaException("El contenedor " + contenedor.getCodigoBarras() + " es de otro producto: no coincide con producto de la línea");
            }
            if (!contenedor.getUnidad().getId().equals(linea.getUnidad().getId())) {
                throw new OperacionInvalidaException("El contenedor " + contenedor.getCodigoBarras() + " está en otra unidad: no coincide con unidad de la línea");
            }
        }
    }

    private Contenedor contenedor(Transferencia transferencia, TransferenciaLinea linea) {
        if (linea.getContenedorId() == null) {
            throw new OperacionInvalidaException("Hay líneas sin contenedor, y el traslado por contenedor lo exige");
        }
        Contenedor contenedor = contenedores.findById(linea.getContenedorId())
                .filter(c -> c.getEmpresa().getId().equals(transferencia.getEmpresa().getId()))
                .filter(c -> Boolean.TRUE.equals(c.getActivo()))
                .orElseThrow(() -> new EntidadNoEncontradaException("Contenedor", linea.getContenedorId()));
        if (!contenedor.getBodega().getId().equals(transferencia.getBodegaOrigen().getId())) {
            throw new OperacionInvalidaException("El contenedor " + contenedor.getCodigoBarras() + " no está en la bodega de origen "
                    + transferencia.getBodegaOrigen().getCodigo());
        }
        return contenedor;
    }
}
