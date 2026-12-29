package com.exodia.inventario.unit.infraestructura.integracion;

import com.exodia.sesion.servicio.TokensServicio;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** El token falso nombra las acciones pedidas, para comprobar con qué identidad salió la llamada. */
final class TokensFalsos {
    static TokensServicio crear() {
        var tokens = mock(TokensServicio.class);
        when(tokens.obtener(any())).thenAnswer(TokensFalsos::emitir);
        when(tokens.obtener(any(), anyString())).thenAnswer(TokensFalsos::emitir);
        return tokens;
    }

    private static String emitir(org.mockito.invocation.InvocationOnMock llamada) {
        TokensServicio.Solicitud solicitud = llamada.getArgument(0);
        return "svc:" + String.join(",", solicitud.acciones());
    }
}
