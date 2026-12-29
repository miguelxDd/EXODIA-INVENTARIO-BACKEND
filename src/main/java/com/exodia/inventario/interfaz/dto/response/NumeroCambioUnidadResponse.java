package com.exodia.inventario.interfaz.dto.response;

import java.util.UUID;

public record NumeroCambioUnidadResponse(UUID cambioId, String estado, String numero) {}
