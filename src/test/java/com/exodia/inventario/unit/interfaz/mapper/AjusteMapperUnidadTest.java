package com.exodia.inventario.unit.interfaz.mapper;

import com.exodia.inventario.domain.modelo.ajuste.AjusteLinea;
import com.exodia.inventario.domain.modelo.catalogo.Unidad;
import com.exodia.inventario.domain.modelo.contenedor.Contenedor;
import com.exodia.inventario.domain.modelo.contenedor.Operacion;
import com.exodia.inventario.interfaz.mapper.AjusteMapper;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;

@Tag("unit")
class AjusteMapperUnidadTest {

    @Test
    void laAsignacionUsaLaUnidadDeLaOperacionYNoLaActualDelContenedor() {
        var enCajas = new Unidad();
        enCajas.setId(2L);
        var sueltas = new Unidad();
        sueltas.setId(1L);
        var linea = AjusteLinea.builder()
                .contenedor(Contenedor.builder().unidad(enCajas).build())
                .operacion(Operacion.builder().unidad(sueltas).build())
                .cantidadAjuste(new BigDecimal("-12"))
                .build();

        var asignacion = Mappers.getMapper(AjusteMapper.class).toAsignacion(linea);

        assertEquals(1L, asignacion.unidadId());
        assertEquals(new BigDecimal("12"), asignacion.cantidad());
    }
}
