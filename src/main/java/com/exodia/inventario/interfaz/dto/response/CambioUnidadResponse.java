package com.exodia.inventario.interfaz.dto.response;

import com.exodia.inventario.domain.vo.BloqueoCambio;

import java.util.List;
import java.util.UUID;

public record CambioUnidadResponse(
        UUID cambioId,
        String estado,
        String numero,
        List<BloqueoCambio> bloqueos,
        ResumenCambioUnidadResponse resumen) {
}
