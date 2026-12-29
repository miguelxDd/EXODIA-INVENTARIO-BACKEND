package com.exodia.inventario.integration;

import com.exodia.sesion.Sesion;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@Tag("integration")
@TestPropertySource(properties = "inventario.unidades.administracion=catalogo")
@org.springframework.context.annotation.Import(CanalDeCatalogo.class)
class ConversionesEnCatalogoIntegrationTest extends EscenarioCoberturaBase {

    private static final AtomicLong UNIDADES = new AtomicLong(90_000);
    private static final AtomicLong REGLAS = new AtomicLong(1_000_000);
    private static final String REGLAS_RUTA = "/api/v1/conversiones-unidad";
    private static final String PROYECCION = "/interno/v1/conversiones-unidad";
    private static final String CAMBIOS = "/interno/v1/inventario/cambios-unidad";

    private long caja;

    @Override
    protected long empresaDelEscenario() {
        return 7205L;
    }

    @Override
    protected long crearUnidad(String prefijo) {
        long id = UNIDADES.incrementAndGet();
        jdbc.update("""
                INSERT INTO inv_unidades (id, empresa_id, codigo, nombre, magnitud, decimales)
                VALUES (?, ?, ?, ?, 'OTRA', 4)
                """, id, empresaDelEscenario(), prefijo + id, prefijo + id);
        return id;
    }

    @BeforeEach
    void cajas() {
        conModulos("catalogo", "inventario", "compras", "ventas", "facturacion");
        caja = crearUnidad("CJ");
        unidadBaseDelCatalogo(unidad);
    }

    private void conModulos(String... modulos) {
        when(accesos.consultar(AUTORIZACION.substring(7))).thenReturn(Optional.of(com.exodia.sesion.prueba.SesionesDePrueba.conModulos(4L, empresa,
                List.of(modulos), Instant.now().plusSeconds(600), "COB-" + empresa, "Empresa " + empresa, true)));
    }

    private static String regla(Long producto, long origen, long destino, int factor, boolean activo, long version) {
        return """
                {"productoId": %s, "unidadOrigenId": %d, "unidadDestinoId": %d, "factor": %d,
                 "operacion": "MULTIPLICAR", "activo": %s, "version": %d}
                """.formatted(producto, origen, destino, factor, activo, version);
    }

    private JsonNode proyectar(long id, String cuerpo, int esperado) throws Exception {
        return enviar(MockMvcRequestBuilders.put(PROYECCION + "/" + id + "/proyeccion"), cuerpo, esperado);
    }

    private BigDecimal factor(long producto, long origen, long destino) {
        return jdbc.queryForObject("SELECT factor_conversion FROM inv_conversiones WHERE producto_id = ? "
                        + "AND unidad_origen_id = ? AND unidad_destino_id = ? AND activo", BigDecimal.class,
                producto, origen, destino);
    }

    @Test
    void lasEscriturasSeHacenEnCatalogo() throws Exception {
        String alta = """
                {"unidadOrigenId": %d, "unidadDestinoId": %d, "factorConversion": 10,
                 "tipoOperacion": "MULTIPLICAR"}""".formatted(caja, unidad);
        assertEquals("INV-052", enviar(post(REGLAS_RUTA), alta, 409).get("codigoError").asText());
        long id = REGLAS.incrementAndGet();
        proyectar(id, regla(nuevoProducto(), caja, unidad, 10, true, 0), 200);

        enviar(patch(REGLAS_RUTA + "/" + id), "{\"factorConversion\": 2}", 409);
        assertEquals(409, llamar(MockMvcRequestBuilders.delete(REGLAS_RUTA + "/" + id + "/desactivar"), null, null)
                .getResponse().getStatus());
        assertTrue(obtener(REGLAS_RUTA + "/" + id).get("activo").asBoolean());
    }

    @Test
    void laProyeccionEsIdempotentePorVersion() throws Exception {
        long producto = nuevoProducto();
        long id = REGLAS.incrementAndGet();
        proyectar(id, regla(producto, caja, unidad, 10, true, 1), 200);
        proyectar(id, regla(producto, caja, unidad, 10, true, 1), 200);
        proyectar(id, regla(producto, caja, unidad, 7, true, 0), 200);

        igual("10", factor(producto, caja, unidad));
        long contenedor = recibir(producto, unidad, ubicacion, 40);
        assertStock(contenedor, 40);

        proyectar(id, regla(producto, caja, unidad, 12, false, 2), 200);
        assertEquals(0, obtener(REGLAS_RUTA + "?productoId=" + producto).size());
        assertEquals(1, obtener(REGLAS_RUTA + "?incluirInactivas=true&productoId=" + producto).size());
    }

    @Test
    void elMismoParConOtroIdReemplazaAlResto() throws Exception {
        long producto = nuevoProducto();
        proyectar(REGLAS.incrementAndGet(), regla(producto, caja, unidad, 10, true, 0), 200);
        long vigente = REGLAS.incrementAndGet();
        proyectar(vigente, regla(producto, caja, unidad, 24, true, 0), 200);

        JsonNode reglas = obtener(REGLAS_RUTA + "?incluirInactivas=true&productoId=" + producto);
        assertEquals(1, reglas.size());
        assertEquals(vigente, reglas.at("/0/id").asLong());
    }

    @Test
    void noSeDesactivaUnaReglaConExistenciasConvertidas() throws Exception {
        long producto = nuevoProducto();
        long id = REGLAS.incrementAndGet();
        proyectar(id, regla(producto, unidad, caja, 2, true, 0), 200);
        long contenedor = recibir(producto, unidad, ubicacion, 5);
        enviar(post("/api/v1/inventario/conversiones"), """
                {"contenedorId": %d, "unidadDestinoId": %d, "cantidadOrigen": 5}
                """.formatted(contenedor, caja), 201);

        assertEquals("INV-030", proyectar(id, regla(producto, unidad, caja, 2, false, 1), 409)
                .get("codigoError").asText());
        assertTrue(obtener(REGLAS_RUTA + "/" + id).get("activo").asBoolean());
    }

    @Test
    void soloCatalogoProyectaYSoloEnSuEmpresa() throws Exception {
        long id = REGLAS.incrementAndGet();
        proyectar(id, regla(null, caja, unidad, 10, true, 0), 200);
        conModulos("inventario");
        mockMvc.perform(MockMvcRequestBuilders.put(REGLAS_RUTA + "/" + id + "/proyeccion")
                        .header("Authorization", AUTORIZACION))
                .andExpect(result -> assertEquals(404, result.getResponse().getStatus()));
        mockMvc.perform(MockMvcRequestBuilders.put(PROYECCION + "/" + id + "/proyeccion")
                        .header("Authorization", "Bearer " + CanalDeCatalogo.sinAcciones(empresa)))
                .andExpect(result -> assertEquals(403, result.getResponse().getStatus()));

        long ajena = 7206L;
        jdbc.update("INSERT INTO inv_empresas (id, codigo, nombre) VALUES (?, ?, ?) ON CONFLICT DO NOTHING",
                ajena, "COB-" + ajena, "Empresa " + ajena);
        empresa = ajena;
        conModulos("catalogo");
        proyectar(id, regla(null, caja, unidad, 99, true, 9), 404);
    }

    @Test
    void elCambioDeUnidadExigeLasReglasEnCatalogoYNoLasEscribe() throws Exception {
        long producto = nuevoProducto();
        long nueva = crearUnidad("LB");
        jdbc.update("UPDATE inv_unidades SET magnitud = 'MASA', factor_referencia = 1 WHERE id = ?", unidad);
        jdbc.update("UPDATE inv_unidades SET magnitud = 'MASA', factor_referencia = 0.5 WHERE id = ?", nueva);
        recibir(producto, unidad, ubicacion, 10);
        Long heredada = jdbc.queryForObject("""
                INSERT INTO inv_conversiones (empresa_id, unidad_origen_id, unidad_destino_id, factor_conversion,
                    tipo_operacion, producto_id) VALUES (?, ?, ?, 10, 'MULTIPLICAR', ?) RETURNING id
                """, Long.class, empresa, caja, unidad, producto);
        String cambio = """
                {"productoId": %d, "unidadAnterior": {"id": %d, "factorReferencia": 1},
                 "unidadNueva": {"id": %d, "factorReferencia": 0.5, "decimales": 4}, "factor": 2,
                 "presentacionAnteriorId": null, "presentaciones": [], "preciosNuevos": []}
                """.formatted(producto, unidad, nueva);

        JsonNode simulacion = enviar(post(CAMBIOS + "/simulacion"), cambio, 200);
        assertEquals("EQUIVALENCIAS_SIN_MIGRAR", simulacion.at("/bloqueos/0/codigo").asText());

        proyectar(heredada, regla(producto, caja, unidad, 10, true, 0), 200);
        UUID id = UUID.randomUUID();
        assertEquals("BLOQUEADO", enviar(MockMvcRequestBuilders.put(CAMBIOS + "/" + id), cambio, 200)
                .get("estado").asText());
        enviar(post(CAMBIOS + "/" + id + "/aplicar"), null, 200);
        igual("10", factor(producto, caja, unidad));

        long convertida = REGLAS.incrementAndGet();
        proyectar(heredada, regla(producto, caja, unidad, 10, false, 1), 200);
        proyectar(convertida, regla(producto, caja, nueva, 20, true, 0), 200);
        enviar(post(CAMBIOS + "/" + id + "/finalizar"), null, 200);

        igual("20", factor(producto, caja, nueva));
        assertEquals(1, obtener(REGLAS_RUTA + "?productoId=" + producto).size());
    }

    @Test
    void laFichaSoloGuardaLaToleranciaDeMerma() throws Exception {
        long producto = nuevoProducto();
        obtener("/api/v1/configuracion-producto/" + producto);
        JsonNode ficha = enviar(patch("/api/v1/configuracion-producto/" + producto), """
                {"manejaLote": true, "unidadBaseId": %d, "toleranciaMerma": 3}
                """.formatted(caja), 200);

        assertTrue(!ficha.hasNonNull("unidadBaseId"), ficha.toString());
        assertEquals(3, ficha.get("toleranciaMerma").asInt());
        long contenedor = recibir(producto, unidad, ubicacion, 2);
        assertEquals(unidad, jdbc.queryForObject("SELECT unidad_id FROM inv_costos_producto WHERE empresa_id = ? "
                + "AND producto_id = ?", Long.class, empresa, producto));
        assertStock(contenedor, 2);
    }

    private static void igual(String esperado, BigDecimal obtenido) {
        assertEquals(0, new BigDecimal(esperado).compareTo(obtenido), "esperado " + esperado + " y es " + obtenido);
    }
}
