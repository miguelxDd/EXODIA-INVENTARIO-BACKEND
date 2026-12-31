package com.exodia.inventario.aplicacion.comando;

import com.exodia.inventario.aplicacion.comando.costeo.DatosValoracion;
import com.exodia.inventario.domain.enums.TipoOperacionCodigo;
import com.exodia.inventario.domain.enums.TipoReferencia;
import com.exodia.inventario.domain.modelo.contenedor.Contenedor;
import com.exodia.inventario.domain.modelo.contenedor.Operacion;

import java.math.BigDecimal;

public interface OperacionService {

    Operacion crearOperacion(Contenedor contenedor,
                             TipoOperacionCodigo tipoCodigo,
                             BigDecimal cantidad,
                             String comentarios,
                             TipoReferencia tipoReferencia,
                             Long referenciaId,
                             Long referenciaLineaId);

    Operacion crearOperacion(Contenedor contenedor,
                             TipoOperacionCodigo tipoCodigo,
                             BigDecimal cantidad,
                             String comentarios,
                             TipoReferencia tipoReferencia,
                             Long referenciaId,
                             Long referenciaLineaId,
                             DatosValoracion datos);

    Operacion crearSinValorizar(Contenedor contenedor,
                                TipoOperacionCodigo tipoCodigo,
                                BigDecimal cantidad,
                                String comentarios,
                                TipoReferencia tipoReferencia,
                                Long referenciaId);

    Operacion crearOperacion(Contenedor contenedor,
                             TipoOperacionCodigo tipoCodigo,
                             BigDecimal cantidad,
                             String comentarios);
}
