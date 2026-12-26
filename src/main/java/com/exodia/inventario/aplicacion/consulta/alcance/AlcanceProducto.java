package com.exodia.inventario.aplicacion.consulta.alcance;

import com.exodia.inventario.domain.enums.TipoAlcance;
import com.exodia.inventario.exception.EntidadNoEncontradaException;
import com.exodia.inventario.repository.existencias.ExistenciasRepository;
import com.exodia.inventario.repository.existencias.FiltroExistencias;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class AlcanceProducto implements AlcanceExistencias {

    private final ExistenciasRepository existencias;
    private final HijosDeAlcance hijos;

    @Override
    public TipoAlcance tipo() {
        return TipoAlcance.PRODUCTO;
    }

    @Override
    public Alcance resolver(Long empresaId, Long id) {
        var filtro = new FiltroExistencias(id, "c.producto_id = :alcanceId", "o.producto_id = :alcanceId",
                "c.producto_id = :alcanceId");
        if (!existencias.hayContenedores(empresaId, filtro)) {
            throw new EntidadNoEncontradaException("Producto en inventario", id);
        }
        return new Alcance(tipo(), id, String.valueOf(id), null, "Producto " + id, null, id, List.of(), filtro,
                hijos::ubicacionesConExistencia);
    }
}
