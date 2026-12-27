package com.exodia.inventario.aplicacion.comando.uso;

import com.exodia.inventario.domain.modelo.catalogo.Unidad;
import com.exodia.inventario.repository.catalogo.UsoCatalogoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class VerificadorUsoUnidad implements VerificadorUso<Unidad> {

    private final UsoCatalogoRepository usos;

    @Override
    public List<String> usos(Unidad unidad) {
        usos.bloquearUnidad(unidad.getId());
        Long empresa = unidad.getEmpresa().getId();
        return new Usos()
                .contar(usos.contenedoresConSaldoEnUnidad(empresa, unidad.getId()),
                        "contenedor con existencias", "contenedores con existencias")
                .contar(usos.conversionesDeUnidad(empresa, unidad.getId()), "conversión activa", "conversiones activas")
                .contar(usos.maximosMinimosDeUnidad(empresa, unidad.getId()),
                        "máximo/mínimo activo", "máximos/mínimos activos")
                .contar(usos.trasladosAbiertosDeUnidad(empresa, unidad.getId()), "traslado abierto", "traslados abiertos")
                .contar(usos.pickingsPendientesDeUnidad(empresa, unidad.getId()), "picking pendiente", "pickings pendientes")
                .lista();
    }

    @Override
    public String descripcion(Unidad unidad) {
        return "la unidad " + unidad.getCodigo();
    }
}
