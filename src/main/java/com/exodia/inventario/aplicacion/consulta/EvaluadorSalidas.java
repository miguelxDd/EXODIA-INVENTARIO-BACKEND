package com.exodia.inventario.aplicacion.consulta;

import com.exodia.inventario.aplicacion.comando.almacen.CatalogoTiposAlmacen;
import com.exodia.inventario.aplicacion.comando.merma.ApartadosPendientes;
import com.exodia.inventario.aplicacion.comando.salida.FiltroVendible;
import com.exodia.inventario.domain.modelo.contenedor.Contenedor;
import com.exodia.inventario.domain.modelo.extension.ConfiguracionEmpresa;
import com.exodia.inventario.domain.politica.PoliticaDeduccionStock;
import com.exodia.inventario.interfaz.dto.response.SalidaResponse;
import com.exodia.inventario.interfaz.dto.response.SalidasContenedorResponse;
import com.exodia.inventario.repository.contenedor.ContenedorRepository;
import com.exodia.inventario.repository.extension.ConfiguracionEmpresaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/** Anticipa, sin bloquear nada, lo que responderia cada operacion de salida. */
@Component
@RequiredArgsConstructor
public class EvaluadorSalidas {

    private static final String SIN_DISPONIBLE = "Todo el saldo está reservado";
    private static final String SIN_APARTAR = "La empresa exige apartar la merma antes de darla de baja";

    private final ContenedorRepository contenedores;
    private final ConfiguracionEmpresaRepository configuraciones;
    private final FiltroVendible filtroVendible;
    private final PoliticaDeduccionStock deduccion;
    private final CatalogoTiposAlmacen tipos;
    private final ApartadosPendientes apartados;

    public Map<Long, SalidasContenedorResponse> evaluar(Long empresaId, Map<Long, BigDecimal> disponibles) {
        if (disponibles.isEmpty()) return Map.of();
        boolean venderVencidos = configuraciones.findByEmpresaId(empresaId)
                .map(ConfiguracionEmpresa::getVenderVencidos).orElse(false);
        boolean exigeApartar = tipos.mermaExigeApartar(empresaId);
        return contenedores.findAllById(disponibles.keySet()).stream().collect(Collectors.toMap(
                Contenedor::getId,
                c -> evaluar(c, disponibles.get(c.getId()), venderVencidos, exigeApartar)));
    }

    private SalidasContenedorResponse evaluar(Contenedor contenedor, BigDecimal disponible, boolean venderVencidos,
                                              boolean exigeApartar) {
        String estado = contenedor.getEstado().getCodigo();
        // Con una unidad de prueba solo puede fallar el estado.
        var porEstado = Optional.ofNullable(deduccion.evaluar(estado, BigDecimal.ONE, BigDecimal.ONE).razon());
        var porSaldo = disponible.signum() > 0 ? Optional.<String>empty() : Optional.of(SIN_DISPONIBLE);
        var movimiento = porEstado.or(() -> porSaldo);
        var venta = porEstado.or(() -> filtroVendible.impedimento(contenedor, venderVencidos)).or(() -> porSaldo);
        var merma = movimiento.or(() -> exigeApartar && apartados.de(contenedor.getId()).signum() == 0
                ? Optional.of(SIN_APARTAR) : Optional.empty());
        return new SalidasContenedorResponse(SalidaResponse.de(venta), SalidaResponse.de(movimiento),
                SalidaResponse.de(movimiento), SalidaResponse.de(merma));
    }
}
