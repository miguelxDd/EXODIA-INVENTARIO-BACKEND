package com.exodia.inventario.aplicacion.comando.ajuste;

import com.exodia.inventario.aplicacion.comando.ConfiguracionEmpresaService;
import com.exodia.inventario.domain.enums.ModoAprobacionAjuste;
import com.exodia.inventario.domain.modelo.ajuste.AjusteLinea;
import com.exodia.inventario.domain.modelo.contenedor.Contenedor;
import com.exodia.inventario.domain.politica.PoliticaAprobacionAjuste;
import com.exodia.inventario.domain.servicio.EquivalenciaUnidad;
import com.exodia.inventario.domain.vo.Equivalencia;
import com.exodia.inventario.repository.costeo.CostoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

import static com.exodia.inventario.domain.vo.SaldoCosto.ESCALA;

/** Mide lo que movería un ajuste: unidades base y valor al costo promedio, más la revalorización. */
@Component
@RequiredArgsConstructor
public class EvaluadorAprobacionAjuste {

    private final ConfiguracionEmpresaService configuraciones;
    private final CostoRepository costos;
    private final EquivalenciaUnidad equivalencias;

    public record Medida(BigDecimal unidades, BigDecimal valor, boolean requiereAprobacion) {
    }

    public Medida evaluar(long empresaId, List<AjusteLinea> lineas) {
        var config = configuraciones.obtenerEntidadOCrear(empresaId);
        var modo = config.getAjusteAprobacion();
        if (modo == ModoAprobacionAjuste.NUNCA) {
            return new Medida(BigDecimal.ZERO, BigDecimal.ZERO, false);
        }
        BigDecimal unidades = BigDecimal.ZERO;
        BigDecimal valor = BigDecimal.ZERO;
        for (AjusteLinea linea : lineas) {
            Contenedor contenedor = linea.getContenedor();
            long unidadId = contenedor.getUnidad().getId();
            var producto = costos.buscar(empresaId, contenedor.getProductoId());
            Equivalencia aBase = producto
                    .flatMap(p -> equivalencias.resolver(empresaId, contenedor.getProductoId(), unidadId,
                            p.unidadBaseId()))
                    .orElse(Equivalencia.IDENTIDAD);
            BigDecimal base = aBase.convertir(linea.getCantidadAjuste().abs(), ESCALA);
            BigDecimal costo = producto.map(p -> p.saldo().costoVigente()).orElse(BigDecimal.ZERO);
            if (costo.signum() == 0) {
                costo = aBase.convertirUnitario(contenedor.getPrecioUnitario(), ESCALA);
            }
            unidades = unidades.add(base);
            valor = valor.add(base.multiply(costo));
            if (linea.getPrecioNuevo() != null) {
                BigDecimal existencia = linea.getCantidadNueva() != null ? linea.getCantidadNueva()
                        : linea.getCantidadAnterior();
                valor = valor.add(linea.getPrecioNuevo().subtract(linea.getPrecioAnterior())
                        .multiply(existencia).abs());
            }
        }
        return new Medida(unidades, valor, PoliticaAprobacionAjuste.requiere(modo,
                config.getAjusteUmbralUnidades(), config.getAjusteUmbralValor(), unidades, valor));
    }
}
