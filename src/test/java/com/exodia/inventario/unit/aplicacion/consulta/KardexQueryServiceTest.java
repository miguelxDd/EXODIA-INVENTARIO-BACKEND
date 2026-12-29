package com.exodia.inventario.unit.aplicacion.consulta;

import com.exodia.inventario.aplicacion.consulta.impl.KardexQueryServiceImpl;
import com.exodia.inventario.domain.modelo.contenedor.Operacion;
import com.exodia.inventario.repository.contenedor.OperacionRepository;
import com.exodia.inventario.repository.projection.FiltroKardex;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@Tag("unit")
@ExtendWith(MockitoExtension.class)
class KardexQueryServiceTest {

    @Mock
    private OperacionRepository operacionRepository;

    @Mock private com.exodia.inventario.aplicacion.acceso.AlcanceBodegas alcanceBodegas;
    @InjectMocks
    private KardexQueryServiceImpl kardexQueryService;

    @Test
    @SuppressWarnings("unchecked")
    void deberiaConsultarKardexConElFiltro() {
        Pageable pageable = PageRequest.of(0, 20);
        Page<Operacion> pagina = new PageImpl<>(List.of(new Operacion()));
        when(operacionRepository.findAll(any(Specification.class), eq(pageable))).thenReturn(pagina);

        Page<Operacion> resultado = kardexQueryService.consultarKardex(1L,
                new FiltroKardex(5L, null, List.of(), List.of(), null, null, null, List.of(), null, null), null, pageable);

        assertEquals(1, resultado.getTotalElements());
    }
}
