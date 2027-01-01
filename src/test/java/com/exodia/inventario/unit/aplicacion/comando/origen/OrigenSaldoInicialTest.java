package com.exodia.inventario.unit.aplicacion.comando.origen;

import com.exodia.inventario.aplicacion.comando.origen.OrigenOrdenCompra;
import com.exodia.inventario.aplicacion.comando.origen.OrigenSaldoInicial;
import com.exodia.inventario.domain.enums.TipoOperacionCodigo;
import com.exodia.inventario.domain.enums.TipoRecepcion;
import com.exodia.inventario.interfaz.dto.request.CrearRecepcionRequest;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

@Tag("unit")
class OrigenSaldoInicialTest {

    @Test
    void registraSaldoInicialSinReferenciaDeOrigen() {
        var origen = new OrigenSaldoInicial();
        assertEquals(TipoRecepcion.SALDO_INICIAL, origen.tipo());
        assertEquals(TipoOperacionCodigo.SALDO_INICIAL, origen.tipoOperacion());
        assertEquals(1, TipoOperacionCodigo.SALDO_INICIAL.getSigno());
        assertNull(origen.preparar(1L, new CrearRecepcionRequest(1L, "SALDO_INICIAL", null, null, null, java.util.List.of())).proveedorId());
    }

    @Test
    void losDemasOrigenesSiguenRegistrandoRecepcion() {
        assertEquals(TipoOperacionCodigo.RECEPCION, new OrigenOrdenCompra(null, null, null).tipoOperacion());
    }
}
