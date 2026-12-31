package com.exodia.inventario.aplicacion.consulta.lectura;

import com.exodia.inventario.infraestructura.integracion.FichasProducto;
import com.exodia.inventario.domain.enums.TipoLectura;
import com.exodia.inventario.interfaz.dto.response.LecturaResponse;
import com.exodia.inventario.repository.contenedor.ContenedorRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
@Order(50)
@RequiredArgsConstructor
public class ResolutorContenedor implements ResolutorLectura {

    private final ContenedorRepository contenedorRepository;
    private final FichasProducto fichas;

    @Override
    public Optional<LecturaResponse> resolver(Long empresaId, String codigo) {
        return contenedorRepository.findByEmpresaIdAndCodigoBarras(empresaId, codigo)
                .filter(c -> Boolean.TRUE.equals(c.getActivo()))
                .map(c -> new LecturaResponse(TipoLectura.CONTENEDOR, c.getId(), c.getCodigoBarras(),
                        fichas.buscar(empresaId, c.getProductoId()).filter(f -> f.sku() != null && f.nombre() != null)
                                .map(f -> "Contenedor del producto " + f.sku() + " · " + f.nombre())
                                .orElse("Contenedor " + c.getCodigoBarras()),
                        c.getBodega().getId(), c.getProductoId()));
    }
}
