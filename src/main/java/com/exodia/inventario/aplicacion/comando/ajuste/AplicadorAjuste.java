package com.exodia.inventario.aplicacion.comando.ajuste;

import com.exodia.inventario.aplicacion.comando.OperacionService;
import com.exodia.inventario.aplicacion.comando.costeo.DatosValoracion;
import com.exodia.inventario.aplicacion.consulta.StockQueryService;
import com.exodia.inventario.domain.enums.TipoOperacionCodigo;
import com.exodia.inventario.domain.enums.TipoReferencia;
import com.exodia.inventario.domain.evento.StockAjustadoEvent;
import com.exodia.inventario.domain.modelo.ajuste.Ajuste;
import com.exodia.inventario.domain.modelo.ajuste.AjusteLinea;
import com.exodia.inventario.domain.modelo.contenedor.Contenedor;
import com.exodia.inventario.domain.modelo.contenedor.Operacion;
import com.exodia.inventario.domain.politica.PoliticaDeduccionStock;
import com.exodia.inventario.repository.contenedor.ContenedorRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Component
@RequiredArgsConstructor
public class AplicadorAjuste {

    private final OperacionService operacionService;
    private final StockQueryService stockQueryService;
    private final ContenedorRepository contenedorRepository;
    private final PoliticaDeduccionStock politicaDeduccionStock;
    private final ApplicationEventPublisher eventPublisher;

    public PoliticaDeduccionStock.ResultadoValidacion evaluarDeduccion(Contenedor contenedor, BigDecimal cantidad) {
        return politicaDeduccionStock.evaluar(contenedor.getEstado().getCodigo(),
                stockQueryService.obtenerStockDisponible(contenedor.getId()), cantidad);
    }

    public BigDecimal existencia(Contenedor contenedor) {
        return stockQueryService.obtenerStockContenedor(contenedor.getId());
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void aplicar(Ajuste ajuste, AjusteLinea linea) {
        Contenedor contenedor = linea.getContenedor();
        Long empresaId = ajuste.getEmpresa().getId();
        BigDecimal stockActual = stockQueryService.obtenerStockContenedor(contenedor.getId());
        BigDecimal precioActual = contenedor.getPrecioUnitario();
        BigDecimal nueva = linea.getCantidadNueva();

        BigDecimal diferencia = BigDecimal.ZERO;
        Operacion operacion = null;
        if (nueva != null) {
            diferencia = nueva.subtract(stockActual);
            if (diferencia.signum() != 0) {
                operacion = operacionService.crearOperacion(
                        contenedor,
                        diferencia.signum() > 0 ? TipoOperacionCodigo.AJUSTE_POSITIVO
                                : TipoOperacionCodigo.AJUSTE_NEGATIVO,
                        diferencia.abs(),
                        "Ajuste " + ajuste.getNumeroAjuste() + ": " + ajuste.getMotivo(),
                        TipoReferencia.AJUSTE,
                        ajuste.getId(),
                        null);
                eventPublisher.publishEvent(new StockAjustadoEvent(
                        ajuste.getId(), empresaId, contenedor.getId(),
                        contenedor.getProductoId(), contenedor.getBodega().getId(), stockActual, nueva));
            }
        }

        BigDecimal precioNuevo = linea.getPrecioNuevo();
        if (precioNuevo != null && precioNuevo.compareTo(precioActual) != 0) {
            if (contenedor.getConsignanteId() != null) {
                throw new com.exodia.inventario.exception.OperacionInvalidaException(
                        "Lo consignado no tiene precio propio: se fija al liquidar");
            }
            contenedor.setPrecioUnitario(precioNuevo);
            contenedorRepository.save(contenedor);

            BigDecimal existencia = nueva != null ? nueva : stockActual;
            Operacion informativa = operacionService.crearOperacion(
                    contenedor,
                    TipoOperacionCodigo.AJUSTE_INFORMATIVO,
                    BigDecimal.ONE,
                    "Ajuste precio " + ajuste.getNumeroAjuste()
                            + ": " + precioActual.toPlainString() + " -> " + precioNuevo.toPlainString(),
                    TipoReferencia.AJUSTE,
                    ajuste.getId(),
                    null,
                    DatosValoracion.revalorizar(precioNuevo.subtract(precioActual).multiply(existencia)));
            if (operacion == null) {
                operacion = informativa;
            }
        }

        linea.setCantidadAnterior(stockActual);
        linea.setCantidadAjuste(diferencia);
        linea.setPrecioAnterior(precioActual);
        linea.setOperacion(operacion);
    }
}
