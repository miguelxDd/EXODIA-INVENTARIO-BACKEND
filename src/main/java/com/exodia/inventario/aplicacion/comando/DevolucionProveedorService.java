package com.exodia.inventario.aplicacion.comando;

import com.exodia.inventario.aplicacion.acceso.AlcanceBodegas;
import com.exodia.inventario.aplicacion.comando.costeo.CosteoService;
import com.exodia.inventario.aplicacion.comando.costeo.DatosValoracion;
import com.exodia.inventario.aplicacion.comando.costeo.RelojInventario;
import com.exodia.inventario.aplicacion.consulta.StockQueryService;
import com.exodia.inventario.domain.enums.OrigenCosto;
import com.exodia.inventario.domain.enums.ReferenciaRespaldo;
import com.exodia.inventario.domain.enums.TipoOperacionCodigo;
import com.exodia.inventario.domain.enums.TipoReferencia;
import com.exodia.inventario.domain.modelo.contenedor.Contenedor;
import com.exodia.inventario.domain.modelo.contenedor.Operacion;
import com.exodia.inventario.domain.servicio.EquivalenciaUnidad;
import com.exodia.inventario.exception.EntidadNoEncontradaException;
import com.exodia.inventario.exception.OperacionInvalidaException;
import com.exodia.inventario.exception.StockInsuficienteException;
import com.exodia.inventario.infraestructura.integracion.ComprasAdapter;
import com.exodia.inventario.interfaz.dto.request.DespachoDevolucionRequest;
import com.exodia.inventario.interfaz.dto.request.DocumentoRequest;
import com.exodia.inventario.interfaz.dto.response.DevolucionDespachadaResponse;
import com.exodia.inventario.interfaz.dto.response.DevolucionPendienteResponse;
import com.exodia.inventario.repository.contenedor.ContenedorRepository;
import com.exodia.inventario.repository.contenedor.DevolucionStockRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** La salida física de una devolución que Compras aprobó, al costo promedio vigente. */
@Service
@RequiredArgsConstructor
public class DevolucionProveedorService {

    public static final String COMANDO = "DEVOLUCION_PROVEEDOR";
    private static final String REINTEGRO = "REINTEGRO_DEVOLUCION";

    private final ComprasAdapter compras;
    private final ComandoUnico comandos;
    private final ContenedorRepository contenedores;
    private final DevolucionStockRepository existencias;
    private final OperacionService operaciones;
    private final CosteoService costeo;
    private final StockQueryService stock;
    private final EquivalenciaUnidad equivalencias;
    private final AlcanceBodegas alcanceBodegas;
    private final RespaldoService respaldos;

    public List<DevolucionPendienteResponse> pendientes(long empresaId) {
        var visibles = alcanceBodegas.visibles(empresaId);
        return compras.devolucionesPorDespachar(empresaId).stream()
                .filter(d -> visibles.isEmpty() || visibles.contains(d.bodegaId()))
                .map(d -> respuesta(d, List.of())).toList();
    }

    public DevolucionPendienteResponse obtener(long empresaId, long id) {
        var devolucion = porDespachar(empresaId, id);
        var candidatos = existencias.candidatos(empresaId, devolucion.bodegaId(),
                        devolucion.lineas().stream().map(ComprasAdapter.LineaDevolucion::productoId).toList()).stream()
                .map(c -> new DevolucionPendienteResponse.Contenedor(c.contenedorId(), c.productoId(),
                        c.codigoBarras(), c.numeroLote(), c.fechaVencimiento(), c.ubicacion(), c.unidadId(),
                        c.unidad(), c.disponible()))
                .toList();
        return respuesta(devolucion, candidatos);
    }

    @Transactional
    public DevolucionDespachadaResponse despachar(long empresaId, long id, String clave,
                                                  DespachoDevolucionRequest datos) {
        var devolucion = porDespachar(empresaId, id);
        var lineas = devolucion.lineas().stream()
                .collect(Collectors.toMap(ComprasAdapter.LineaDevolucion::productoId, Function.identity()));
        var porContenedor = datos.lineas().stream().collect(Collectors.toMap(
                DespachoDevolucionRequest.Linea::contenedorId, DespachoDevolucionRequest.Linea::cantidad,
                BigDecimal::add));
        // todos bloqueados por id antes de leer saldos, para que dos salidas no se crucen
        var bloqueados = porContenedor.keySet().stream().sorted()
                .map(c -> contenedores.findByIdForUpdate(empresaId, c)
                        .orElseThrow(() -> new EntidadNoEncontradaException("Contenedor", c)))
                .toList();
        costeo.bloquear(empresaId, lineas.keySet());

        var sacado = new HashMap<Long, BigDecimal>();
        var costos = new LinkedHashMap<Long, BigDecimal>();
        for (Contenedor contenedor : bloqueados) {
            var linea = lineas.get(contenedor.getProductoId());
            if (linea == null) throw new OperacionInvalidaException("Hay un contenedor de un producto que no se devuelve");
            if (!contenedor.getBodega().getId().equals(devolucion.bodegaId())) {
                throw new OperacionInvalidaException("La devolución sale de otra bodega");
            }
            BigDecimal cantidad = porContenedor.get(contenedor.getId());
            BigDecimal disponible = stock.obtenerStockDisponible(contenedor.getId());
            if (cantidad.compareTo(disponible) > 0) {
                throw new StockInsuficienteException(contenedor.getProductoId(), cantidad, disponible);
            }
            sacado.merge(contenedor.getProductoId(),
                    enBase(empresaId, contenedor, linea.unidadBaseId(), cantidad), BigDecimal::add);
            Operacion operacion = operaciones.crearOperacion(contenedor, TipoOperacionCodigo.DEVOLUCION_PROVEEDOR,
                    cantidad, devolucion.numero() + ": " + devolucion.motivo(), TipoReferencia.DEVOLUCION_PROVEEDOR,
                    id, null);
            costos.merge(contenedor.getProductoId(), existencias.costo(operacion.getId()), BigDecimal::add);
        }
        for (var linea : devolucion.lineas()) {
            if (sacado.getOrDefault(linea.productoId(), BigDecimal.ZERO).compareTo(linea.cantidad()) != 0) {
                throw new OperacionInvalidaException("Lo que sale de cada producto debe ser lo aprobado: "
                        + linea.cantidad().stripTrailingZeros().toPlainString() + " en su unidad base");
            }
        }
        respaldos.registrar(empresaId, ReferenciaRespaldo.DEVOLUCION_PROVEEDOR, id,
                new DocumentoRequest("INTERNO", devolucion.numero(), LocalDate.now(RelojInventario.ZONA)),
                devolucion.proveedorId());
        costos.replaceAll((producto, costo) -> costo.setScale(2, RoundingMode.HALF_UP));
        // al final: si Compras no la acepta, nada de lo anterior queda
        compras.despacharDevolucion(empresaId, id, clave, costos);
        return new DevolucionDespachadaResponse(id, devolucion.numero(),
                costos.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add));
    }

    /** Compras anuló la devolución: vuelve a cada contenedor con el importe al que salió. */
    @Transactional
    public DevolucionDespachadaResponse reintegrar(long empresaId, long id) {
        return comandos.ejecutar(empresaId, REINTEGRO, String.valueOf(id), id, DevolucionDespachadaResponse.class,
                () -> {
                    var salidas = existencias.salidas(empresaId, id);
                    if (salidas.isEmpty()) throw new EntidadNoEncontradaException("Salida de la devolución", id);
                    var total = BigDecimal.ZERO;
                    var porContenedor = salidas.stream()
                            .sorted(Comparator.comparingLong(DevolucionStockRepository.Salida::contenedorId)).toList();
                    var bloqueados = porContenedor.stream().map(DevolucionStockRepository.Salida::contenedorId)
                            .distinct().map(c -> contenedores.findByIdForUpdate(empresaId, c).orElseThrow())
                            .collect(Collectors.toMap(Contenedor::getId, Function.identity()));
                    costeo.bloquear(empresaId, bloqueados.values().stream().map(Contenedor::getProductoId).toList());
                    for (var salida : porContenedor) {
                        operaciones.crearOperacion(bloqueados.get(salida.contenedorId()),
                                TipoOperacionCodigo.DEVOLUCION_ANULADA, salida.cantidad(), "Devolución anulada",
                                TipoReferencia.DEVOLUCION_PROVEEDOR, id, null,
                                new DatosValoracion(null, null, OrigenCosto.DEVOLUCION, null, null, null,
                                        salida.importe()));
                        total = total.add(salida.importe());
                    }
                    return new DevolucionDespachadaResponse(id, null, total.setScale(2, RoundingMode.HALF_UP));
                });
    }

    private BigDecimal enBase(long empresaId, Contenedor contenedor, Long unidadBaseId, BigDecimal cantidad) {
        if (unidadBaseId == null) return cantidad;
        return equivalencias.resolver(empresaId, contenedor.getProductoId(), contenedor.getUnidad().getId(),
                        unidadBaseId)
                .orElseThrow(() -> new OperacionInvalidaException("No hay conversión a la unidad base del producto"))
                .convertir(cantidad, 6);
    }

    private ComprasAdapter.Devolucion porDespachar(long empresaId, long id) {
        var devolucion = compras.devolucion(empresaId, id);
        alcanceBodegas.exigirBodega(empresaId, devolucion.bodegaId());
        if (!"APROBADA".equals(devolucion.estado())) {
            throw new OperacionInvalidaException("La devolución no está pendiente de despacho");
        }
        return devolucion;
    }

    private static DevolucionPendienteResponse respuesta(ComprasAdapter.Devolucion d,
                                                         List<DevolucionPendienteResponse.Contenedor> contenedores) {
        return new DevolucionPendienteResponse(d.id(), d.numero(), d.ordenNumero(), d.proveedorId(), d.bodegaId(),
                d.motivo(), d.lineas().stream().map(l -> new DevolucionPendienteResponse.Linea(l.productoId(),
                        l.unidadBaseId(), l.cantidad())).toList(), contenedores);
    }
}
