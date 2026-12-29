package com.exodia.inventario.integration;

import com.exodia.inventario.domain.modelo.catalogo.Empresa;
import com.exodia.inventario.infraestructura.listener.EnrutadorEventos;
import com.exodia.inventario.repository.catalogo.EmpresaRepository;
import com.exodia.mensajeria.EventoIntegracion;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Tag("integration")
class EmpresaEventoIntegrationTest extends BaseIntegrationTest {

    @Autowired private EnrutadorEventos consumidor;
    @Autowired private EmpresaRepository empresas;

    private void llega(long empresa, String hecho, String nombre, boolean activa, int version) {
        consumidor.procesar(EventoIntegracion.nuevo("configuracion.empresa." + hecho, empresa, "configuracion",
                Map.<String, Object>of("razonSocial", nombre, "activa", activa)).conVersion(version));
    }

    @Test
    void actualizaNombreYEstadoEIgnoraVersionesAnteriores() {
        long id = empresas.save(Empresa.builder().codigo("EV-" + UUID.randomUUID().toString().substring(0, 8))
                .nombre("Antes").build()).getId();

        llega(id, "desactivada", "Después", false, 3);
        llega(id, "reactivada", "Vieja", true, 2);

        Empresa empresa = empresas.findById(id).orElseThrow();
        assertEquals("Después", empresa.getNombre());
        assertFalse(empresa.getActivo());

        llega(id, "reactivada", "Después", true, 4);
        assertTrue(empresas.findById(id).orElseThrow().getActivo());
    }
}
