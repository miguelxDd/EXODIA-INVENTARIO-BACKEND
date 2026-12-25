package com.exodia.inventario.aplicacion.comando.origen;

import com.exodia.inventario.domain.enums.TipoOperacionCodigo;
import com.exodia.inventario.domain.enums.TipoRecepcion;
import org.springframework.stereotype.Component;

@Component
public class OrigenSaldoInicial implements OrigenRecepcion {

    @Override
    public TipoRecepcion tipo() {
        return TipoRecepcion.SALDO_INICIAL;
    }

    @Override
    public TipoOperacionCodigo tipoOperacion() {
        return TipoOperacionCodigo.SALDO_INICIAL;
    }
}
