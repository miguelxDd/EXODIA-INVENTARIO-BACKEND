package com.exodia.inventario.unit.config;

import com.exodia.inventario.aplicacion.comando.impl.LoteServiceImpl;
import com.exodia.inventario.aplicacion.consulta.impl.LoteQueryServiceImpl;
import com.exodia.inventario.exception.EntidadNoEncontradaException;
import com.exodia.inventario.interfaz.dto.request.ActualizarLoteRequest;
import com.exodia.inventario.interfaz.mapper.LoteMapper;
import com.exodia.inventario.repository.catalogo.EmpresaRepository;
import com.exodia.inventario.repository.contenedor.LoteRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@Tag("unit")
class LotesPorEmpresaTest {
    @Test
    void laConsultaYLaEscrituraExigenLaEmpresaPropietaria() {
        var lotes = mock(LoteRepository.class);
        var mapper = mock(LoteMapper.class);
        var consulta = new LoteQueryServiceImpl(mock(com.exodia.inventario.aplicacion.acceso.AlcanceBodegas.class), lotes, mapper);
        var comando = new LoteServiceImpl(lotes, mock(EmpresaRepository.class), mapper, null);
        assertThatThrownBy(() -> consulta.obtenerPorId(7L, 99L))
                .isInstanceOf(EntidadNoEncontradaException.class);
        assertThatThrownBy(() -> comando.actualizarEstado(7L, 99L, new ActualizarLoteRequest("ACTIVO", null, null, null, null)))
                .isInstanceOf(EntidadNoEncontradaException.class);
        verify(lotes, times(2)).findByIdAndEmpresaId(99L, 7L);
        verifyNoMoreInteractions(lotes);
        verifyNoInteractions(mapper);
    }
}
