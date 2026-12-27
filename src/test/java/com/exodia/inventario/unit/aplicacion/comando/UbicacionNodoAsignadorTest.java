package com.exodia.inventario.unit.aplicacion.comando;

import com.exodia.inventario.aplicacion.comando.FabricaNodos;
import com.exodia.inventario.aplicacion.comando.UbicacionNodoAsignador;
import com.exodia.inventario.domain.enums.TipoNodo;
import com.exodia.inventario.domain.modelo.catalogo.Bodega;
import com.exodia.inventario.domain.modelo.catalogo.Ubicacion;
import com.exodia.inventario.domain.modelo.estructura.NodoEstructura;
import com.exodia.inventario.domain.politica.EstrategiaCodigoPorDefecto;
import com.exodia.inventario.domain.politica.PoliticaJerarquiaPorDefecto;
import com.exodia.inventario.repository.estructura.NodoEstructuraRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;

@Tag("unit")
@ExtendWith(MockitoExtension.class)
class UbicacionNodoAsignadorTest {

    @Mock private NodoEstructuraRepository nodoRepository;
    @Mock private FabricaNodos fabrica;

    private final List<String> creados = new ArrayList<>();
    private UbicacionNodoAsignador asignador;
    private Bodega bodega;

    @BeforeEach
    void preparar() {
        bodega = Bodega.builder().codigo("B1").nombre("Central").build();
        bodega.setId(1L);
        lenient().when(fabrica.obtenerOCrear(any(), any(), any(), anyString(), anyString())).thenAnswer(inv -> {
            NodoEstructura padre = inv.getArgument(1);
            TipoNodo tipo = inv.getArgument(2);
            String segmento = inv.getArgument(3);
            creados.add(tipo + ":" + segmento);
            return NodoEstructura.builder().padre(padre).tipo(tipo).segmento(segmento).codigo(segmento)
                    .nombre(segmento).bodega(bodega).build();
        });
        asignador = new UbicacionNodoAsignador(nodoRepository, fabrica,
                new PoliticaJerarquiaPorDefecto(), new EstrategiaCodigoPorDefecto());
    }

    private Ubicacion ubicacion(String zona, String pasillo, String estante, String nivel) {
        return Ubicacion.builder().bodega(bodega).codigo("U").nombre("U")
                .zona(zona).pasillo(pasillo).estante(estante).nivel(nivel).build();
    }

    @Test
    void rutaCompletaCreaUnNodoPorNivelYDevuelveElMasProfundo() {
        Optional<NodoEstructura> nodo = asignador.resolverRuta(bodega, ubicacion("A", "01", "02", "3"), true);

        assertEquals(List.of("ZONA:ZA", "PASILLO:P01", "ESTANTE:E02", "NIVEL:N3"), creados);
        assertEquals(TipoNodo.NIVEL, nodo.orElseThrow().getTipo());
    }

    @Test
    void nivelesVaciosSeOmitenSiLaPoliticaLoPermite() {
        asignador.resolverRuta(bodega, ubicacion("A", null, " ", "3"), true);
        assertEquals(List.of("ZONA:ZA"), creados);

        creados.clear();
        asignador.resolverRuta(bodega, ubicacion("A", null, "02", "3"), true);
        assertEquals(List.of("ZONA:ZA", "ESTANTE:E02", "NIVEL:N3"), creados);
    }

    @Test
    void rutaSinPasoValidoNoCreaNada() {
        assertTrue(asignador.resolverRuta(bodega, ubicacion(null, null, null, "3"), true).isEmpty());
        assertTrue(asignador.resolverRuta(bodega, ubicacion("--", null, null, null), true).isEmpty());
        assertTrue(creados.isEmpty());
    }

    @Test
    void asignarDerivaLosTextosDeLaCadenaYRespetaLosDemas() {
        NodoEstructura zona = NodoEstructura.builder().tipo(TipoNodo.ZONA).segmento("Z01").codigo("Z01").nombre("Z01").bodega(bodega).build();
        NodoEstructura pasillo = NodoEstructura.builder().padre(zona).tipo(TipoNodo.PASILLO).segmento("P03").codigo("Z01-P03").nombre("P03").bodega(bodega).build();
        Ubicacion u = ubicacion("vieja", "vieja", "estante-libre", null);
        u.setPosicion("07");

        asignador.asignar(u, pasillo);

        assertEquals(pasillo, u.getNodo());
        assertEquals("01", u.getZona());
        assertEquals("03", u.getPasillo());
        assertEquals("estante-libre", u.getEstante());
        assertNull(u.getNivel());
        assertEquals("07", u.getPosicion());
    }
}
