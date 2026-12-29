package com.exodia.inventario.unit.aplicacion.consulta;

import com.exodia.inventario.aplicacion.consulta.impl.LecturaQueryServiceImpl;
import com.exodia.inventario.aplicacion.consulta.lectura.LectorEscaneo;
import com.exodia.inventario.aplicacion.consulta.lectura.ResolutorLectura;
import com.exodia.inventario.aplicacion.consulta.lectura.ResolutorUbicacion;
import com.exodia.inventario.domain.enums.TipoLectura;
import com.exodia.inventario.domain.modelo.catalogo.Bodega;
import com.exodia.inventario.domain.modelo.catalogo.Ubicacion;
import com.exodia.inventario.exception.EntidadNoEncontradaException;
import com.exodia.inventario.interfaz.dto.response.LecturaResponse;
import com.exodia.inventario.repository.catalogo.UbicacionRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@Tag("unit")
class LecturaQueryServiceTest {

    private static LecturaResponse lectura(TipoLectura tipo) {
        return new LecturaResponse(tipo, 1L, "X", "desc", null, null);
    }

    @Test
    void usaElPrimerResolutorQueReconoceElCodigoYLimpiaEspacios() {
        ResolutorLectura ninguno = (e, c) -> Optional.empty();
        ResolutorLectura contenedor = (e, c) -> "ABC".equals(c) ? Optional.of(lectura(TipoLectura.CONTENEDOR)) : Optional.empty();
        ResolutorLectura ubicacion = (e, c) -> Optional.of(lectura(TipoLectura.UBICACION));
        var servicio = new LecturaQueryServiceImpl(Mockito.mock(com.exodia.inventario.aplicacion.acceso.AlcanceBodegas.class), List.of(ninguno, contenedor, ubicacion), Mockito.mock(LectorEscaneo.class),
                Mockito.mock(com.exodia.inventario.aplicacion.comando.HistorialEtiquetas.class));

        assertEquals(TipoLectura.CONTENEDOR, servicio.resolver(1L, "  ABC ").tipo());
        assertEquals(TipoLectura.UBICACION, servicio.resolver(1L, "otro").tipo());
    }

    @Test
    void sinResolutorQueLoReconozcaEsNoEncontrado() {
        var servicio = new LecturaQueryServiceImpl(Mockito.mock(com.exodia.inventario.aplicacion.acceso.AlcanceBodegas.class), List.of((e, c) -> Optional.empty()), Mockito.mock(LectorEscaneo.class),
                Mockito.mock(com.exodia.inventario.aplicacion.comando.HistorialEtiquetas.class));
        assertThrows(EntidadNoEncontradaException.class, () -> servicio.resolver(1L, "NADA"));
        assertThrows(EntidadNoEncontradaException.class, () -> servicio.resolver(1L, "  "));
        assertThrows(EntidadNoEncontradaException.class, () -> servicio.resolver(1L, null));
    }

    @Test
    void laUbicacionPrefiereElCodigoDeBarrasYIgnoraLasInactivas() {
        UbicacionRepository repo = Mockito.mock(UbicacionRepository.class);
        Bodega bodega = Bodega.builder().codigo("B").nombre("B").build();
        bodega.setId(4L);
        Ubicacion inactiva = Ubicacion.builder().bodega(bodega).codigo("A-1").nombre("vieja").build();
        inactiva.setId(1L);
        inactiva.setActivo(false);
        Ubicacion activa = Ubicacion.builder().bodega(bodega).codigo("A-1").nombre("rack").build();
        activa.setId(2L);
        Mockito.when(repo.findByBodegaEmpresaIdAndCodigoBarrasOrderById(1L, "A-1")).thenReturn(List.of());
        Mockito.when(repo.findByBodegaEmpresaIdAndCodigoOrderById(1L, "A-1")).thenReturn(List.of(inactiva, activa));

        LecturaResponse respuesta = new ResolutorUbicacion(Mockito.mock(com.exodia.inventario.aplicacion.acceso.AlcanceBodegas.class), repo).resolver(1L, "A-1").orElseThrow();

        assertEquals(2L, respuesta.id());
        assertEquals(4L, respuesta.bodegaId());
        assertEquals(TipoLectura.UBICACION, respuesta.tipo());
    }
}
