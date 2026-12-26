package com.exodia.inventario.integration;

import com.exodia.inventario.domain.modelo.catalogo.Bodega;
import com.exodia.inventario.domain.modelo.catalogo.Empresa;
import com.exodia.inventario.domain.modelo.catalogo.Ubicacion;
import com.exodia.inventario.domain.modelo.catalogo.Unidad;
import com.exodia.inventario.repository.catalogo.BodegaRepository;
import com.exodia.inventario.repository.catalogo.EmpresaRepository;
import com.exodia.inventario.repository.catalogo.UbicacionRepository;
import com.exodia.inventario.repository.catalogo.UnidadRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc
abstract class EscenarioBodegaIntegrationTest extends BaseIntegrationTest {

    @Autowired protected MockMvc mockMvc;
    @Autowired protected EmpresaRepository empresaRepository;
    @Autowired protected BodegaRepository bodegaRepository;
    @Autowired protected UbicacionRepository ubicacionRepository;
    @Autowired protected UnidadRepository unidadRepository;
    protected final ObjectMapper json = new ObjectMapper();

    protected Long empresaId;
    protected Long bodegaId;
    protected Long ubicacionId;
    protected Long unidadId;

    @Override
    protected long empresaDelEscenario() {
        return empresaId;
    }

    protected void prepararEscenario(String sufijo) {
        Empresa empresa = empresaRepository.findAll().stream()
                .filter(e -> ("EB-" + sufijo).equals(e.getCodigo())).findFirst()
                .orElseGet(() -> empresaRepository.save(
                        Empresa.builder().codigo("EB-" + sufijo).nombre("Empresa " + sufijo).build()));
        empresaId = empresa.getId();
        autenticarEmpresa(empresaId);
        Bodega bodega = bodegaRepository.findByEmpresaIdAndActivoTrue(empresaId).stream()
                .filter(b -> ("B-" + sufijo).equals(b.getCodigo())).findFirst()
                .orElseGet(() -> bodegaRepository.save(
                        Bodega.builder().empresa(empresa).codigo("B-" + sufijo).nombre("Bodega " + sufijo).build()));
        bodegaId = bodega.getId();
        Ubicacion ubicacion = ubicacionRepository.findByBodegaIdAndActivoTrue(bodegaId).stream()
                .filter(u -> ("U-" + sufijo).equals(u.getCodigo())).findFirst()
                .orElseGet(() -> ubicacionRepository.save(
                        Ubicacion.builder().bodega(bodega).codigo("U-" + sufijo).nombre("Ubicacion " + sufijo).build()));
        ubicacionId = ubicacion.getId();
        Unidad unidad = unidadRepository.findByEmpresaIdAndActivoTrue(empresaId).stream()
                .filter(u -> ("UN-" + sufijo).equals(u.getCodigo())).findFirst()
                .orElseGet(() -> unidadRepository.save(
                        Unidad.builder().empresa(empresa).codigo("UN-" + sufijo).nombre("Unidad").abreviatura("UN").build()));
        unidadId = unidad.getId();
    }

    protected JsonNode recepcionar(String tipo, long productoId, int cantidad) throws Exception {
        String cuerpo = """
                {"bodegaId":%d,"tipoRecepcion":"%s","lineas":[{"productoId":%d,"unidadId":%d,
                "ubicacionId":%d,"cantidad":%d,"precioUnitario":3.00}]}
                """.formatted(bodegaId, tipo, productoId, unidadId, ubicacionId, cantidad);
        String respuesta = mockMvc.perform(post("/api/v1/recepciones")
                        .header("Idempotency-Key", java.util.UUID.randomUUID().toString())
                        .header("Authorization", AUTORIZACION)
                        .contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return json.readTree(respuesta).path("datos");
    }
}
