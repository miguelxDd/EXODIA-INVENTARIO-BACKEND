package com.exodia.inventario.aplicacion.consulta.impl;

import com.exodia.inventario.aplicacion.consulta.ConciliacionService;
import com.exodia.inventario.aplicacion.consulta.conciliacion.ReglaCuadre;
import com.exodia.inventario.infraestructura.integracion.EventosNotificaciones;
import com.exodia.inventario.infraestructura.integracion.OutboxService;
import com.exodia.inventario.interfaz.dto.response.ConciliacionResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class ConciliacionServiceImpl implements ConciliacionService {

    private static final int TOPE_POR_REGLA = 200;
    private static final int TOPE_EN_EVENTO = 100;

    private final List<ReglaCuadre> reglas;
    private final OutboxService outbox;
    private final EventosNotificaciones eventos;
    private final JdbcTemplate jdbc;

    @Override
    @Transactional(isolation = Isolation.REPEATABLE_READ, readOnly = true)
    public ConciliacionResponse conciliar(Long empresaId) {
        return evaluar(empresaId);
    }

    @Override
    @Transactional(isolation = Isolation.REPEATABLE_READ)
    public ConciliacionResponse conciliarYRegistrar(Long empresaId) {
        var resultado = evaluar(empresaId);
        if (!resultado.cuadra()) {
            var diferencias = resultado.diferencias();
            var primeras = diferencias.subList(0, Math.min(diferencias.size(), TOPE_EN_EVENTO));
            outbox.registrar(empresaId, "Conciliacion", empresaId, "inventario.conciliacion.diferencia",
                    Map.of("empresaId", empresaId,
                            "totalDiferencias", resultado.totalDiferencias(),
                            "diferencias", primeras),
                    null);
            eventos.diferenciaConciliacion(empresaId, resultado.totalDiferencias(), primeras);
        }
        return resultado;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Long> empresasActivas() {
        return jdbc.queryForList("SELECT id FROM inv_empresas WHERE activo ORDER BY id", Long.class);
    }

    private ConciliacionResponse evaluar(Long empresaId) {
        var resumen = new ArrayList<ConciliacionResponse.Regla>();
        var diferencias = new ArrayList<ConciliacionResponse.Diferencia>();
        reglas.stream()
                .sorted(Comparator.comparingInt(ReglaCuadre::invariante).thenComparing(ReglaCuadre::codigo))
                .forEach(regla -> {
                    var halladas = regla.evaluar(empresaId, TOPE_POR_REGLA);
                    resumen.add(new ConciliacionResponse.Regla(regla.codigo(), regla.invariante(),
                            regla.descripcion(), halladas.size()));
                    diferencias.addAll(halladas);
                });
        return new ConciliacionResponse(empresaId, OffsetDateTime.now(), diferencias.isEmpty(), diferencias.size(),
                resumen, diferencias);
    }
}
