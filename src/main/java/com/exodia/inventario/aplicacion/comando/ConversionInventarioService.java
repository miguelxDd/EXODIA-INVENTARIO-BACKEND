package com.exodia.inventario.aplicacion.comando;

import com.exodia.inventario.interfaz.dto.request.ConvertirInventarioRequest;
import com.exodia.inventario.interfaz.dto.response.ConversionInventarioResponse;

public interface ConversionInventarioService {

    ConversionInventarioResponse convertir(Long empresaId, ConvertirInventarioRequest request);
}
