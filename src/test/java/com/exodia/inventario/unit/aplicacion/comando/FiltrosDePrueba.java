package com.exodia.inventario.unit.aplicacion.comando;

import com.exodia.inventario.aplicacion.comando.ConfiguracionEmpresaService;
import com.exodia.inventario.aplicacion.comando.salida.FiltroVendible;
import com.exodia.inventario.domain.modelo.extension.ConfiguracionEmpresa;
import com.exodia.inventario.domain.politica.PoliticaLoteVendiblePorDefecto;
import com.exodia.inventario.repository.contenedor.ContenedorRepository;

import static org.mockito.Mockito.mock;

final class FiltrosDePrueba {

    static FiltroVendible vendible() {
        return new FiltroVendible(mock(ContenedorRepository.class),
                mock(ConfiguracionEmpresaService.class, i -> ConfiguracionEmpresa.builder().build()),
                new PoliticaLoteVendiblePorDefecto(),
                new com.exodia.inventario.domain.politica.PoliticaUbicacionDespachablePorDefecto());
    }
}
