package com.exodia.inventario.interfaz.rest.interno;

import com.exodia.sesion.autorizacion.RequiereAccion;
import com.exodia.inventario.aplicacion.comando.UnidadService;
import com.exodia.inventario.aplicacion.comando.unidad.ProyeccionUnidadService;
import com.exodia.inventario.aplicacion.comando.ConversionUnidadService;
import com.exodia.inventario.aplicacion.comando.unidad.ProyeccionConversionService;
import com.exodia.inventario.interfaz.mapper.UnidadMapper;
import com.exodia.inventario.repository.catalogo.ProyeccionConversionRepository;
import com.exodia.inventario.domain.vo.DatosUnidad;
import com.exodia.inventario.domain.vo.MedidaUnidad;
import com.exodia.inventario.interfaz.dto.request.ActualizarProyeccionUnidadRequest;
import com.exodia.inventario.interfaz.dto.request.ActualizarProyeccionConversionRequest;
import com.exodia.inventario.interfaz.dto.response.ApiResponse;
import com.exodia.inventario.interfaz.dto.response.UnidadResponse;
import com.exodia.inventario.interfaz.dto.response.UsoUnidadResponse;
import com.exodia.inventario.interfaz.dto.response.ConversionUnidadResponse;
import com.exodia.sesion.EmpresaActual;
import io.swagger.v3.oas.annotations.Hidden;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Lo que Catálogo necesita de Inventario; la consulta de una sola unidad está en ExistenciasInternoController. */
@Hidden
@RestController
@RequestMapping("/interno/v1")
@RequiredArgsConstructor
public class UnidadInternoController {
    private final UnidadService unidades;
    private final ProyeccionUnidadService proyeccionUnidades;
    private final ConversionUnidadService conversiones;
    private final ProyeccionConversionService proyeccionConversiones;
    private final UnidadMapper mapper;

    @RequiereAccion("inventario.unidad.consultar")
    @GetMapping("/unidades")
    public ApiResponse<List<UnidadResponse>> listar(@EmpresaActual Long empresaId,
            @RequestParam(defaultValue = "false") boolean incluirInactivas) {
        return ApiResponse.exitoso(unidades.listarPorEmpresa(empresaId, incluirInactivas));
    }

    @RequiereAccion("inventario.unidad.consultar")
    @GetMapping("/unidades/{id}/uso")
    public ApiResponse<UsoUnidadResponse> uso(@EmpresaActual Long empresaId, @PathVariable Long id) {
        return ApiResponse.exitoso(unidades.uso(empresaId, id));
    }

    @RequiereAccion("inventario.unidad.proyectar")
    @PutMapping("/unidades/{id}/proyeccion")
    public ApiResponse<UnidadResponse> proyectarUnidad(@EmpresaActual Long empresaId, @PathVariable Long id,
            @Valid @RequestBody ActualizarProyeccionUnidadRequest r) {
        var datos = new DatosUnidad(r.codigo(), r.nombre(), r.abreviatura(),
                new MedidaUnidad(r.magnitud(), r.factorReferencia()), r.decimales(), r.activo(), r.version(),
                r.codigoMh());
        return ApiResponse.exitoso(mapper.toResponse(proyeccionUnidades.proyectar(empresaId, id, datos)));
    }

    @RequiereAccion("inventario.unidad.consultar")
    @GetMapping("/conversiones-unidad")
    public ApiResponse<List<ConversionUnidadResponse>> listarConversiones(@EmpresaActual Long empresaId,
            @RequestParam(defaultValue = "false") boolean incluirInactivas) {
        return ApiResponse.exitoso(conversiones.listarPorEmpresa(empresaId, incluirInactivas));
    }

    @RequiereAccion("inventario.unidad.proyectar")
    @PutMapping("/conversiones-unidad/{id}/proyeccion")
    public ApiResponse<Void> proyectarConversion(@EmpresaActual Long empresaId, @PathVariable Long id,
            @Valid @RequestBody ActualizarProyeccionConversionRequest r) {
        proyeccionConversiones.proyectar(empresaId, id, new ProyeccionConversionRepository.Datos(r.productoId(),
                r.unidadOrigenId(), r.unidadDestinoId(), r.factor(), r.operacion(), r.activo(), r.version()));
        return ApiResponse.exitoso((Void) null);
    }
}
