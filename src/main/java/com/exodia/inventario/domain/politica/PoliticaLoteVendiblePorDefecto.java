package com.exodia.inventario.domain.politica;

import com.exodia.inventario.domain.enums.EstadoLote;
import com.exodia.inventario.domain.modelo.contenedor.Contenedor;

import java.time.LocalDate;
import java.util.Optional;

public class PoliticaLoteVendiblePorDefecto implements PoliticaLoteVendible {

    @Override
    public Optional<String> impedimento(Contenedor contenedor, LocalDate hoy, boolean venderVencidos) {
        if (contenedor.getLote() != null && contenedor.getLote().getEstado() != EstadoLote.ACTIVO) {
            return Optional.of("el lote está en estado " + contenedor.getLote().getEstado());
        }
        if (!venderVencidos && contenedor.getFechaVencimiento() != null && contenedor.getFechaVencimiento().isBefore(hoy)) {
            return Optional.of("vencio el " + contenedor.getFechaVencimiento());
        }
        return Optional.empty();
    }
}
