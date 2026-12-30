package com.exodia.inventario.aplicacion.consulta;

import com.exodia.inventario.interfaz.dto.response.SaldoAlCorteResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;

/** Valor del inventario al terminar una fecha, según el costo con que se asentó cada movimiento. */
@Service
@RequiredArgsConstructor
public class SaldoAlCorteQueryService {
    private final JdbcTemplate jdbc;

    public SaldoAlCorteResponse valor(long empresaId, LocalDate fecha) {
        var total = jdbc.queryForObject("SELECT COALESCE(SUM(importe), 0) FROM inv_costos_operacion "
                + "WHERE empresa_id = ? AND fecha <= ? AND NOT interno", BigDecimal.class, empresaId, fecha);
        return new SaldoAlCorteResponse(fecha, total.setScale(2, RoundingMode.HALF_UP));
    }
}
