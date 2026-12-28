package com.exodia.inventario.aplicacion.comando.unidad;

import com.exodia.inventario.aplicacion.comando.uso.VerificadorUso;
import com.exodia.inventario.domain.modelo.catalogo.ConversionUnidad;
import com.exodia.inventario.exception.EntidadNoEncontradaException;
import com.exodia.inventario.repository.catalogo.ConversionUnidadRepository;
import com.exodia.inventario.repository.catalogo.ProyeccionConversionRepository;
import com.exodia.inventario.repository.unidad.CambioUnidadRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ProyeccionConversionServiceImpl implements ProyeccionConversionService {

    private final ProyeccionConversionRepository proyecciones;
    private final ConversionUnidadRepository conversiones;
    private final CambioUnidadRepository cambios;
    private final LocalizadorUnidad unidades;
    private final VerificadorUso<ConversionUnidad> usoConversion;

    @Override
    @Transactional
    public void proyectar(Long empresaId, Long conversionId, ProyeccionConversionRepository.Datos datos) {
        exigirUnidad(empresaId, datos.unidadOrigenId());
        exigirUnidad(empresaId, datos.unidadDestinoId());
        var guardada = proyecciones.bloquear(conversionId);
        if (guardada.isPresent()) {
            var actual = guardada.get();
            if (actual.empresaId() != empresaId) {
                throw new EntidadNoEncontradaException("ConversionUnidad", conversionId);
            }
            if (actual.version() != null && actual.version() > datos.version()) {
                return;
            }
            // Tras aplicar un cambio de unidad base las existencias ya están en la nueva: la regla anterior sobra.
            if (actual.activo() && !datos.activo()
                    && !proyecciones.otraActivaDelPar(empresaId, conversionId, datos)
                    && !(datos.productoId() != null && cambios.aplicadoSinFinalizar(empresaId, datos.productoId()))) {
                usoConversion.exigirSinUso(conversiones.findById(conversionId).orElseThrow());
            }
        }
        proyecciones.guardar(empresaId, conversionId, datos);
    }

    private void exigirUnidad(Long empresaId, long unidadId) {
        unidades.buscar(empresaId, unidadId)
                .filter(u -> u.getEmpresa().getId().equals(empresaId))
                .orElseThrow(() -> new EntidadNoEncontradaException("Unidad", unidadId));
    }
}
