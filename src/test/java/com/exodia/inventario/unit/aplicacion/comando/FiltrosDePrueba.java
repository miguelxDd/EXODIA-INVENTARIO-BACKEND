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

    static com.exodia.inventario.aplicacion.comando.salida.OrdenPorZona sinZonas() {
        return new com.exodia.inventario.aplicacion.comando.salida.OrdenPorZona(
                mock(com.exodia.inventario.aplicacion.comando.almacen.CatalogoTiposAlmacen.class),
                new com.exodia.inventario.domain.politica.almacen.MatrizZonas()) {
            @Override
            public <T> java.util.List<T> ordenar(Long empresaId, java.util.List<T> enOrden,
                    java.util.function.Function<T, com.exodia.inventario.domain.modelo.contenedor.Contenedor> contenedor,
                    String politicaSalida) {
                return enOrden;
            }
        };
    }
}
