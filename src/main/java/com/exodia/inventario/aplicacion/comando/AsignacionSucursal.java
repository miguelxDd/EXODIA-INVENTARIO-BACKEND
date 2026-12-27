package com.exodia.inventario.aplicacion.comando;

import com.exodia.inventario.aplicacion.comando.uso.VerificadorUso;
import com.exodia.inventario.domain.modelo.catalogo.Bodega;
import com.exodia.inventario.domain.modelo.extension.Auditoria;
import com.exodia.inventario.exception.CambioSucursalException;
import com.exodia.inventario.infraestructura.integracion.EstructuraEmpresa;
import com.exodia.inventario.repository.catalogo.UsoCatalogoRepository;
import com.exodia.inventario.repository.extension.AuditoriaRepository;
import com.exodia.sesion.Sesion;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Objects;

/** Reglas para asignar o cambiar la sucursal de una bodega. */
@Component
@RequiredArgsConstructor
public class AsignacionSucursal {

    private final EstructuraEmpresa estructura;
    private final VerificadorUso<Bodega> usoBodega;
    private final UsoCatalogoRepository usos;
    private final AuditoriaRepository auditorias;

    /** Sin sucursal indicada, la casa matriz. */
    public Long paraBodegaNueva(Long empresaId, Long solicitada) {
        return solicitada == null ? estructura.casaMatriz(empresaId).id()
                : estructura.exigirActiva(empresaId, solicitada).id();
    }

    /** La bodega debe llegar bloqueada. La primera asignación es libre; después exige que esté vacía. */
    public void cambiar(Bodega bodega, Long solicitada) {
        Long anterior = bodega.getSucursalId();
        if (solicitada == null || Objects.equals(anterior, solicitada)) return;
        Long empresaId = bodega.getEmpresa().getId();
        estructura.exigirActiva(empresaId, solicitada);
        if (anterior != null) exigirVacia(bodega);
        bodega.setSucursalId(solicitada);
        auditorias.save(Auditoria.builder()
                .empresa(bodega.getEmpresa())
                .entidad("Bodega")
                .entidadId(bodega.getId())
                .accion(anterior == null ? "SUCURSAL_ASIGNADA" : "SUCURSAL_CAMBIADA")
                .datosAnteriores("sucursalId=" + anterior)
                .datosNuevos("sucursalId=" + solicitada)
                .usuarioId(Sesion.auditor())
                .build());
    }

    private void exigirVacia(Bodega bodega) {
        var abiertos = new ArrayList<>(usoBodega.usos(bodega));
        long reservas = usos.reservasAbiertas(bodega.getEmpresa().getId(), bodega.getId());
        if (reservas > 0) abiertos.add(reservas + (reservas == 1 ? " reserva abierta" : " reservas abiertas"));
        if (!abiertos.isEmpty()) throw new CambioSucursalException(bodega.getCodigo(), abiertos);
    }
}
