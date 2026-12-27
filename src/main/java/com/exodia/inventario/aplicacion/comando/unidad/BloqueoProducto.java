package com.exodia.inventario.aplicacion.comando.unidad;

import com.exodia.inventario.aplicacion.consulta.Rotulos;
import com.exodia.inventario.exception.ProductoEnCambioUnidadException;
import com.exodia.inventario.repository.unidad.CambioUnidadRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.TreeSet;

/**
 * Impide crear documentos o movimientos de un producto que está cambiando de unidad base. Se llama al empezar
 * el comando, antes de bloquear contenedores, y retiene el candado compartido hasta el final.
 */
@Component
@RequiredArgsConstructor
public class BloqueoProducto {

    private final CambioUnidadRepository cambios;
    private final Rotulos rotulos;

    @Transactional(propagation = Propagation.MANDATORY)
    public void exigirLibre(Long empresaId, Collection<Long> productoIds) {
        new TreeSet<>(productoIds).forEach(productoId -> cambios.retenidoPor(empresaId, productoId)
                .ifPresent(numero -> {
                    throw new ProductoEnCambioUnidadException(numero,
                            rotulos.ficha(empresaId, productoId).orElse(null));
                }));
    }
}
