package com.exodia.inventario.aplicacion.comando.ingreso;

import com.exodia.inventario.exception.CapacidadUbicacionException;
import com.exodia.inventario.repository.catalogo.UbicacionRepository;
import com.exodia.inventario.repository.contenedor.ContenedorRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Objects;

@Component
@RequiredArgsConstructor
public class ReglaCapacidad implements ReglaIngreso {

    private final UbicacionRepository ubicaciones;
    private final ContenedorRepository contenedores;

    @Override
    public void exigir(Ingreso ingreso) {
        var destino = ingreso.destino();
        if (destino == null || destino.getMaximoContenedores() == null
                || ingreso.origen() != null && Objects.equals(ingreso.origen().getId(), destino.getId())) {
            return;
        }
        // Sin el bloqueo, dos ingresos a la vez contarían el mismo hueco libre.
        ubicaciones.findByIdForUpdate(destino.getId());
        Long propio = ingreso.contenedor().getId() == null ? -1L : ingreso.contenedor().getId();
        if (contenedores.contarConStockEnUbicacion(destino.getId(), propio) >= destino.getMaximoContenedores()) {
            throw new CapacidadUbicacionException(destino.getCodigo(), destino.getMaximoContenedores());
        }
    }
}
