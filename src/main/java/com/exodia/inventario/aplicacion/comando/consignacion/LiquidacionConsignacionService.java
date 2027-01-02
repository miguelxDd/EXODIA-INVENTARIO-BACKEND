package com.exodia.inventario.aplicacion.comando.consignacion;

import com.exodia.inventario.aplicacion.comando.ComandoUnico;
import com.exodia.inventario.aplicacion.comando.OperacionService;
import com.exodia.inventario.aplicacion.comando.RespaldoService;
import com.exodia.inventario.aplicacion.comando.costeo.ClasificadorOrigenCosto;
import com.exodia.inventario.aplicacion.comando.costeo.CosteoService;
import com.exodia.inventario.aplicacion.comando.costeo.DatosValoracion;
import com.exodia.inventario.domain.enums.ReferenciaRespaldo;
import com.exodia.inventario.domain.enums.TipoOperacionCodigo;
import com.exodia.inventario.domain.enums.TipoRecepcion;
import com.exodia.inventario.domain.enums.TipoReferencia;
import com.exodia.inventario.domain.modelo.contenedor.Contenedor;
import com.exodia.inventario.domain.modelo.contenedor.Operacion;
import com.exodia.inventario.exception.ConsumoCambiadoException;
import com.exodia.inventario.exception.ConsumoYaLiquidadoException;
import com.exodia.inventario.exception.EntidadNoEncontradaException;
import com.exodia.inventario.exception.OperacionInvalidaException;
import com.exodia.inventario.infraestructura.integracion.EventosValorizacion;
import com.exodia.inventario.infraestructura.integracion.TerceroAdapter;
import com.exodia.inventario.interfaz.dto.request.LiquidarConsignacionRequest;
import com.exodia.inventario.interfaz.dto.response.LiquidacionConsignacionResponse;
import com.exodia.inventario.repository.consignacion.ConsignacionRepository;
import com.exodia.inventario.repository.contenedor.ContenedorRepository;
import com.exodia.inventario.repository.contenedor.OperacionRepository;
import com.exodia.inventario.repository.projection.ConsumoConsignado;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.TreeMap;
import java.util.TreeSet;

/** Al liquidar, lo consumido pasa a ser una compra y su consumo: la existencia no cambia. */
@Service
@RequiredArgsConstructor
public class LiquidacionConsignacionService {

    public static final String COMANDO = "LIQUIDACION_CONSIGNACION";

    private final ComandoUnico comandos;
    private final ConsignacionRepository consignaciones;
    private final ContenedorRepository contenedores;
    private final OperacionRepository movimientos;
    private final OperacionService operaciones;
    private final CosteoService costeo;
    private final RespaldoService respaldos;
    private final TerceroAdapter terceros;
    private final ClasificadorOrigenCosto clasificador;
    private final EventosValorizacion valorizados;

    @Transactional
    public LiquidacionConsignacionResponse liquidar(long empresaId, LiquidarConsignacionRequest datos) {
        return comandos.ejecutar(empresaId, COMANDO, datos.referencia(), datos, LiquidacionConsignacionResponse.class,
                () -> aplicar(empresaId, datos));
    }

    private LiquidacionConsignacionResponse aplicar(long empresaId, LiquidarConsignacionRequest datos) {
        var precios = new TreeMap<Long, BigDecimal>();
        var esperadas = new HashMap<Long, BigDecimal>();
        for (var linea : datos.movimientos()) {
            if (linea.cantidadBase() != null) esperadas.put(linea.movimientoId(), linea.cantidadBase());
            if (precios.put(linea.movimientoId(), linea.precioUnitario()) != null) {
                throw new OperacionInvalidaException("El movimiento " + linea.movimientoId() + " viene repetido");
            }
        }
        var consumos = consignaciones.consumos(empresaId, precios.keySet());
        var ajenos = new TreeSet<>(precios.keySet());
        consumos.forEach(c -> ajenos.remove(c.movimientoId()));
        if (!ajenos.isEmpty()) {
            throw new EntidadNoEncontradaException("Consumo en consignación", ajenos.first());
        }
        long proveedorId = datos.proveedorId() != null ? datos.proveedorId() : consumos.getFirst().proveedorId();
        if (consumos.stream().anyMatch(c -> c.proveedorId() != proveedorId)) {
            throw new OperacionInvalidaException("Una liquidación es de un solo proveedor");
        }

        var bloqueados = new HashMap<Long, Contenedor>();
        consumos.stream().map(ConsumoConsignado::contenedorId).sorted().distinct()
                .forEach(id -> bloqueados.put(id, contenedores.findByIdForUpdate(empresaId, id).orElseThrow()));
        costeo.bloquear(empresaId, consumos.stream().map(ConsumoConsignado::productoId).toList());
        // Ya bloqueado, una devolución de cliente no puede cambiar lo que queda por pagar.
        consumos = consignaciones.consumos(empresaId, precios.keySet());

        long liquidacionId = consignaciones.crearLiquidacion(empresaId, proveedorId, datos.referencia());
        respaldos.registrar(empresaId, ReferenciaRespaldo.CONSIGNACION, liquidacionId, datos.documento(),
                proveedorId);
        valorizados.nombrar(TipoReferencia.CONSIGNACION, liquidacionId, datos.referencia());
        var tercero = terceros.describir(empresaId, proveedorId).orElse(null);
        var origen = clasificador.clasificar(TipoRecepcion.CONSIGNACION,
                datos.documento() == null ? null : datos.documento().tipo(), tercero);

        var lineas = new ArrayList<LiquidacionConsignacionResponse.Linea>();
        BigDecimal total = BigDecimal.ZERO.setScale(2);
        for (var consumo : consumos) {
            BigDecimal precio = precios.get(consumo.movimientoId());
            BigDecimal esperada = esperadas.get(consumo.movimientoId());
            if (consumo.cantidad().signum() <= 0
                    || esperada != null && esperada.compareTo(consumo.cantidad()) != 0) {
                throw new ConsumoCambiadoException(consumo.movimientoId(), consumo.cantidad());
            }
            BigDecimal importe = consumo.cantidad().multiply(precio).setScale(2, RoundingMode.HALF_UP);
            if (!consignaciones.marcarLiquidado(empresaId, liquidacionId, consumo.movimientoId(), consumo.cantidad(),
                    precio, importe)) {
                throw new ConsumoYaLiquidadoException(consumo.movimientoId());
            }
            Contenedor contenedor = bloqueados.get(consumo.contenedorId());
            Operacion salida = movimientos.findById(consumo.movimientoId()).orElseThrow();
            operaciones.crearOperacion(contenedor, TipoOperacionCodigo.CONSIGNACION_COMPRA, consumo.cantidad(),
                    "Liquidación de consignación", TipoReferencia.CONSIGNACION, liquidacionId, consumo.movimientoId(),
                    new DatosValoracion(precio, null, origen, proveedorId,
                            tercero == null ? null : tercero.nombre(),
                            tercero == null ? null : tercero.codigoPais(), importe));
            operaciones.crearOperacion(contenedor, TipoOperacionCodigo.CONSIGNACION_CONSUMO, consumo.cantidad(),
                    "Liquidación de consignación", salida.getTipoReferencia(), salida.getReferenciaId(),
                    consumo.movimientoId(), DatosValoracion.importeFijo(importe));
            lineas.add(new LiquidacionConsignacionResponse.Linea(consumo.movimientoId(), consumo.productoId(),
                    consumo.cantidad(), importe));
            total = total.add(importe);
        }
        return new LiquidacionConsignacionResponse(liquidacionId, total, lineas);
    }
}
