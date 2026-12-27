package com.exodia.inventario.integration;

import com.exodia.codigos.gs1.Sscc;
import com.exodia.inventario.aplicacion.comando.AsignadorSscc;
import com.exodia.inventario.aplicacion.comando.ProyeccionGs1;
import com.exodia.inventario.domain.modelo.catalogo.Empresa;
import com.exodia.inventario.domain.modelo.contenedor.Contenedor;
import com.exodia.inventario.infraestructura.integracion.EmpresaGs1Adapter;
import com.exodia.inventario.infraestructura.integracion.ProductoAdapter;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Executors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Tag("integration")
@TestPropertySource(properties = {"EXODIA_ENLACE_BASE=https://erp.ejemplo.test", "inventario.gs1.vigencia=0s"})
class EtiquetaGs1IntegrationTest extends EscenarioBodegaIntegrationTest {

    private static final String GTIN = "07501234567893";
    private static final String PREFIJO = "7501234";

    @MockitoBean private EmpresaGs1Adapter configuracion;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private ProyeccionGs1 proyeccion;
    @Autowired private AsignadorSscc asignador;
    @Autowired private PlatformTransactionManager transacciones;

    @BeforeEach
    void setUp() {
        prepararEscenario("G1");
        conPrefijo(PREFIJO);
        when(productoAdapter.gtin(empresaId, 830L)).thenReturn(Optional.of(GTIN));
        when(productoAdapter.porCodigo(empresaId, GTIN))
                .thenReturn(Optional.of(new ProductoAdapter.Identificado(830L, "CLV-1", "Clavos", null)));
    }

    private void conPrefijo(String prefijo) {
        when(configuracion.consultar(empresaId)).thenReturn(Optional.of(new EmpresaGs1Adapter.Gs1(prefijo, 3)));
        proyeccion.sincronizar(empresaId);
    }

    private long contenedor(long producto) throws Exception {
        return recepcionar("MANUAL", producto, 12).at("/lineas/0/contenedorId").asLong();
    }

    private String sscc(long contenedorId) {
        return jdbc.queryForObject("SELECT sscc FROM inv_contenedores WHERE id = ?", String.class, contenedorId);
    }

    private JsonNode datos(String ruta, Object... variables) throws Exception {
        return json.readTree(mockMvc.perform(get(ruta, variables).header("Authorization", AUTORIZACION))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("datos");
    }

    private JsonNode lectura(String codigo) throws Exception {
        return json.readTree(mockMvc.perform(get("/api/v1/lecturas").param("codigo", codigo)
                        .header("Authorization", AUTORIZACION))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("datos");
    }

    @Test
    void elContenedorNaceConSsccSoloSiLaEmpresaTienePrefijo() throws Exception {
        long conSscc = contenedor(830);
        String sscc = sscc(conSscc);
        assertTrue(Sscc.valido(sscc));
        assertTrue(sscc.startsWith("3" + PREFIJO));
        assertEquals(sscc, datos("/api/v1/etiquetas/contenedores/{id}", conSscc).path("sscc").asText());

        conPrefijo(null);
        long sin = contenedor(830);
        assertNull(sscc(sin));
        mockMvc.perform(get("/api/v1/etiquetas/contenedores/{id}", sin).param("plantilla", "logistica-gs1")
                        .header("Authorization", AUTORIZACION))
                .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.codigoError").value("INV-039"));
    }

    @Test
    void laSecuenciaNoRepiteSeriesConEscriturasSimultaneas() throws Exception {
        var empresa = empresaRepository.findById(empresaId).orElseThrow();
        var transaccion = new TransactionTemplate(transacciones);
        var tareas = new ArrayList<java.util.concurrent.Callable<String>>();
        for (int i = 0; i < 40; i++) {
            tareas.add(() -> transaccion.execute(t -> {
                var contenedor = Contenedor.builder().empresa(empresa).codigoBarras("X").build();
                asignador.asignar(contenedor);
                return contenedor.getSscc();
            }));
        }
        try (var hilos = Executors.newFixedThreadPool(8)) {
            var series = new HashSet<String>();
            for (var resultado : hilos.invokeAll(tareas)) {
                series.add(resultado.get());
            }
            assertEquals(40, series.size());
        }
    }

    @Test
    void rutasGs1EnZplSvgYPngParaContenedorYLote() throws Exception {
        long id = contenedor(830);
        for (String simbologia : List.of("CODE_128", "QR", "GS1_128", "ITF_14", "GS1_DATA_MATRIX")) {
            for (String formato : List.of("zpl", "svg", "png")) {
                mockMvc.perform(get("/api/v1/etiquetas/contenedores/{id}/{f}", id, formato)
                                .param("simbologia", simbologia).header("Authorization", AUTORIZACION))
                        .andExpect(status().isOk());
            }
        }
        assertTrue(datos("/api/v1/etiquetas/contenedores/{id}?simbologia=QR", id).path("valorCodificado").asText()
                .startsWith("https://erp.ejemplo.test/e/"));
        for (String formato : List.of("zpl", "svg", "png")) {
            mockMvc.perform(get("/api/v1/etiquetas/contenedores/{id}/{f}", id, formato)
                            .param("plantilla", "logistica-gs1").header("Authorization", AUTORIZACION))
                    .andExpect(status().isOk());
        }
        Long lote = jdbc.queryForObject("""
                INSERT INTO inv_lotes (empresa_id, producto_id, numero_lote, fecha_vencimiento)
                VALUES (?, 830, 'A12', DATE '2027-12-31')
                ON CONFLICT (empresa_id, numero_lote, producto_id) DO UPDATE SET numero_lote = 'A12' RETURNING id
                """, Long.class, empresaId);
        assertEquals("(01)07501234567893(17)271231(10)A12",
                datos("/api/v1/etiquetas/lotes/{id}?plantilla=lote-gs1", lote).path("valorCodificado").asText());
        for (String formato : List.of("zpl", "svg", "png")) {
            mockMvc.perform(get("/api/v1/etiquetas/lotes/{id}/{f}", lote, formato).param("plantilla", "lote-gs1")
                    .header("Authorization", AUTORIZACION)).andExpect(status().isOk());
        }
        mockMvc.perform(get("/api/v1/etiquetas/lotes/{id}", lote).param("plantilla", "logistica-gs1")
                        .header("Authorization", AUTORIZACION))
                .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.codigoError").value("INV-039"));
        mockMvc.perform(get("/api/v1/etiquetas/ubicaciones/{id}", ubicacionId).param("simbologia", "GS1_128")
                .header("Authorization", AUTORIZACION)).andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/v1/etiquetas/contenedores/{id}", id).param("plantilla", "otra")
                .header("Authorization", AUTORIZACION)).andExpect(status().isBadRequest());

        JsonNode leido = lectura("]C10107501234567893172712311 0A12".replace(" ", ""));
        assertEquals("LOTE", leido.path("tipo").asText());
        assertEquals(lote, leido.path("id").asLong());

        long sinGtin = contenedor(831);
        mockMvc.perform(get("/api/v1/etiquetas/contenedores/{id}/zpl", sinGtin).param("simbologia", "GS1_128")
                        .header("Authorization", AUTORIZACION))
                .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.codigoError").value("INV-038"))
                .andExpect(jsonPath("$.mensaje").value("El producto no tiene GTIN; usa Code 128"));
    }

    @Test
    void leeSsccProductosGs1YEnlaces() throws Exception {
        long id = contenedor(830);
        String sscc = sscc(id);
        for (String forma : List.of(sscc, "00" + sscc, "(00)" + sscc, "]C100" + sscc)) {
            JsonNode leido = lectura(forma);
            assertEquals("CONTENEDOR", leido.path("tipo").asText(), forma);
            assertEquals(id, leido.path("id").asLong());
            assertEquals(sscc, leido.path("sscc").asText());
            assertEquals(12, leido.path("cantidad").asInt());
        }

        JsonNode producto = lectura("0107501234567893" + "17271231" + "10NUEVO" + "\u001d" + "3724");
        assertEquals("PRODUCTO", producto.path("tipo").asText());
        assertEquals(830, producto.path("productoId").asInt());
        assertEquals("NUEVO", producto.path("numeroLote").asText());
        assertEquals("2027-12-31", producto.path("fechaVencimiento").asText());
        assertEquals(24, producto.path("cantidad").asInt());
        assertEquals(GTIN, producto.path("gtin14").asText());

        String codigo = datos("/api/v1/etiquetas/contenedores/{id}", id).path("codigoBarras").asText();
        String enlace = "https://erp.ejemplo.test/e/" + codigo;
        assertEquals(id, lectura(enlace + "?em=EB-G1").path("id").asLong());
        assertEquals(id, lectura(enlace).path("id").asLong());
        mockMvc.perform(get("/api/v1/lecturas").param("codigo", enlace + "?em=OTRA")
                .header("Authorization", AUTORIZACION)).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/lecturas").param("codigo", "(01)07501234567890")
                .header("Authorization", AUTORIZACION)).andExpect(status().isBadRequest());

        Empresa otra = empresaRepository.findAll().stream().filter(e -> "EB-G1-OTRA".equals(e.getCodigo())).findFirst()
                .orElseGet(() -> empresaRepository.save(Empresa.builder().codigo("EB-G1-OTRA").nombre("Otra").build()));
        autenticarEmpresa(otra.getId());
        try {
            for (String ajena : List.of(sscc, "(00)" + sscc)) {
                mockMvc.perform(get("/api/v1/lecturas").param("codigo", ajena).header("Authorization", AUTORIZACION))
                        .andExpect(status().isNotFound());
            }
            mockMvc.perform(get("/api/v1/etiquetas/contenedores/{id}", id).param("plantilla", "logistica-gs1")
                    .header("Authorization", AUTORIZACION)).andExpect(status().isNotFound());
        } finally {
            autenticarEmpresa(empresaId);
        }
    }

    @Test
    void laConfiguracionExponeElPrefijoYPermiteQuitarElEnlace() throws Exception {
        JsonNode configuracionActual = datos("/api/v1/configuracion-empresa");
        assertTrue(configuracionActual.path("qrComoEnlace").asBoolean());
        assertEquals(PREFIJO, configuracionActual.path("prefijoGs1").asText());
    }
}
