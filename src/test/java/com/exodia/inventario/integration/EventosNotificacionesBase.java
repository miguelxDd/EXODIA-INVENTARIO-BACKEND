package com.exodia.inventario.integration;

import com.exodia.inventario.aplicacion.comando.OperacionService;
import com.exodia.inventario.domain.enums.TipoOperacionCodigo;
import com.exodia.inventario.domain.modelo.catalogo.*;
import com.exodia.inventario.domain.modelo.contenedor.Contenedor;
import com.exodia.inventario.domain.modelo.contenedor.Lote;
import com.exodia.inventario.repository.catalogo.*;
import com.exodia.inventario.repository.contenedor.ContenedorRepository;
import com.exodia.inventario.repository.contenedor.LoteRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

abstract class EventosNotificacionesBase extends BaseIntegrationTest {

    @Autowired protected OperacionService operaciones;
    @Autowired protected JdbcTemplate jdbc;
    @Autowired private EmpresaRepository empresas;
    @Autowired private BodegaRepository bodegas;
    @Autowired private UbicacionRepository ubicaciones;
    @Autowired private UnidadRepository unidades;
    @Autowired private EstadoContenedorRepository estados;
    @Autowired private ContenedorRepository contenedores;
    @Autowired private LoteRepository lotes;
    @Autowired private PlatformTransactionManager transacciones;

    private final ObjectMapper json = new ObjectMapper();

    protected record Escenario(Empresa empresa, Bodega bodega, Ubicacion ubicacion, Unidad unidad) {}

    protected Escenario escenario() {
        String codigo = "EV-" + UUID.randomUUID().toString().substring(0, 8);
        var empresa = empresas.save(Empresa.builder().codigo(codigo).nombre("Eventos").build());
        var bodega = bodegas.save(Bodega.builder().empresa(empresa).codigo("B1").nombre("Bodega central").build());
        var ubicacion = ubicaciones.save(Ubicacion.builder().bodega(bodega).codigo("U1").nombre("Ubicación").build());
        var unidad = unidades.save(Unidad.builder().empresa(empresa).codigo("UND").nombre("Unidad")
                .abreviatura("und").build());
        return new Escenario(empresa, bodega, ubicacion, unidad);
    }

    protected Lote lote(Escenario e, long producto, String numero, LocalDate vence) {
        var lote = Lote.builder().empresa(e.empresa()).productoId(producto).numeroLote(numero)
                .fechaVencimiento(vence).build();
        return lotes.save(lote);
    }

    protected Contenedor contenedor(Escenario e, long producto, Lote lote, String cantidad) {
        var contenedor = contenedores.save(Contenedor.builder().empresa(e.empresa())
                .codigoBarras("C-" + UUID.randomUUID()).productoId(producto).unidad(e.unidad()).bodega(e.bodega())
                .ubicacion(e.ubicacion()).precioUnitario(BigDecimal.ONE).lote(lote)
                .numeroLote(lote == null ? null : lote.getNumeroLote())
                .fechaVencimiento(lote == null ? null : lote.getFechaVencimiento())
                .estado(estados.findByCodigo("DISPONIBLE").orElseThrow()).build());
        if (cantidad != null) mover(contenedor, TipoOperacionCodigo.AJUSTE_POSITIVO, cantidad);
        return contenedor;
    }

    protected void mover(Contenedor contenedor, TipoOperacionCodigo tipo, String cantidad) {
        en(() -> operaciones.crearOperacion(contenedor, tipo, new BigDecimal(cantidad), "prueba"));
    }

    protected void en(Runnable tarea) {
        new TransactionTemplate(transacciones).executeWithoutResult(estado -> tarea.run());
    }

    protected List<JsonNode> eventos(Escenario e, String tipo) {
        var lista = new ArrayList<JsonNode>();
        for (String contenido : jdbc.queryForList("SELECT contenido FROM inv_outbox WHERE tipo = ? "
                + "AND (contenido::json ->> 'empresaId')::bigint = ? ORDER BY id", String.class, tipo,
                e.empresa().getId())) {
            try {
                lista.add(json.readTree(contenido));
            } catch (Exception ex) {
                throw new IllegalStateException(ex);
            }
        }
        return lista;
    }
}
