package com.exodia.inventario.aplicacion.comando.consignacion;

import com.exodia.inventario.aplicacion.comando.ComandoUnico;
import com.exodia.inventario.aplicacion.comando.OperacionService;
import com.exodia.inventario.aplicacion.consulta.StockQueryService;
import com.exodia.inventario.domain.enums.TipoOperacionCodigo;
import com.exodia.inventario.domain.enums.TipoReferencia;
import com.exodia.inventario.domain.modelo.contenedor.Contenedor;
import com.exodia.inventario.exception.EntidadNoEncontradaException;
import com.exodia.inventario.exception.OperacionInvalidaException;
import com.exodia.inventario.exception.StockInsuficienteException;
import com.exodia.inventario.interfaz.dto.request.DevolverConsignacionRequest;
import com.exodia.inventario.interfaz.dto.response.DevolucionConsignacionResponse;
import com.exodia.inventario.repository.consignacion.ConsignacionRepository;
import com.exodia.inventario.repository.contenedor.ContenedorRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.TreeMap;

/** Sale lo que sigue siendo del proveedor: no es consumo y no se paga. */
@Service
@RequiredArgsConstructor
public class DevolucionConsignacionService {

    public static final String COMANDO = "DEVOLUCION_CONSIGNACION";

    private final ComandoUnico comandos;
    private final ConsignacionRepository consignaciones;
    private final ContenedorRepository contenedores;
    private final StockQueryService stock;
    private final OperacionService operaciones;

    @Transactional
    public DevolucionConsignacionResponse devolver(long empresaId, String clave, DevolverConsignacionRequest datos) {
        return comandos.ejecutar(empresaId, COMANDO, clave, datos, DevolucionConsignacionResponse.class,
                () -> aplicar(empresaId, datos));
    }

    private DevolucionConsignacionResponse aplicar(long empresaId, DevolverConsignacionRequest datos) {
        var pedido = new TreeMap<Long, BigDecimal>();
        datos.lineas().forEach(l -> pedido.merge(l.contenedorId(), l.cantidad(), BigDecimal::add));

        var bloqueados = new ArrayList<Contenedor>();
        pedido.keySet().forEach(id -> bloqueados.add(contenedores.findByIdForUpdate(empresaId, id)
                .orElseThrow(() -> new EntidadNoEncontradaException("Contenedor", id))));
        for (var contenedor : bloqueados) {
            if (!contenedor.getBodega().getId().equals(datos.bodegaId())
                    || !datos.proveedorId().equals(contenedor.getConsignanteId())) {
                throw new OperacionInvalidaException("El contenedor " + contenedor.getCodigoBarras()
                        + " no es mercadería consignada por ese proveedor en esa bodega");
            }
            BigDecimal cantidad = pedido.get(contenedor.getId());
            BigDecimal disponible = stock.obtenerStockDisponible(contenedor.getId());
            if (cantidad.compareTo(disponible) > 0) {
                throw new StockInsuficienteException(contenedor.getId(), cantidad, disponible);
            }
        }

        long id = consignaciones.crearDevolucion(empresaId, datos.proveedorId(), datos.bodegaId(),
                datos.comentarios());
        String numero = "DC-%06d".formatted(id);
        var lineas = bloqueados.stream().map(c -> {
            var operacion = operaciones.crearOperacion(c, TipoOperacionCodigo.DEVOLUCION_CONSIGNACION,
                    pedido.get(c.getId()), "Devolución de consignación " + numero,
                    TipoReferencia.DEVOLUCION_CONSIGNACION, id, null);
            return new DevolucionConsignacionResponse.Linea(operacion.getId(), c.getId(), c.getProductoId(),
                    pedido.get(c.getId()));
        }).toList();
        return new DevolucionConsignacionResponse(id, numero, datos.bodegaId(), datos.proveedorId(), lineas);
    }
}
