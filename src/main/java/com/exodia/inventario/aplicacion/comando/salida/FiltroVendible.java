package com.exodia.inventario.aplicacion.comando.salida;

import com.exodia.sesion.FechaNegocio;
import com.exodia.inventario.aplicacion.comando.ConfiguracionEmpresaService;
import com.exodia.inventario.domain.modelo.contenedor.Contenedor;
import com.exodia.inventario.domain.politica.PoliticaLoteVendible;
import com.exodia.inventario.domain.politica.PoliticaUbicacionDespachable;
import com.exodia.inventario.exception.LoteNoDisponibleException;
import com.exodia.inventario.repository.contenedor.ContenedorRepository;
import com.exodia.inventario.repository.projection.ContenedorStockProjection;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class FiltroVendible {

    private final ContenedorRepository contenedorRepository;
    private final ConfiguracionEmpresaService configuracionEmpresaService;
    private final PoliticaLoteVendible politica;
    private final PoliticaUbicacionDespachable ubicaciones;

    public Optional<String> impedimento(Long empresaId, Contenedor contenedor) {
        boolean venderVencidos = Boolean.TRUE.equals(
                configuracionEmpresaService.obtenerEntidadOCrear(empresaId).getVenderVencidos());
        return impedimento(contenedor, venderVencidos);
    }

    public Optional<String> impedimento(Contenedor contenedor, boolean venderVencidos) {
        return ubicaciones.impedimento(contenedor)
                .or(() -> politica.impedimento(contenedor, FechaNegocio.hoy(), venderVencidos));
    }

    public void exigir(Long empresaId, Contenedor contenedor) {
        impedimento(empresaId, contenedor).ifPresent(motivo -> {
            throw new LoteNoDisponibleException("El contenedor " + contenedor.getCodigoBarras()
                    + " no se puede usar: " + motivo);
        });
    }

    public List<ContenedorStockProjection> filtrar(Long empresaId, List<ContenedorStockProjection> disponibles) {
        var excluidos = contenedorRepository.findAllById(
                        disponibles.stream().map(ContenedorStockProjection::getContenedorId).toList()).stream()
                .filter(c -> impedimento(empresaId, c).isPresent())
                .map(Contenedor::getId)
                .collect(Collectors.toSet());
        return disponibles.stream().filter(d -> !excluidos.contains(d.getContenedorId())).toList();
    }
}
