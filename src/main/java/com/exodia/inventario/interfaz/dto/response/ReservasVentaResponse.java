package com.exodia.inventario.interfaz.dto.response;

import java.util.List;

public record ReservasVentaResponse(long ventaId, List<ReservaResponse> reservas) {}
