package com.exodia.inventario.interfaz.rest.inventario;

import com.exodia.inventario.aplicacion.consulta.ExistenciasAlcanceQueryService;
import com.exodia.inventario.aplicacion.consulta.ExistenciasAlcanceQueryService.Pagina;
import com.exodia.inventario.domain.enums.TipoAlcance;
import com.exodia.inventario.interfaz.dto.response.ApiResponse;
import com.exodia.inventario.interfaz.dto.response.ExistenciasAlcanceResponse;
import com.exodia.sesion.EmpresaActual;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import static com.exodia.inventario.util.InventarioConstantes.MAX_RESULTADOS_PAGINA;

@RestController
@PreAuthorize("hasAuthority('ROLE_inventario')")
@RequestMapping("/api/v1/existencias")
@RequiredArgsConstructor
@Tag(name = "Existencias", description = "Consulta de existencias por alcance con un solo escaneo")
public class ExistenciasController {

    private final ExistenciasAlcanceQueryService consulta;

    @GetMapping("/alcance")
    @Operation(summary = "Ficha de un alcance",
            description = "Por codigo leido (parametro codigo) o por tipo e id. Solo lectura")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Ficha del alcance"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Faltan datos o el codigo no es un alcance"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "No existe en la empresa de la sesion")
    })
    public ApiResponse<ExistenciasAlcanceResponse> alcance(
            @EmpresaActual Long empresaId,
            @RequestParam(required = false) String codigo,
            @RequestParam(required = false) TipoAlcance tipo,
            @RequestParam(required = false) Long id,
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "20") int tamano,
            @RequestParam(defaultValue = "0") int paginaProductos,
            @RequestParam(defaultValue = "50") int tamanoProductos) {
        return ApiResponse.exitoso(consulta.consultar(empresaId, codigo, tipo, id, pagina(pagina, tamano),
                pagina(paginaProductos, tamanoProductos)));
    }

    private static Pagina pagina(int numero, int tamanio) {
        return new Pagina(Math.max(numero, 0), Math.clamp(tamanio, 1, MAX_RESULTADOS_PAGINA));
    }
}
