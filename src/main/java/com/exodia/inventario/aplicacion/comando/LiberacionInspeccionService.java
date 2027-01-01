package com.exodia.inventario.aplicacion.comando;

import com.exodia.inventario.aplicacion.comando.almacen.UbicacionesDeBodega;
import com.exodia.inventario.aplicacion.comando.costeo.CosteoService;
import com.exodia.inventario.aplicacion.comando.ingreso.GuardiaIngreso;
import com.exodia.inventario.aplicacion.comando.ingreso.Ingreso;
import com.exodia.inventario.aplicacion.comando.merma.DivisorContenedor;
import com.exodia.inventario.aplicacion.consulta.StockQueryService;
import com.exodia.inventario.domain.enums.EstadoContenedorCodigo;
import com.exodia.inventario.domain.enums.TipoOperacionCodigo;
import com.exodia.inventario.domain.enums.TipoReferencia;
import com.exodia.inventario.domain.enums.UbicacionPorDefecto;
import com.exodia.inventario.domain.modelo.catalogo.EstadoContenedor;
import com.exodia.inventario.domain.modelo.contenedor.Contenedor;
import com.exodia.inventario.exception.OperacionInvalidaException;
import com.exodia.inventario.interfaz.dto.request.LiberarInspeccionRequest;
import com.exodia.inventario.interfaz.dto.response.LiberacionInspeccionResponse;
import com.exodia.inventario.repository.catalogo.EstadoContenedorRepository;
import com.exodia.inventario.repository.contenedor.ContenedorRepository;
import com.exodia.inventario.repository.recepcion.RecepcionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;

/** Lo aceptado sale de cuarentena a la ubicación de recibo; lo demás se queda donde está. */
@Service
@RequiredArgsConstructor
public class LiberacionInspeccionService {

    private static final String COMANDO = "LIBERACION_INSPECCION";

    private final ComandoUnico comandos;
    private final RecepcionRepository recepciones;
    private final ContenedorRepository contenedores;
    private final EstadoContenedorRepository estados;
    private final StockQueryService stock;
    private final OperacionService operaciones;
    private final CosteoService costeo;
    private final DivisorContenedor divisor;
    private final UbicacionesDeBodega ubicaciones;
    private final GuardiaIngreso guardia;

    @Transactional
    public LiberacionInspeccionResponse liberar(long empresaId, String clave, LiberarInspeccionRequest datos) {
        return comandos.ejecutar(empresaId, COMANDO, clave, datos, LiberacionInspeccionResponse.class,
                () -> aplicar(empresaId, datos));
    }

    private LiberacionInspeccionResponse aplicar(long empresaId, LiberarInspeccionRequest datos) {
        var disponible = estados.findByCodigo(EstadoContenedorCodigo.DISPONIBLE.getCodigo())
                .orElseThrow(() -> new OperacionInvalidaException("Estado DISPONIBLE no encontrado en catálogo"));
        costeo.bloquear(empresaId, datos.lineas().stream().map(LiberarInspeccionRequest.Linea::productoId).toList());
        var liberado = new ArrayList<LiberacionInspeccionResponse.Linea>();
        for (var linea : datos.lineas()) {
            BigDecimal pendiente = linea.cantidad();
            for (Long id : recepciones.enCuarentenaDeOrden(empresaId, datos.ordenId(), linea.productoId())) {
                if (pendiente.signum() <= 0) break;
                Contenedor contenedor = contenedores.findByIdForUpdate(empresaId, id).orElseThrow();
                BigDecimal parte = pendiente.min(stock.obtenerStockDisponible(id));
                if (parte.signum() <= 0) continue;
                mover(contenedor, parte, disponible, datos.motivo());
                pendiente = pendiente.subtract(parte);
            }
            liberado.add(new LiberacionInspeccionResponse.Linea(linea.productoId(),
                    linea.cantidad().subtract(pendiente)));
        }
        return new LiberacionInspeccionResponse(liberado);
    }

    private void mover(Contenedor origen, BigDecimal cantidad, EstadoContenedor disponible, String motivo) {
        var recibo = ubicaciones.elegir(origen.getBodega().getId(), UbicacionPorDefecto.RECIBO).efectiva();
        var destino = recibo == null ? origen.getUbicacion() : recibo;
        boolean entero = cantidad.compareTo(stock.obtenerStockContenedor(origen.getId())) == 0;
        var desde = origen.getUbicacion();
        salida(origen, cantidad, motivo);
        Contenedor liberado = origen;
        if (!entero) liberado = divisor.crearParte(origen, destino);
        liberado.setUbicacion(destino);
        liberado.setEstado(disponible);
        guardia.exigir(new Ingreso(liberado, desde, destino, motivo));
        contenedores.save(liberado);
        operaciones.crearOperacion(liberado, TipoOperacionCodigo.ENTRADA_MOVIMIENTO, cantidad, motivo,
                TipoReferencia.MOVIMIENTO, liberado.getId(), null);
    }

    private void salida(Contenedor contenedor, BigDecimal cantidad, String motivo) {
        operaciones.crearOperacion(contenedor, TipoOperacionCodigo.SALIDA_MOVIMIENTO, cantidad, motivo,
                TipoReferencia.MOVIMIENTO, contenedor.getId(), null);
    }
}
