package com.exodia.inventario.aplicacion.comando.unidad;

import com.exodia.inventario.domain.modelo.catalogo.Unidad;
import com.exodia.inventario.domain.vo.DatosUnidad;
import com.exodia.inventario.exception.EntidadNoEncontradaException;
import com.exodia.inventario.exception.OperacionInvalidaException;
import com.exodia.inventario.repository.catalogo.ProyeccionUnidadRepository;
import com.exodia.inventario.repository.catalogo.UnidadRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ProyeccionUnidadServiceImpl implements ProyeccionUnidadService {

    private final ProyeccionUnidadRepository proyecciones;
    private final UnidadRepository unidades;

    // Transacción propia: también se invoca desde consultas de solo lectura.
    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public Unidad proyectar(Long empresaId, Long unidadId, DatosUnidad datos) {
        if (!datos.valida()) {
            throw new OperacionInvalidaException(
                    "Unidad incoherente: solo la magnitud OTRA va sin factor de referencia y los demás factores son positivos");
        }
        proyecciones.guardar(empresaId, unidadId, datos);
        return unidades.findById(unidadId)
                .filter(u -> u.getEmpresa().getId().equals(empresaId))
                .orElseThrow(() -> new EntidadNoEncontradaException("Unidad", unidadId));
    }
}
