package com.exodia.inventario.aplicacion.comando.unidad;

import com.exodia.inventario.domain.modelo.contenedor.Contenedor;
import com.exodia.inventario.domain.modelo.extension.MaximoMinimo;
import com.exodia.inventario.domain.servicio.EquivalenciaUnidad;
import com.exodia.inventario.domain.vo.BloqueoCambio;
import com.exodia.inventario.domain.vo.Equivalencia;
import com.exodia.inventario.domain.vo.SaldoCosto;
import com.exodia.inventario.exception.OperacionInvalidaException;
import com.exodia.inventario.interfaz.dto.response.ResumenCambioUnidadResponse;
import com.exodia.inventario.repository.contenedor.OperacionRepository;
import com.exodia.inventario.repository.costeo.CostoRepository;
import com.exodia.inventario.repository.extension.MaximoMinimoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

import static com.exodia.inventario.domain.vo.SaldoCosto.ESCALA;

@Component
@RequiredArgsConstructor
public class PlanificadorCambioUnidad {

    private static final BigDecimal RESIDUO = new BigDecimal("0.00001");
    private static final int DECIMALES_KARDEX = 6;

    private final OperacionRepository operaciones;
    private final MaximoMinimoRepository maximos;
    private final CostoRepository costos;
    private final EquivalenciaUnidad equivalencias;

    public record Datos(long empresaId, long productoId, long unidadAnteriorId, long unidadNuevaId,
                        Equivalencia factor, int decimales) {}

    private record Saldo(Contenedor contenedor, BigDecimal cantidad, BigDecimal enBase, Equivalencia aNueva) {}

    public PlanCambioUnidad planificar(Datos datos, List<Contenedor> delProducto) {
        var bloqueos = new ArrayList<BloqueoCambio>();
        var saldos = delProducto.stream().map(c -> saldo(datos, c, bloqueos)).toList();
        var costo = costos.buscar(datos.empresaId(), datos.productoId())
                .map(CostoRepository.Producto::saldo)
                .orElseGet(() -> new SaldoCosto(datos.empresaId(), datos.productoId(), BigDecimal.ZERO,
                        BigDecimal.ZERO, BigDecimal.ZERO));
        BigDecimal enBase = saldos.stream().map(Saldo::enBase).reduce(BigDecimal.ZERO, BigDecimal::add);
        if (bloqueos.isEmpty() && enBase.subtract(costo.cantidad()).abs().compareTo(RESIDUO) > 0) {
            throw new OperacionInvalidaException("El saldo valorizado (" + plano(costo.cantidad()).toPlainString()
                    + ") no coincide con los contenedores (" + plano(enBase).toPlainString()
                    + "): revise la conciliación antes del cambio");
        }

        var conversiones = new ArrayList<PlanCambioUnidad.Conversion>();
        BigDecimal repartido = BigDecimal.ZERO;
        long pendientes = saldos.stream().filter(s -> s.cantidad().signum() > 0).count();
        for (Saldo s : saldos) {
            BigDecimal precio = s.aNueva().convertirUnitario(s.contenedor().getPrecioUnitario(), DECIMALES_KARDEX);
            if (s.cantidad().signum() <= 0) {
                conversiones.add(new PlanCambioUnidad.Conversion(s.contenedor(), BigDecimal.ZERO, BigDecimal.ZERO,
                        precio, null));
                continue;
            }
            // El último se lleva el resto: la suma de lo que sale es exactamente el saldo valorizado.
            BigDecimal importe = --pendientes == 0 || costo.cantidad().signum() == 0
                    ? costo.importe().subtract(repartido)
                    : costo.importe().multiply(s.enBase()).divide(costo.cantidad(), ESCALA, RoundingMode.HALF_UP);
            repartido = repartido.add(importe);
            conversiones.add(new PlanCambioUnidad.Conversion(s.contenedor(), s.cantidad(),
                    nuevaCantidad(datos, s, bloqueos), precio, importe));
        }

        var reglas = maximos.findByEmpresaIdAndProductoId(datos.empresaId(), datos.productoId()).stream()
                .map(m -> regla(datos, m)).toList();
        return new PlanCambioUnidad(conversiones, reglas,
                datos.factor().convertirUnitario(costo.ultimoCosto(), ESCALA), bloqueos,
                resumen(datos, costo, conversiones, reglas));
    }

    private Saldo saldo(Datos datos, Contenedor contenedor, List<BloqueoCambio> bloqueos) {
        BigDecimal cantidad = operaciones.obtenerStockPorContenedor(contenedor.getId());
        var aAnterior = equivalencias.resolver(datos.empresaId(), datos.productoId(), contenedor.getUnidad().getId(),
                datos.unidadAnteriorId());
        if (aAnterior.isEmpty() && cantidad.signum() != 0) {
            bloqueos.add(new BloqueoCambio("CONVERSION_NO_EXACTA", contenedor.getCodigoBarras(),
                    "El contenedor " + contenedor.getCodigoBarras() + " está en "
                            + contenedor.getUnidad().getNombre() + " y no hay conversión a la unidad base actual"));
        }
        Equivalencia base = aAnterior.orElse(Equivalencia.IDENTIDAD);
        return new Saldo(contenedor, cantidad, base.convertir(cantidad, ESCALA), base.por(datos.factor()));
    }

    private BigDecimal nuevaCantidad(Datos datos, Saldo s, List<BloqueoCambio> bloqueos) {
        BigDecimal nueva = s.aNueva().convertir(s.cantidad(), datos.decimales());
        boolean inexacta = datos.decimales() == 0
                && s.aNueva().convertir(s.cantidad(), DECIMALES_KARDEX).compareTo(nueva) != 0;
        if (inexacta || nueva.signum() == 0) {
            String codigo = s.contenedor().getCodigoBarras();
            bloqueos.add(new BloqueoCambio("CONVERSION_NO_EXACTA", codigo, "El saldo "
                    + plano(s.cantidad()).toPlainString() + " del contenedor " + codigo
                    + " no se puede expresar exacto en la unidad nueva"));
        }
        return nueva;
    }

    private PlanCambioUnidad.Regla regla(Datos datos, MaximoMinimo m) {
        Equivalencia aNueva = equivalencias.resolver(datos.empresaId(), datos.productoId(), m.getUnidad().getId(),
                datos.unidadAnteriorId()).orElse(Equivalencia.IDENTIDAD).por(datos.factor());
        return new PlanCambioUnidad.Regla(m, convertir(aNueva, m.getStockMinimo(), datos),
                convertir(aNueva, m.getStockMaximo(), datos), convertir(aNueva, m.getPuntoReorden(), datos),
                convertir(aNueva, m.getStockActualCalculado(), datos));
    }

    private static BigDecimal convertir(Equivalencia aNueva, BigDecimal cantidad, Datos datos) {
        return cantidad == null ? null : aNueva.convertir(cantidad, datos.decimales());
    }

    private static ResumenCambioUnidadResponse resumen(Datos datos, SaldoCosto costo,
                                                       List<PlanCambioUnidad.Conversion> conversiones,
                                                       List<PlanCambioUnidad.Regla> reglas) {
        var conSaldo = conversiones.stream().filter(c -> c.importe() != null).toList();
        BigDecimal nuevas = conSaldo.stream().map(PlanCambioUnidad.Conversion::cantidadNueva)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal antes = costo.costoVigente();
        BigDecimal despues = nuevas.signum() > 0
                ? costo.importe().divide(nuevas, ESCALA, RoundingMode.HALF_UP)
                : datos.factor().convertirUnitario(antes, ESCALA);
        return new ResumenCambioUnidadResponse(
                conSaldo.stream().map(c -> new ResumenCambioUnidadResponse.Contenedor(c.contenedor().getId(),
                        c.contenedor().getCodigoBarras(), plano(c.cantidadAnterior()), plano(c.cantidadNueva())))
                        .toList(),
                unitario(antes), unitario(despues), plano(costo.importe()), plano(costo.importe()),
                reglas.stream().map(r -> new ResumenCambioUnidadResponse.MaximoMinimo(r.regla().getBodega().getId(),
                        plano(r.regla().getStockMinimo()), plano(r.minimo()), plano(r.regla().getStockMaximo()),
                        plano(r.maximo()), plano(r.regla().getPuntoReorden()), plano(r.reorden()))).toList(),
                conSaldo.stream().map(c -> c.contenedor().getCodigoBarras()).toList());
    }

    private static BigDecimal unitario(BigDecimal valor) {
        return plano(valor.setScale(DECIMALES_KARDEX, RoundingMode.HALF_UP));
    }

    private static BigDecimal plano(BigDecimal valor) {
        if (valor == null) {
            return null;
        }
        BigDecimal limpio = valor.stripTrailingZeros();
        return limpio.scale() < 0 ? limpio.setScale(0) : limpio;
    }
}
