package com.exodia.inventario.aplicacion.comando;

import com.exodia.inventario.aplicacion.comando.costeo.CosteoService;
import com.exodia.inventario.aplicacion.comando.costeo.DatosValoracion;
import com.exodia.inventario.domain.enums.OrigenCosto;
import com.exodia.inventario.domain.enums.ReferenciaRespaldo;
import com.exodia.inventario.domain.enums.TipoOperacionCodigo;
import com.exodia.inventario.domain.enums.TipoReferencia;
import com.exodia.inventario.domain.modelo.contenedor.Operacion;
import com.exodia.inventario.domain.servicio.EquivalenciaUnidad;
import com.exodia.inventario.domain.vo.SaldoCosto;
import com.exodia.inventario.exception.OperacionInvalidaException;
import com.exodia.inventario.interfaz.dto.request.CrearAjusteCostoRequest;
import com.exodia.inventario.interfaz.dto.response.AjusteCostoResponse;
import com.exodia.inventario.repository.contenedor.ContenedorRepository;
import com.exodia.inventario.repository.costeo.AjusteCostoRepository;
import com.exodia.inventario.repository.costeo.CostoRepository;
import com.exodia.inventario.repository.costeo.RespaldoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;

/**
 * La parte de una diferencia de compra que sigue en existencia revaloriza el inventario; la de lo ya
 * consumido queda como variación.
 */
@Service
@RequiredArgsConstructor
public class AjusteCostoService {

    public static final String COMANDO = "AJUSTE_COSTO";

    private final ComandoUnico comandos;
    private final CosteoService costeo;
    private final CostoRepository costos;
    private final AjusteCostoRepository ajustes;
    private final RespaldoRepository respaldos;
    private final ContenedorRepository contenedores;
    private final OperacionService operaciones;
    private final EquivalenciaUnidad equivalencias;

    @Transactional
    public AjusteCostoResponse registrar(long empresaId, String clave, CrearAjusteCostoRequest datos) {
        return comandos.ejecutar(empresaId, COMANDO, clave, datos, AjusteCostoResponse.class,
                () -> aplicar(empresaId, clave, datos));
    }

    private AjusteCostoResponse aplicar(long empresaId, String clave, CrearAjusteCostoRequest datos) {
        var originales = new LinkedHashMap<Long, AjusteCostoRepository.Aplicado>();
        if (datos.revierte() != null) {
            ajustes.de(empresaId, datos.revierte()).forEach(a -> originales.put(a.productoId(), a));
            if (originales.isEmpty()) throw new OperacionInvalidaException("No existe el ajuste que se quiere deshacer");
        }
        var lineas = datos.lineas().stream()
                .sorted(Comparator.comparing(CrearAjusteCostoRequest.Linea::productoId)).toList();
        costeo.bloquear(empresaId, lineas.stream().map(CrearAjusteCostoRequest.Linea::productoId).toList());

        var respuesta = new ArrayList<AjusteCostoResponse.Linea>();
        for (var linea : lineas) {
            BigDecimal diferencia = linea.diferencia();
            BigDecimal pedido;
            var producto = costos.buscar(empresaId, linea.productoId()).orElse(null);
            if (datos.revierte() == null) {
                pedido = producto == null ? BigDecimal.ZERO : proporcion(empresaId, linea, producto);
            } else {
                var original = originales.get(linea.productoId());
                if (original == null) throw new OperacionInvalidaException("Ese producto no estaba en el ajuste original");
                diferencia = original.capitalizado().add(original.variacion()).negate();
                pedido = original.capitalizado().negate();
            }
            // El valor de un producto nunca queda negativo: lo que no quepa es variación.
            BigDecimal piso = producto == null ? BigDecimal.ZERO
                    : producto.saldo().importe().setScale(2, RoundingMode.DOWN).negate();
            BigDecimal capitalizado = pedido.max(piso);
            var contenedor = capitalizado.signum() == 0 ? null
                    : ajustes.contenedor(empresaId, linea.productoId()).flatMap(contenedores::findById).orElse(null);
            if (contenedor == null) capitalizado = BigDecimal.ZERO.setScale(2);
            BigDecimal variacion = diferencia.subtract(capitalizado);

            long id = ajustes.insertar(empresaId, clave, datos.ordenId(), linea.productoId(), diferencia,
                    capitalizado, variacion);
            if (contenedor != null) {
                respaldos.insertar(empresaId, ReferenciaRespaldo.AJUSTE_COSTO, id,
                        new RespaldoRepository.Respaldo(datos.documento().tipo(), datos.documento().numero(),
                                datos.documento().fecha(), datos.proveedorId()),
                        datos.proveedorNombre(), null, null);
                Operacion operacion = operaciones.crearOperacion(contenedor, TipoOperacionCodigo.AJUSTE_INFORMATIVO,
                        BigDecimal.ONE, "Costo según factura " + datos.documento().numero(),
                        TipoReferencia.AJUSTE_COSTO, id, null,
                        DatosValoracion.revalorizar(capitalizado, OrigenCosto.AJUSTE_COSTO_COMPRA));
                ajustes.enlazar(id, operacion.getId());
            }
            respuesta.add(new AjusteCostoResponse.Linea(linea.productoId(), capitalizado, variacion));
        }
        return new AjusteCostoResponse(respuesta);
    }

    private BigDecimal proporcion(long empresaId, CrearAjusteCostoRequest.Linea linea,
                                  CostoRepository.Producto producto) {
        BigDecimal cantidad = equivalencias
                .resolver(empresaId, linea.productoId(), linea.unidadId(), producto.unidadBaseId())
                .orElseThrow(() -> new OperacionInvalidaException("No hay conversión a la unidad base del producto"))
                .convertir(linea.cantidad(), SaldoCosto.ESCALA);
        BigDecimal existencia = producto.saldo().cantidad().max(BigDecimal.ZERO);
        if (existencia.compareTo(cantidad) >= 0) return linea.diferencia();
        return linea.diferencia().multiply(existencia).divide(cantidad, 2, RoundingMode.HALF_UP);
    }
}
