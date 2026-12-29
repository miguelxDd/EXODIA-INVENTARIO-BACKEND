package com.exodia.inventario.interfaz.rest.inventario;

import com.exodia.sesion.autorizacion.RequiereAccion;
import com.exodia.inventario.aplicacion.consulta.LecturaQueryService;
import com.exodia.inventario.interfaz.dto.response.ApiResponse;
import com.exodia.inventario.interfaz.dto.response.LecturaResponse;
import com.exodia.sesion.EmpresaActual;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/lecturas")
@RequiredArgsConstructor
@Tag(name = "Lecturas", description = "Resolucion de codigos leidos con lector laser o camara")
public class LecturaController {

    private final LecturaQueryService lecturaQueryService;

    @RequiereAccion("inventario.stock.consultar")
    @GetMapping("/{codigo:.+}")
    @Operation(summary = "Resolver un codigo leido",
            description = "Identifica a que entidad de Inventario de la empresa de la sesion pertenece el codigo. "
                    + "Acepta tambien el enlace de un QR, un SSCC y lecturas GS1 (usa el parametro si traen barras o GS)")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Entidad identificada"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "El codigo no es de Inventario"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Cadena GS1 mal formada")
    })
    public ResponseEntity<ApiResponse<LecturaResponse>> resolverPorRuta(
            @EmpresaActual Long empresaId,
            @PathVariable String codigo) {
        return ResponseEntity.ok(ApiResponse.exitoso(lecturaQueryService.resolver(empresaId, codigo)));
    }

    @RequiereAccion("inventario.stock.consultar")
    @GetMapping
    @Operation(summary = "Resolver un codigo leido por parametro",
            description = "Igual que la consulta por ruta; sirve para codigos con barra inclinada")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Entidad identificada"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "El codigo no es de Inventario"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Cadena GS1 mal formada")
    })
    public ResponseEntity<ApiResponse<LecturaResponse>> resolverPorParametro(
            @EmpresaActual Long empresaId,
            @RequestParam String codigo) {
        return ResponseEntity.ok(ApiResponse.exitoso(lecturaQueryService.resolver(empresaId, codigo)));
    }
}
