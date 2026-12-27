package com.exodia.inventario.aplicacion.comando.unidad;

import com.exodia.inventario.domain.modelo.catalogo.Unidad;
import com.exodia.inventario.infraestructura.integracion.UnidadCatalogoAdapter;
import com.exodia.inventario.repository.catalogo.UnidadRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
@RequiredArgsConstructor
public class LocalizadorUnidadImpl implements LocalizadorUnidad {

    private final UnidadRepository unidades;
    private final AdministracionUnidades administracion;
    private final UnidadCatalogoAdapter catalogo;
    private final ProyeccionUnidadService proyeccion;

    @Override
    public Optional<Unidad> buscar(Long empresaId, Long unidadId) {
        var local = unidades.findById(unidadId);
        if (local.isPresent() || !administracion.enCatalogo()) {
            return local;
        }
        return catalogo.buscar(empresaId, unidadId).flatMap(datos -> {
            proyeccion.proyectar(empresaId, unidadId, datos);
            return unidades.findById(unidadId);
        });
    }
}
