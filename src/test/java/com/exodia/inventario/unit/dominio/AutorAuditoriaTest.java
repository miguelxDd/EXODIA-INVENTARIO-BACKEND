package com.exodia.inventario.unit.dominio;

import com.exodia.inventario.config.JpaAuditConfig;
import com.exodia.sesion.Sesion;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.preauth.PreAuthenticatedAuthenticationToken;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

@Tag("unit")
class AutorAuditoriaTest {

    @AfterEach
    void limpiar() {
        SecurityContextHolder.clearContext();
    }

    private static Optional<Long> autorCon(long usuario, Sesion.Origen.Tipo tipo) {
        var sesion = com.exodia.sesion.prueba.SesionesDePrueba.conModulos(usuario, 1L, List.of(), Instant.now().plusSeconds(60), null, null, false, Set.of(),
                null, null, new Sesion.Origen(tipo, "ventas"), null);
        SecurityContextHolder.getContext()
                .setAuthentication(new PreAuthenticatedAuthenticationToken(sesion, "t", List.of()));
        return new JpaAuditConfig().auditorProvider().getCurrentAuditor();
    }

    @Test
    void elAutorEsElUsuarioOriginalYNadieCuandoNoHayUsuario() {
        assertEquals(Optional.empty(), new JpaAuditConfig().auditorProvider().getCurrentAuditor());
        assertEquals(Optional.of(7L), autorCon(7, Sesion.Origen.Tipo.USUARIO));
        assertEquals(Optional.of(31L), autorCon(31, Sesion.Origen.Tipo.DELEGADA));
        assertEquals(Optional.empty(), autorCon(0, Sesion.Origen.Tipo.SERVICIO));
    }
}
