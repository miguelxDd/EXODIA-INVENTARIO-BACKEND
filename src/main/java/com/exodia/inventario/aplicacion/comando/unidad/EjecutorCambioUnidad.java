package com.exodia.inventario.aplicacion.comando.unidad;

import com.exodia.inventario.aplicacion.comando.OperacionService;
import com.exodia.inventario.aplicacion.comando.costeo.DatosValoracion;
import com.exodia.inventario.aplicacion.comando.costeo.RelojInventario;
import com.exodia.inventario.domain.enums.ReferenciaRespaldo;
import com.exodia.inventario.domain.enums.TipoOperacionCodigo;
import com.exodia.inventario.domain.enums.TipoReferencia;
import com.exodia.inventario.domain.modelo.catalogo.EstadoContenedor;
import com.exodia.inventario.domain.modelo.catalogo.Unidad;
import com.exodia.inventario.domain.modelo.contenedor.Contenedor;
import com.exodia.inventario.domain.servicio.EquivalenciaUnidad;
import com.exodia.inventario.domain.vo.Equivalencia;
import com.exodia.inventario.repository.costeo.RespaldoRepository;
import com.exodia.inventario.repository.extension.ConfiguracionProductoRepository;
import com.exodia.inventario.repository.unidad.CambioUnidadRepository;
import com.exodia.inventario.repository.unidad.CambioUnidadRepository.CambioUnidad;
import com.exodia.inventario.repository.unidad.CambioUnidadRepository.ReglaProducto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.HashMap;

/** Convierte las existencias de un producto. Quien llama ya tiene bloqueados el producto y sus contenedores. */
@Component
@RequiredArgsConstructor
public class EjecutorCambioUnidad {

    private final OperacionService operaciones;
    private final CambioUnidadRepository cambios;
    private final ConfiguracionProductoRepository configuraciones;
    private final EquivalenciaUnidad equivalencias;
    private final RespaldoRepository respaldos;
    private final RelojInventario reloj;

    @Transactional(propagation = Propagation.MANDATORY)
    public void ejecutar(long empresaId, CambioUnidad cambio, PlanCambioUnidad plan, Unidad nueva, Long usuario) {
        String comentario = "Cambio de unidad base " + cambio.numero();
        var estados = new HashMap<Long, EstadoContenedor>();
        for (var conversion : plan.contenedores()) {
            estados.put(conversion.contenedor().getId(), conversion.contenedor().getEstado());
            if (conversion.importe() != null) {
                mover(conversion.contenedor(), TipoOperacionCodigo.SALIDA_CAMBIO_UNIDAD,
                        conversion.cantidadAnterior(), conversion, cambio.id(), comentario);
            }
        }
        recrearReglas(empresaId, cambio);
        plan.contenedores().forEach(c -> {
            c.contenedor().setUnidad(nueva);
            c.contenedor().setPrecioUnitario(c.precioNuevo());
        });
        cambios.cambiarUnidadDelCosto(empresaId, cambio.productoId(), nueva.getId(), plan.ultimoCosto());
        for (var conversion : plan.contenedores()) {
            if (conversion.importe() != null) {
                mover(conversion.contenedor(), TipoOperacionCodigo.ENTRADA_CAMBIO_UNIDAD,
                        conversion.cantidadNueva(), conversion, cambio.id(), comentario);
            }
            // La salida total marca el contenedor como agotado: se conserva el estado que tenía.
            conversion.contenedor().setEstado(estados.get(conversion.contenedor().getId()));
        }
        plan.maximos().forEach(m -> {
            m.regla().setUnidad(nueva);
            m.regla().setStockMinimo(m.minimo());
            m.regla().setStockMaximo(m.maximo());
            m.regla().setPuntoReorden(m.reorden());
            m.regla().setStockActualCalculado(m.verificado());
        });
        configuraciones.findByEmpresaIdAndProductoId(empresaId, cambio.productoId())
                .ifPresent(c -> c.setUnidadBase(nueva));
        respaldos.insertar(empresaId, ReferenciaRespaldo.CAMBIO_UNIDAD, cambio.id(),
                new RespaldoRepository.Respaldo("INTERNO", cambio.numero(), reloj.hoy(), null), null, null, usuario);
    }

    private void mover(Contenedor contenedor, TipoOperacionCodigo tipo, BigDecimal cantidad,
                       PlanCambioUnidad.Conversion conversion, long cambioId, String comentario) {
        operaciones.crearOperacion(contenedor, tipo, cantidad, comentario, TipoReferencia.CAMBIO_UNIDAD, cambioId,
                null, DatosValoracion.importeFijo(conversion.importe()));
    }

    /** Las reglas contra la base anterior se rehacen contra la nueva, guardando el factor mayor que 1. */
    private void recrearReglas(long empresaId, CambioUnidad cambio) {
        long base = cambio.unidadAnteriorId();
        for (ReglaProducto regla : cambios.reglasDelProducto(empresaId, cambio.productoId())) {
            if (regla.unidadOrigenId() != base && regla.unidadDestinoId() != base) {
                continue;
            }
            long otra = regla.unidadOrigenId() == base ? regla.unidadDestinoId() : regla.unidadOrigenId();
            Equivalencia directa = "MULTIPLICAR".equals(regla.tipo())
                    ? new Equivalencia(regla.factor(), BigDecimal.ONE)
                    : new Equivalencia(BigDecimal.ONE, regla.factor());
            Equivalencia aNueva = (regla.unidadOrigenId() == otra ? directa : directa.inversa()).por(cambio.factor());
            cambios.desactivarRegla(regla.id());
            if (otra == cambio.unidadNuevaId()
                    || equivalencias.resolver(empresaId, null, otra, cambio.unidadNuevaId()).isPresent()) {
                continue;
            }
            boolean mayor = aNueva.numerador().compareTo(aNueva.denominador()) >= 0;
            BigDecimal factor = (mayor ? aNueva : aNueva.inversa()).convertir(BigDecimal.ONE, 6);
            cambios.guardarRegla(empresaId, cambio.productoId(), otra, cambio.unidadNuevaId(), factor,
                    mayor ? "MULTIPLICAR" : "DIVIDIR");
        }
    }
}
