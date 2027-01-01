package com.exodia.inventario.aplicacion.comando.costeo;

import com.exodia.inventario.domain.enums.ClaseCosto;
import com.exodia.inventario.domain.enums.OrigenCosto;
import com.exodia.inventario.domain.enums.TipoOperacionCodigo;
import com.exodia.inventario.domain.modelo.contenedor.Operacion;
import com.exodia.inventario.domain.politica.MetodoValuacion;
import com.exodia.inventario.domain.servicio.EquivalenciaUnidad;
import com.exodia.inventario.domain.vo.Equivalencia;
import com.exodia.inventario.domain.vo.SaldoCosto;
import com.exodia.inventario.exception.OperacionInvalidaException;
import com.exodia.inventario.repository.costeo.CostoRepository;
import com.exodia.inventario.infraestructura.integracion.EventosValorizacion;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collection;
import java.util.List;
import java.util.TreeSet;

import static com.exodia.inventario.domain.vo.SaldoCosto.ESCALA;

@Service
@RequiredArgsConstructor
public class CosteoService {

    private final CostoRepository costos;
    private final List<MetodoValuacion> metodos;
    private final EquivalenciaUnidad equivalencias;
    private final EventosValorizacion valorizados;

    /** Varios productos se bloquean de una vez, ordenados y después de sus contenedores, para no cruzarse. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void bloquear(Long empresaId, Collection<Long> productoIds) {
        new TreeSet<>(productoIds).forEach(p -> costos.bloquear(empresaId, p));
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void valorizar(Operacion operacion, TipoOperacionCodigo tipo, BigDecimal cantidad,
                          DatosValoracion datos, java.time.LocalDate fecha) {
        // Lo consignado no es de la empresa: ni entra al promedio ni genera hecho contable.
        if (operacion.getConsignanteId() != null) return;
        long empresaId = operacion.getEmpresa().getId();
        long productoId = operacion.getProductoId();
        long unidadId = operacion.getUnidad().getId();
        ClaseCosto clase = ClaseCosto.de(tipo);
        boolean interno = clase == ClaseCosto.INTERNO;

        var producto = costos.buscar(empresaId, productoId).orElseGet(() -> new CostoRepository.Producto(unidadId,
                new SaldoCosto(empresaId, productoId, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO)));
        Equivalencia aBase = equivalencia(empresaId, productoId, unidadId, producto.unidadBaseId(), interno);
        BigDecimal base = aBase.convertir(cantidad, ESCALA);
        SaldoCosto saldo = producto.saldo();
        MetodoValuacion metodo = metodo(empresaId);

        BigDecimal importe;
        BigDecimal movida = base;
        OrigenCosto origen = datos.origenCosto();
        switch (clase) {
            case ENTRADA -> {
                BigDecimal precio = datos.costoUnitario() != null ? datos.costoUnitario() : operacion.getPrecioUnitario();
                var v = metodo.entrada(saldo, base, datos.importe() != null ? datos.importe()
                        : cantidad.multiply(precio).setScale(ESCALA, RoundingMode.HALF_UP));
                importe = v.importe();
                saldo = v.saldo();
                if (origen == null) origen = origenPorDefecto(tipo);
            }
            case ENTRADA_AL_PROMEDIO -> {
                BigDecimal costo = saldo.costoVigente();
                if (costo.signum() == 0) costo = aBase.convertirUnitario(operacion.getPrecioUnitario(), ESCALA);
                var v = metodo.entrada(saldo, base, base.multiply(costo).setScale(ESCALA, RoundingMode.HALF_UP));
                importe = v.importe();
                saldo = v.saldo();
                origen = OrigenCosto.AJUSTE;
            }
            case SALIDA -> {
                var v = metodo.salida(saldo, base);
                importe = v.importe();
                saldo = v.saldo();
                movida = base.negate();
                origen = null;
            }
            case REVALORIZACION -> {
                var v = metodo.revalorizacion(saldo,
                        datos.revalorizacion() == null ? BigDecimal.ZERO : datos.revalorizacion());
                importe = v.importe();
                saldo = v.saldo();
                movida = BigDecimal.ZERO;
                if (origen == null) origen = OrigenCosto.AJUSTE;
            }
            case SALIDA_A_IMPORTE -> {
                movida = base.negate();
                importe = datos.importe().negate();
                saldo = saldo.con(saldo.cantidad().add(movida), saldo.importe().add(importe));
                origen = null;
            }
            case CAMBIO_UNIDAD -> {
                movida = tipo.getSigno() < 0 ? base.negate() : base;
                importe = tipo.getSigno() < 0 ? datos.importe().negate() : datos.importe();
                saldo = saldo.con(saldo.cantidad().add(movida), saldo.importe().add(importe));
                origen = OrigenCosto.CAMBIO_UNIDAD;
            }
            default -> {
                movida = tipo.getSigno() < 0 ? base.negate() : base;
                importe = movida.multiply(saldo.costoVigente()).setScale(ESCALA, RoundingMode.HALF_UP);
                origen = null;
            }
        }
        if (!interno) {
            costos.guardarSaldo(producto.unidadBaseId(), saldo);
        }
        if (!interno && clase != ClaseCosto.CAMBIO_UNIDAD) {
            valorizados.anotar(operacion, tipo, importe, origen);
        }
        BigDecimal unitario = movida.signum() == 0 ? saldo.costoVigente()
                : importe.divide(movida, ESCALA, RoundingMode.HALF_UP);
        costos.insertar(new CostoRepository.Movimiento(operacion.getId(), empresaId, productoId,
                operacion.getBodega().getId(), producto.unidadBaseId(), fecha, movida, unitario, importe,
                saldo.cantidad(), saldo.importe(), interno, origen == null ? null : origen.name(),
                datos.terceroId(), datos.terceroNombre(), datos.terceroPais()));
    }

    private Equivalencia equivalencia(long empresaId, long productoId, long unidadId, long unidadBaseId,
                                      boolean interno) {
        var equivalencia = equivalencias.resolver(empresaId, productoId, unidadId, unidadBaseId);
        if (equivalencia.isEmpty() && !interno) {
            throw new OperacionInvalidaException("No hay conversión a la unidad base del producto"
                    + ": créela antes de mover esta unidad");
        }
        return equivalencia.orElse(Equivalencia.IDENTIDAD);
    }

    private MetodoValuacion metodo(long empresaId) {
        var codigo = costos.metodo(empresaId);
        return metodos.stream().filter(m -> m.metodo() == codigo).findFirst()
                .orElseThrow(() -> new OperacionInvalidaException("Método de costeo no disponible: " + codigo));
    }

    private OrigenCosto origenPorDefecto(TipoOperacionCodigo tipo) {
        return switch (tipo) {
            case SALDO_INICIAL -> OrigenCosto.SALDO_INICIAL;
            case INGRESO_PRODUCCION -> OrigenCosto.PRODUCCION;
            default -> OrigenCosto.COMPRA_LOCAL;
        };
    }
}
