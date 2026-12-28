package com.exodia.inventario.aplicacion.comando.unidad;

import com.exodia.inventario.exception.UnidadesEnCatalogoException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Quién es dueño de las unidades: este servicio o Catálogo, una vez migradas. */
@Component
public class AdministracionUnidades {

    private final boolean enCatalogo;

    public AdministracionUnidades(@Value("${inventario.unidades.administracion:inventario}") String dueno) {
        if (!"inventario".equals(dueno) && !"catalogo".equals(dueno)) {
            throw new IllegalArgumentException("inventario.unidades.administracion admite inventario o catálogo");
        }
        this.enCatalogo = "catalogo".equals(dueno);
    }

    public boolean enCatalogo() {
        return enCatalogo;
    }

    public void exigirLocal() {
        if (enCatalogo) {
            throw new UnidadesEnCatalogoException();
        }
    }
}
