package com.exodia.inventario.aplicacion.consulta;

import com.exodia.inventario.domain.enums.TipoReferencia;
import com.exodia.inventario.interfaz.dto.response.OperacionResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Número con el que se reconoce el documento que originó un movimiento. */
@Component
@RequiredArgsConstructor
public class DocumentosDeReferencia {

    private static final Map<TipoReferencia, String> CONSULTAS = Map.of(
            // Movimientos y conversiones no tienen documento propio: se reconocen por el contenedor.
            TipoReferencia.MOVIMIENTO, propia("inv_contenedores", "codigo_barras"),
            TipoReferencia.CONVERSION, propia("inv_contenedores", "codigo_barras"),
            TipoReferencia.CAMBIO_UNIDAD, propia("inv_cambios_unidad", "numero"),
            TipoReferencia.RECEPCION, propia("inv_recepciones", "numero_recepcion"),
            TipoReferencia.TRANSFERENCIA, propia("inv_transferencias", "numero_transferencia"),
            TipoReferencia.AJUSTE, propia("inv_ajustes", "numero_ajuste"),
            TipoReferencia.PICKING, propia("inv_ordenes_picking", "numero_orden"),
            TipoReferencia.CONTEO_FISICO, propia("inv_conteos_fisicos", "numero_conteo"),
            // La venta es de otro servicio: se muestra la salida de Inventario que la atendió.
            TipoReferencia.VENTA, """
                    SELECT s.venta_id, COALESCE(p.numero_orden, a.numero_ajuste)
                    FROM inv_salidas_venta s
                    LEFT JOIN inv_ordenes_picking p ON s.origen = 'inv_ordenes_picking' AND p.id = s.origen_id
                    LEFT JOIN inv_ajustes a ON s.origen = 'inv_ajustes' AND a.id = s.origen_id
                    WHERE s.empresa_id = :e AND s.venta_id IN (:ids)
                    """);

    private final NamedParameterJdbcTemplate jdbc;

    private static String propia(String tabla, String numero) {
        return "SELECT id, " + numero + " FROM " + tabla + " WHERE empresa_id = :e AND id IN (:ids)";
    }

    public List<OperacionResponse> anotar(long empresaId, List<OperacionResponse> operaciones) {
        var numeros = new HashMap<String, Map<Long, String>>();
        operaciones.stream()
                .filter(o -> o.tipoReferencia() != null && o.referenciaId() != null)
                .collect(Collectors.groupingBy(OperacionResponse::tipoReferencia,
                        Collectors.mapping(OperacionResponse::referenciaId, Collectors.toSet())))
                .forEach((tipo, ids) -> numeros.put(tipo, numeros(empresaId, TipoReferencia.valueOf(tipo), ids)));
        return operaciones.stream().map(o -> {
            var deSuTipo = numeros.get(o.tipoReferencia());
            return deSuTipo == null || o.referenciaId() == null ? o : o.conDocumento(deSuTipo.get(o.referenciaId()));
        }).toList();
    }

    public Map<Long, String> numeros(long empresaId, TipoReferencia tipo, Collection<Long> ids) {
        String consulta = tipo == null ? null : CONSULTAS.get(tipo);
        if (consulta == null || ids.isEmpty()) {
            return Map.of();
        }
        var numeros = new HashMap<Long, String>();
        jdbc.query(consulta, Map.of("e", empresaId, "ids", ids),
                rs -> { numeros.put(rs.getLong(1), rs.getString(2)); });
        return numeros;
    }
}
