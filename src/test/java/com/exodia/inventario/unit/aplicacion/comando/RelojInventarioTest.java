package com.exodia.inventario.unit.aplicacion.comando;

import com.exodia.inventario.aplicacion.comando.costeo.RelojInventario;
import com.exodia.sesion.Sesion;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.preauth.PreAuthenticatedAuthenticationToken;

import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("unit")
class RelojInventarioTest {

    // 31-12-2026 23:30 en El Salvador; en UTC ya es 1 de enero.
    private final RelojInventario reloj = new RelojInventario() {
        @Override
        public OffsetDateTime ahora() {
            return OffsetDateTime.parse("2027-01-01T05:30:00Z");
        }
    };

    @AfterEach
    void limpiar() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void aLasOnceYMediaDeLaNocheSigueSiendoElMismoDia() {
        assertThat(reloj.hoy()).isEqualTo(LocalDate.of(2026, 12, 31));
    }

    @Test
    void unaEmpresaMasAlEsteYaEstaEnElDiaSiguiente() {
        var sesion = new Sesion(1, 1, Instant.MAX, "E1", "Empresa", Set.of(), null, null, null, null, null, null, null,
                "America/New_York");
        SecurityContextHolder.getContext()
                .setAuthentication(new PreAuthenticatedAuthenticationToken(sesion, "token", List.of()));

        assertThat(reloj.hoy()).isEqualTo(LocalDate.of(2027, 1, 1));
    }
}
