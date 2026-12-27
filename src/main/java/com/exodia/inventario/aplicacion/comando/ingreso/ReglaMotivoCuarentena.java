package com.exodia.inventario.aplicacion.comando.ingreso;

import com.exodia.inventario.domain.modelo.catalogo.Ubicacion;
import com.exodia.inventario.domain.politica.almacen.PoliticaZonas;
import com.exodia.inventario.exception.CuarentenaSinMotivoException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Objects;
import java.util.stream.Stream;

@Component
@RequiredArgsConstructor
public class ReglaMotivoCuarentena implements ReglaIngreso {

    private final PoliticaZonas zonas;

    @Override
    public void exigir(Ingreso ingreso) {
        if (ingreso.motivo() != null && !ingreso.motivo().isBlank()) {
            return;
        }
        Stream.of(ingreso.origen(), ingreso.destino()).filter(Objects::nonNull)
                .filter(this::exigeMotivo).map(Ubicacion::getCodigo).findFirst().ifPresent(codigo -> {
                    throw new CuarentenaSinMotivoException(codigo);
                });
    }

    private boolean exigeMotivo(Ubicacion ubicacion) {
        return zonas.de(ubicacion.getTipoZona()).exigeMotivo();
    }
}
