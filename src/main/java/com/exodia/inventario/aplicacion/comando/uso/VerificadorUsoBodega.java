package com.exodia.inventario.aplicacion.comando.uso;

import com.exodia.inventario.domain.modelo.catalogo.Bodega;
import com.exodia.inventario.repository.catalogo.UsoCatalogoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class VerificadorUsoBodega implements VerificadorUso<Bodega> {

    private final UsoCatalogoRepository usos;

    @Override
    public List<String> usos(Bodega bodega) {
        usos.bloquearBodega(bodega.getId());
        Long empresa = bodega.getEmpresa().getId();
        return new Usos()
                .contar(usos.contenedoresConSaldoEnBodega(empresa, bodega.getId()),
                        "contenedor con existencias", "contenedores con existencias")
                .contar(usos.trasladosAbiertosDeBodega(empresa, bodega.getId()), "traslado abierto", "traslados abiertos")
                .contar(usos.pickingsPendientes(empresa, bodega.getId()), "picking pendiente", "pickings pendientes")
                .contar(usos.conteosEnProgreso(empresa, bodega.getId()), "conteo en progreso", "conteos en progreso")
                .lista();
    }

    @Override
    public String descripcion(Bodega bodega) {
        return "la bodega " + bodega.getCodigo();
    }
}
