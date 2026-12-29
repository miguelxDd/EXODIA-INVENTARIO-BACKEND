package com.exodia.inventario.integration;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Tag("integration")
@org.springframework.context.annotation.Import(CanalDeCatalogo.class)
class UnidadesProyeccionIntegrationTest extends EscenarioCoberturaBase {

    @org.springframework.beans.factory.annotation.Autowired
    private com.exodia.inventario.domain.servicio.EquivalenciaUnidad equivalencias;

    private static final AtomicLong IDS = new AtomicLong(50_000);

    @Override
    protected long empresaDelEscenario() {
        return 7201L;
    }

    private void conModulos(String... modulos) {
        autenticarConEmpresa(AUTORIZACION.substring(7), empresa, "COB-" + empresa, modulos);
    }

    private String cuerpo(String codigo, String magnitud, String factor, int decimales, long version) {
        return """
                {"codigo": "%s", "nombre": "%s", "abreviatura": "%s", "magnitud": "%s", "factorReferencia": %s,
                 "decimales": %d, "activo": true, "version": %d}
                """.formatted(codigo, codigo, codigo, magnitud, factor, decimales, version);
    }

    private JsonNode proyectar(long id, String cuerpo, int... esperados) throws Exception {
        conModulos("catalogo", "inventario");
        return enviar(MockMvcRequestBuilders.put("/interno/v1/unidades/" + id + "/proyeccion"), cuerpo, esperados);
    }

    private long proyectada(String magnitud, String factor, int decimales) throws Exception {
        long id = IDS.incrementAndGet();
        proyectar(id, cuerpo("P" + id, magnitud, factor, decimales, 1), 200);
        return id;
    }

    @Test
    void laProyeccionConservaElIdEIgnoraVersionesViejas() throws Exception {
        long id = IDS.incrementAndGet();
        assertEquals(id, proyectar(id, cuerpo("LB" + id, "MASA", "0.45359237", 4, 5), 200).get("id").asLong());

        proyectar(id, cuerpo("LB" + id, "MASA", "0.45359237", 4, 5), 200);
        JsonNode vieja = proyectar(id, cuerpo("VIEJA" + id, "MASA", "1", 2, 4), 200);

        assertEquals("LB" + id, vieja.get("codigo").asText());
        assertEquals(4, vieja.get("decimales").asInt());
        assertEquals("NUEVA" + id, proyectar(id, cuerpo("NUEVA" + id, "MASA", "0.45359237", 4, 6), 200)
                .get("codigo").asText());
        conModulos("inventario");
        assertTrue(crearUnidad("LOC") > id, "la secuencia no puede repetir un id proyectado");
    }

    @Test
    void elCodigoDeHaciendaEsElQueEnviaCatalogo() throws Exception {
        long id = proyectada("CONTEO", "1", 0);
        conModulos("inventario");
        assertFalse(obtener("/api/v1/unidades/" + id).hasNonNull("codigoMh"));

        proyectar(id, cuerpo("P" + id, "CONTEO", "1", 0, 2).replace("\"version\": 2", "\"version\": 2, \"codigoMh\": 59"),
                200);
        proyectar(id, cuerpo("P" + id, "CONTEO", "1", 0, 3), 200);

        conModulos("inventario");
        assertEquals(59, obtener("/api/v1/unidades/" + id).get("codigoMh").asInt());
        boolean enLista = false;
        for (JsonNode unidad : obtener("/api/v1/unidades")) {
            enLista |= unidad.get("id").asLong() == id && unidad.path("codigoMh").asInt() == 59;
        }
        assertTrue(enLista);
    }

    @Test
    void rechazaAjenasIncoherentesYSinElModuloDeCatalogo() throws Exception {
        long propia = proyectada("CONTEO", "1", 0);
        proyectar(IDS.incrementAndGet(), cuerpo("SINFACTOR", "MASA", "null", 2, 1), 400);
        proyectar(IDS.incrementAndGet(), cuerpo("CONFACTOR", "OTRA", "1", 2, 1), 400);
        proyectar(IDS.incrementAndGet(), cuerpo("P" + propia, "CONTEO", "1", 0, 1), 409);

        var sinPermiso = mockMvc.perform(MockMvcRequestBuilders.put("/interno/v1/unidades/" + propia + "/proyeccion")
                .header("Authorization", AUTORIZACION)).andReturn();
        assertEquals(401, sinPermiso.getResponse().getStatus());

        long ajena = 7202L;
        jdbc.update("INSERT INTO inv_empresas (id, codigo, nombre) VALUES (?, ?, ?) ON CONFLICT DO NOTHING",
                ajena, "COB-" + ajena, "Empresa " + ajena);
        empresa = ajena;
        proyectar(propia, cuerpo("ROBO", "CONTEO", "1", 0, 99), 404);
        assertEquals(404, llamar(MockMvcRequestBuilders.get("/interno/v1/unidades/" + propia + "/uso"), null, null)
                .getResponse().getStatus());
    }

    @Test
    void elUsoDescribeLoQueImpideDesactivar() throws Exception {
        long usada = proyectada("CONTEO", "1", 0);
        long libre = proyectada("CONTEO", "12", 0);
        recibir(nuevoProducto(), usada, ubicacion, 3);

        JsonNode uso = obtener("/interno/v1/unidades/" + usada + "/uso");
        assertTrue(uso.get("enUso").asBoolean());
        assertEquals("1 contenedor con existencias", uso.at("/usos/0").asText());
        assertFalse(obtener("/interno/v1/unidades/" + libre + "/uso").get("enUso").asBoolean());
        assertTrue(obtener("/interno/v1/unidades?incluirInactivas=true").size() >= 3);
    }

    @Test
    void lasUniversalesConviertenSinReglasYElConteoNoAdmiteFracciones() throws Exception {
        long kg = proyectada("MASA", "1", 4);
        long lb = proyectada("MASA", "0.45359237", 4);
        long ciento = proyectada("CONTEO", "100", 0);
        long suelta = proyectada("CONTEO", "1", 0);
        unidadBaseDelCatalogo(kg);
        long producto = nuevoProducto();
        long contenedor = recibir(producto, kg, ubicacion, 23);

        assertEquals(50.706320, equivalencias.resolver(empresa, null, kg, lb).orElseThrow()
                .convertir(java.math.BigDecimal.valueOf(23), 6).doubleValue(), 0.000001);

        JsonNode convertido = enviar(post("/api/v1/inventario/conversiones"), """
                {"contenedorId": %d, "unidadDestinoId": %d, "cantidadOrigen": 23}
                """.formatted(contenedor, lb), 200, 201);
        assertEquals(50.7063, convertido.get("cantidadDestino").asDouble(), 0.0000001);

        long sueltas = recibir(nuevoProducto(), suelta, ubicacion, 50);
        enviar(post("/api/v1/inventario/conversiones"), """
                {"contenedorId": %d, "unidadDestinoId": %d, "cantidadOrigen": 50}
                """.formatted(sueltas, ciento), 422);
        assertStock(sueltas, 50);
    }
}
