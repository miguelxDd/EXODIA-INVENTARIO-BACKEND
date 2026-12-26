package com.exodia.inventario.aplicacion.comando.impl;

import com.exodia.inventario.domain.enums.EstadoContenedorCodigo;
import com.exodia.inventario.domain.modelo.contenedor.Contenedor;
import com.exodia.inventario.exception.OperacionInvalidaException;
import com.exodia.inventario.repository.catalogo.EstadoContenedorRepository;
import com.exodia.inventario.repository.contenedor.ContenedorRepository;
import com.exodia.inventario.repository.contenedor.OperacionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ActualizadorEstadoContenedor {

    private final OperacionRepository operacionRepository;
    private final ContenedorRepository contenedorRepository;
    private final EstadoContenedorRepository estadoContenedorRepository;

    public void sincronizar(Contenedor contenedor) {
        if (contenedor.getEstado() == null) {
            return;
        }
        String actual = contenedor.getEstado().getCodigo();
        boolean conSaldo = operacionRepository.obtenerStockPorContenedor(contenedor.getId()).signum() > 0;
        EstadoContenedorCodigo nuevo = null;
        if (conSaldo && EstadoContenedorCodigo.AGOTADO.getCodigo().equals(actual)) {
            nuevo = EstadoContenedorCodigo.DISPONIBLE;
        } else if (!conSaldo && (EstadoContenedorCodigo.DISPONIBLE.getCodigo().equals(actual)
                || EstadoContenedorCodigo.RESERVADO.getCodigo().equals(actual))) {
            nuevo = EstadoContenedorCodigo.AGOTADO;
        }
        if (nuevo != null) {
            String codigo = nuevo.getCodigo();
            contenedor.setEstado(estadoContenedorRepository.findByCodigo(codigo)
                    .orElseThrow(() -> new OperacionInvalidaException("Estado no encontrado en catalogo: " + codigo)));
            contenedorRepository.save(contenedor);
        }
    }
}
