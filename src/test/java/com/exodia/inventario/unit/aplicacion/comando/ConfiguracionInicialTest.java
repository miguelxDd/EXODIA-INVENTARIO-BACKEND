package com.exodia.inventario.unit.aplicacion.comando;

import com.exodia.inventario.aplicacion.comando.impl.ConfiguracionEmpresaServiceImpl;
import com.exodia.inventario.domain.enums.ModoAprobacionAjuste;
import com.exodia.inventario.domain.modelo.catalogo.Empresa;
import com.exodia.inventario.domain.modelo.extension.ConfiguracionEmpresa;
import com.exodia.inventario.interfaz.mapper.ConfiguracionEmpresaMapper;
import com.exodia.inventario.repository.catalogo.EmpresaRepository;
import com.exodia.inventario.repository.extension.ConfiguracionEmpresaRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@Tag("unit")
class ConfiguracionInicialTest {

    @Test
    void unaEmpresaNuevaPideAprobacionEnTodosLosAjustes() {
        var configuraciones = mock(ConfiguracionEmpresaRepository.class);
        var empresas = mock(EmpresaRepository.class);
        when(empresas.findById(9L)).thenReturn(Optional.of(Empresa.builder().codigo("N").nombre("Nueva").build()));
        when(configuraciones.save(any(ConfiguracionEmpresa.class))).thenAnswer(i -> i.getArgument(0));
        var servicio = new ConfiguracionEmpresaServiceImpl(configuraciones, empresas,
                mock(ConfiguracionEmpresaMapper.class));

        assertEquals(ModoAprobacionAjuste.SIEMPRE, servicio.obtenerEntidadOCrear(9L).getAjusteAprobacion());
    }
}
