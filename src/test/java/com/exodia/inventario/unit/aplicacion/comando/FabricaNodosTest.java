package com.exodia.inventario.unit.aplicacion.comando;

import com.exodia.inventario.aplicacion.comando.FabricaNodos;
import com.exodia.inventario.aplicacion.comando.VerificadorCodigoLibre;
import com.exodia.inventario.domain.enums.TipoNodo;
import com.exodia.inventario.domain.modelo.catalogo.Bodega;
import com.exodia.inventario.domain.modelo.catalogo.Empresa;
import com.exodia.inventario.domain.modelo.estructura.NodoEstructura;
import com.exodia.inventario.domain.politica.EstrategiaCodigoPorDefecto;
import com.exodia.inventario.domain.politica.PoliticaJerarquiaPorDefecto;
import com.exodia.inventario.exception.EstructuraConflictoException;
import com.exodia.inventario.exception.OperacionInvalidaException;
import com.exodia.inventario.repository.estructura.NodoEstructuraRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@Tag("unit")
@ExtendWith(MockitoExtension.class)
class FabricaNodosTest {

    @Mock private NodoEstructuraRepository repositorio;
    @Mock private VerificadorCodigoLibre verificador;
    @Mock private JdbcTemplate jdbc;

    private FabricaNodos fabrica;
    private Bodega bodega;

    @BeforeEach
    void preparar() {
        fabrica = new FabricaNodos(repositorio, new PoliticaJerarquiaPorDefecto(), new EstrategiaCodigoPorDefecto(),
                verificador, jdbc);
        Empresa empresa = Empresa.builder().codigo("E").nombre("E").build();
        empresa.setId(7L);
        bodega = Bodega.builder().empresa(empresa).codigo("B1").nombre("Central").build();
        bodega.setId(3L);
    }

    @Test
    void creaConCodigoCompuestoYCodigoDeBarrasConBodega() {
        when(repositorio.save(any(NodoEstructura.class))).thenAnswer(i -> i.getArgument(0));
        NodoEstructura zona = fabrica.crear(bodega, null, TipoNodo.ZONA, "Z01", null, null, null);
        NodoEstructura pasillo = fabrica.crear(bodega, zona, TipoNodo.PASILLO, "P03", "Frio", null, 2);

        assertEquals("Z01", zona.getNombre());
        assertEquals("Z01-P03", pasillo.getCodigo());
        assertEquals("B1-Z01-P03", pasillo.getCodigoBarras());
        assertEquals(2, pasillo.getOrden());
        ArgumentCaptor<String> barras = ArgumentCaptor.forClass(String.class);
        verify(verificador, org.mockito.Mockito.times(2)).exigirLibreParaNodo(any(), barras.capture(), any());
        assertEquals("B1-Z01-P03", barras.getAllValues().get(1));
    }

    @Test
    void rechazaTipoNoPermitidoPorLaPolitica() {
        var e = assertThrows(OperacionInvalidaException.class,
                () -> fabrica.crear(bodega, null, TipoNodo.NIVEL, "N1", null, null, null));
        assertTrue(e.getMessage().contains("ZONA") && e.getMessage().contains("PASILLO"));
        verify(repositorio, never()).save(any());
    }

    @Test
    void rechazaCodigoRepetidoEnLaBodega() {
        NodoEstructura existente = NodoEstructura.builder().codigo("Z01").tipo(TipoNodo.ZONA).build();
        when(repositorio.findByEmpresaIdAndBodegaIdAndCodigo(7L, 3L, "Z01")).thenReturn(Optional.of(existente));
        assertThrows(EstructuraConflictoException.class,
                () -> fabrica.crear(bodega, null, TipoNodo.ZONA, "Z01", null, null, null));
    }

    @Test
    void obtenerOCrearReutilizaYReactivaElExistente() {
        NodoEstructura existente = NodoEstructura.builder().codigo("Z01").tipo(TipoNodo.ZONA).build();
        existente.setActivo(false);
        when(repositorio.findByEmpresaIdAndBodegaIdAndCodigo(7L, 3L, "Z01")).thenReturn(Optional.of(existente));
        when(repositorio.save(existente)).thenReturn(existente);

        NodoEstructura resultado = fabrica.obtenerOCrear(bodega, null, TipoNodo.ZONA, "Z01", "x");

        assertEquals(existente, resultado);
        assertTrue(resultado.getActivo());
        verify(verificador, never()).exigirLibreParaNodo(anyLong(), anyString(), any());
    }

    @Test
    void obtenerOCrearConTipoDistintoEsConflicto() {
        NodoEstructura existente = NodoEstructura.builder().codigo("P1").tipo(TipoNodo.PASILLO).build();
        when(repositorio.findByEmpresaIdAndBodegaIdAndCodigo(7L, 3L, "P1")).thenReturn(Optional.of(existente));
        assertThrows(EstructuraConflictoException.class,
                () -> fabrica.obtenerOCrear(bodega, null, TipoNodo.ZONA, "P1", "x"));
    }
}
