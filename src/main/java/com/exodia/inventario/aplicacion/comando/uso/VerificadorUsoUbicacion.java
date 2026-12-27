package com.exodia.inventario.aplicacion.comando.uso;

import com.exodia.inventario.domain.modelo.catalogo.Ubicacion;
import com.exodia.inventario.repository.catalogo.UsoCatalogoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class VerificadorUsoUbicacion implements VerificadorUso<Ubicacion> {

    private final UsoCatalogoRepository usos;

    @Override
    public List<String> usos(Ubicacion ubicacion) {
        usos.bloquearUbicacion(ubicacion.getId());
        Long empresa = ubicacion.getBodega().getEmpresa().getId();
        return new Usos()
                .contar(usos.contenedoresConSaldoEnUbicacion(empresa, ubicacion.getId()),
                        "contenedor con existencias", "contenedores con existencias")
                .contar(usos.contenedoresEnTransitoDesde(empresa, ubicacion.getId()),
                        "contenedor en tránsito", "contenedores en tránsito")
                .contar(usos.bodegasConStandbyEn(empresa, ubicacion.getId()),
                        "bodega que la usa como standby", "bodegas que la usan como standby")
                .lista();
    }

    @Override
    public String descripcion(Ubicacion ubicacion) {
        return "la ubicación " + ubicacion.getCodigo();
    }
}
