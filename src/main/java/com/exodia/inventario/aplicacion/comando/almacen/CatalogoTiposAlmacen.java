package com.exodia.inventario.aplicacion.comando.almacen;

import com.exodia.inventario.domain.enums.CategoriaTipoAlmacen;
import com.exodia.inventario.domain.enums.PrioridadZona;
import com.exodia.inventario.domain.enums.TipoUbicacion;
import com.exodia.inventario.domain.enums.TipoZona;
import com.exodia.inventario.domain.modelo.almacen.ConfigAlmacen;
import com.exodia.inventario.domain.modelo.almacen.ConfigAlmacenTipo;
import com.exodia.inventario.domain.politica.almacen.PoliticaTiposUbicacion;
import com.exodia.inventario.domain.politica.almacen.PoliticaZonas;
import com.exodia.inventario.exception.TipoNoDisponibleException;
import com.exodia.inventario.repository.almacen.ConfigAlmacenRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Optional;

/** Lo que cada empresa decidió sobre los tipos fijos; sin fila rigen los valores del sistema. */
@Component
@RequiredArgsConstructor
public class CatalogoTiposAlmacen {

    private final ConfigAlmacenRepository repositorio;
    private final PoliticaZonas zonas;
    private final PoliticaTiposUbicacion tipos;

    public String nombre(Long empresaId, TipoZona zona) {
        return propio(empresaId, CategoriaTipoAlmacen.ZONA, zona.name())
                .map(ConfigAlmacenTipo::getNombre).orElse(zonas.de(zona).nombre());
    }

    public String nombre(Long empresaId, TipoUbicacion tipo) {
        return propio(empresaId, CategoriaTipoAlmacen.UBICACION, tipo.name())
                .map(ConfigAlmacenTipo::getNombre).orElse(tipos.de(tipo).nombre());
    }

    public void exigirDisponible(Long empresaId, TipoZona zona) {
        if (zona == null) {
            return;
        }
        exigir(empresaId, CategoriaTipoAlmacen.ZONA, zona.name(), "La zona " + nombre(empresaId, zona), false);
    }

    public void exigirDisponible(Long empresaId, TipoUbicacion tipo) {
        exigir(empresaId, CategoriaTipoAlmacen.UBICACION, tipo.name(),
                "El tipo de ubicación " + nombre(empresaId, tipo), tipos.de(tipo).retirado());
    }

    public boolean mermaExigeApartar(Long empresaId) {
        return repositorio.findByEmpresaId(empresaId).map(ConfigAlmacen::getMermaExigeApartar).orElse(false);
    }

    public PrioridadZona prioridadZona(Long empresaId) {
        return repositorio.findByEmpresaId(empresaId).map(ConfigAlmacen::getPrioridadZona)
                .orElse(PrioridadZona.DESEMPATE);
    }

    private Optional<ConfigAlmacenTipo> propio(Long empresaId, CategoriaTipoAlmacen categoria, String codigo) {
        return repositorio.findByEmpresaId(empresaId).flatMap(c -> c.tipo(categoria, codigo))
                .filter(t -> t.getNombre() != null);
    }

    private void exigir(Long empresaId, CategoriaTipoAlmacen categoria, String codigo, String nombre,
                        boolean retirado) {
        boolean desactivado = repositorio.findByEmpresaId(empresaId).flatMap(c -> c.tipo(categoria, codigo))
                .map(t -> !t.getDisponible()).orElse(false);
        if (retirado || desactivado) {
            throw new TipoNoDisponibleException(nombre + (retirado ? " está retirado" : " está desactivado")
                    + " y no admite ubicaciones nuevas");
        }
    }
}
