package com.exodia.inventario.aplicacion.comando.merma;

import com.exodia.inventario.domain.modelo.contenedor.Contenedor;
import com.exodia.inventario.exception.EntidadNoEncontradaException;
import com.exodia.inventario.exception.OperacionInvalidaException;
import com.exodia.inventario.repository.contenedor.ContenedorRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Contenedor de la empresa por id o por lo que leyó el escáner (código de barras o SSCC). */
@Component
@RequiredArgsConstructor
public class LocalizadorContenedor {

    private final ContenedorRepository contenedores;

    public Long id(Long empresaId, Long contenedorId, String codigoLeido) {
        if (contenedorId != null) {
            return contenedorId;
        }
        if (codigoLeido == null || codigoLeido.isBlank()) {
            throw new OperacionInvalidaException("Indica contenedorId o codigoBarras");
        }
        String codigo = codigoLeido.strip();
        return contenedores.findByEmpresaIdAndCodigoBarras(empresaId, codigo)
                .or(() -> contenedores.findByEmpresaIdAndSscc(empresaId, codigo))
                .map(Contenedor::getId)
                .orElseThrow(() -> new EntidadNoEncontradaException("Contenedor", codigo));
    }

    public Contenedor bloqueado(Long empresaId, Long contenedorId, String codigoLeido) {
        Long id = id(empresaId, contenedorId, codigoLeido);
        return contenedores.findByIdForUpdate(id)
                .filter(c -> c.getEmpresa().getId().equals(empresaId))
                .orElseThrow(() -> new EntidadNoEncontradaException("Contenedor", id));
    }
}
