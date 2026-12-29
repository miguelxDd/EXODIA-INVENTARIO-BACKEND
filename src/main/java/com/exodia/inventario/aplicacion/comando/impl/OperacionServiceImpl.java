package com.exodia.inventario.aplicacion.comando.impl;

import com.exodia.inventario.aplicacion.comando.OperacionService;
import com.exodia.inventario.aplicacion.comando.VigilanteStockMinimo;
import com.exodia.inventario.aplicacion.comando.costeo.CosteoService;
import com.exodia.inventario.aplicacion.comando.costeo.DatosValoracion;
import com.exodia.inventario.aplicacion.comando.costeo.RelojInventario;
import com.exodia.inventario.domain.enums.ClaseCosto;
import com.exodia.inventario.domain.enums.TipoOperacionCodigo;
import com.exodia.inventario.domain.enums.TipoReferencia;
import com.exodia.inventario.domain.modelo.catalogo.TipoOperacion;
import com.exodia.inventario.domain.modelo.contenedor.Contenedor;
import com.exodia.inventario.domain.modelo.contenedor.Operacion;
import com.exodia.inventario.domain.servicio.CalculadorStock;
import com.exodia.inventario.exception.OperacionInvalidaException;
import com.exodia.inventario.repository.catalogo.TipoOperacionRepository;
import com.exodia.inventario.repository.contenedor.OperacionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * Implementacion del servicio central de operaciones del kardex.
 * Punto unico obligatorio para toda creacion de operaciones.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class OperacionServiceImpl implements OperacionService {

    private final com.exodia.inventario.aplicacion.acceso.AlcanceBodegas alcanceBodegas;
    private final OperacionRepository operacionRepository;
    private final TipoOperacionRepository tipoOperacionRepository;
    private final CalculadorStock calculadorStock;
    private final ActualizadorEstadoContenedor estadoContenedor;
    private final CosteoService costeo;
    private final RelojInventario reloj;
    private final VigilanteStockMinimo minimos;

    @Override
    @Transactional
    public Operacion crearOperacion(Contenedor contenedor,
                                     TipoOperacionCodigo tipoCodigo,
                                     BigDecimal cantidad,
                                     String comentarios,
                                     TipoReferencia tipoReferencia,
                                     Long referenciaId,
                                     Long referenciaLineaId) {
        return crearOperacion(contenedor, tipoCodigo, cantidad, comentarios, tipoReferencia, referenciaId,
                referenciaLineaId, DatosValoracion.ninguno());
    }

    @Override
    @Transactional
    public Operacion crearOperacion(Contenedor contenedor,
                                     TipoOperacionCodigo tipoCodigo,
                                     BigDecimal cantidad,
                                     String comentarios,
                                     TipoReferencia tipoReferencia,
                                     Long referenciaId,
                                     Long referenciaLineaId,
                                     DatosValoracion datos) {
        Operacion operacion = mover(contenedor, tipoCodigo, cantidad, comentarios, tipoReferencia, referenciaId,
                referenciaLineaId);
        costeo.valorizar(operacion, tipoCodigo, cantidad, datos,
                RelojInventario.fecha(operacion.getFechaOperacion()));
        return operacion;
    }

    @Override
    @Transactional
    public Operacion crearSinValorizar(Contenedor contenedor, TipoOperacionCodigo tipoCodigo, BigDecimal cantidad,
                                       String comentarios, TipoReferencia tipoReferencia, Long referenciaId) {
        return mover(contenedor, tipoCodigo, cantidad, comentarios, tipoReferencia, referenciaId, null);
    }

    private Operacion mover(Contenedor contenedor, TipoOperacionCodigo tipoCodigo, BigDecimal cantidad,
                            String comentarios, TipoReferencia tipoReferencia, Long referenciaId,
                            Long referenciaLineaId) {

        validarParametros(contenedor, tipoCodigo, cantidad);
        // Red de seguridad: ningún caso de uso mueve stock fuera del alcance.
        alcanceBodegas.exigirBodega(contenedor.getEmpresa().getId(), contenedor.getBodega().getId());

        TipoOperacion tipoOperacion = tipoOperacionRepository.findByCodigo(tipoCodigo.getCodigo())
                .orElseThrow(() -> new OperacionInvalidaException(
                        "Tipo de operación no encontrado en catálogo: " + tipoCodigo.getCodigo()));

        BigDecimal cantidadConSigno = calculadorStock.aplicarSigno(cantidad, tipoCodigo.getSigno());

        if (ClaseCosto.de(tipoCodigo) != ClaseCosto.INTERNO) {
            costeo.bloquear(contenedor.getEmpresa().getId(), List.of(contenedor.getProductoId()));
        }
        OffsetDateTime ahora = reloj.ahora();

        Operacion operacion = Operacion.builder()
                .empresa(contenedor.getEmpresa())
                .contenedor(contenedor)
                .codigoBarras(contenedor.getCodigoBarras())
                .productoId(contenedor.getProductoId())
                .bodega(contenedor.getBodega())
                .ubicacion(contenedor.getUbicacion())
                .unidad(contenedor.getUnidad())
                .tipoOperacion(tipoOperacion)
                .cantidad(cantidadConSigno)
                .precioUnitario(contenedor.getPrecioUnitario())
                .numeroLote(contenedor.getNumeroLote())
                .fechaVencimiento(contenedor.getFechaVencimiento())
                .proveedorId(contenedor.getProveedorId())
                .tipoReferencia(tipoReferencia)
                .referenciaId(referenciaId)
                .referenciaLineaId(referenciaLineaId)
                .comentarios(comentarios)
                .fechaOperacion(ahora)
                .build();

        operacion = operacionRepository.save(operacion);
        estadoContenedor.sincronizar(contenedor);
        minimos.anotar(contenedor.getEmpresa().getId(), contenedor.getBodega().getId(), contenedor.getProductoId());

        log.info("Operacion {} creada: tipo={}, contenedor={}, cantidad={}, barcode={}",
                operacion.getId(), tipoCodigo.getCodigo(),
                contenedor.getId(), cantidadConSigno.toPlainString(),
                contenedor.getCodigoBarras());

        return operacion;
    }

    @Override
    @Transactional
    public Operacion crearOperacion(Contenedor contenedor,
                                     TipoOperacionCodigo tipoCodigo,
                                     BigDecimal cantidad,
                                     String comentarios) {
        return crearOperacion(contenedor, tipoCodigo, cantidad, comentarios, null, null, null);
    }

    private void validarParametros(Contenedor contenedor,
                                    TipoOperacionCodigo tipoCodigo,
                                    BigDecimal cantidad) {
        if (contenedor == null) {
            throw new OperacionInvalidaException("El contenedor no puede ser nulo");
        }
        if (tipoCodigo == null) {
            throw new OperacionInvalidaException("El tipo de operación no puede ser nulo");
        }
        if (cantidad == null || cantidad.compareTo(BigDecimal.ZERO) <= 0) {
            throw new OperacionInvalidaException(
                    "La cantidad debe ser mayor a cero: " + cantidad);
        }
    }
}
