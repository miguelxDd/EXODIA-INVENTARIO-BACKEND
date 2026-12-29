package com.exodia.inventario.aplicacion.consulta;

import com.exodia.inventario.exception.OperacionInvalidaException;
import com.exodia.inventario.interfaz.dto.response.ExistenciaCorteResponse;
import com.exodia.inventario.interfaz.dto.response.InventarioFisicoResponse;
import com.exodia.inventario.interfaz.dto.response.PaginaResponse;
import com.exodia.inventario.interfaz.dto.response.RegistroControlResponse;
import com.exodia.inventario.interfaz.mapper.RegistroControlMapper;
import com.exodia.inventario.repository.costeo.CierreRepository;
import com.exodia.inventario.repository.costeo.ExistenciasFechaRepository;
import com.exodia.inventario.repository.projection.TramoConsulta;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class FuentesReporteQueryService {

    public static final int MAXIMO = 1000;

    private final com.exodia.inventario.aplicacion.acceso.AlcanceBodegas alcanceBodegas;
    private final ExistenciasFechaRepository existencias;
    private final CierreRepository cierres;
    private final RegistroControlMapper mapper;

    public PaginaResponse<RegistroControlResponse> registroControl(Long empresaId, LocalDate desde, LocalDate hasta,
                                                                   Long productoId, Long bodegaId,
                                                                   Long sucursalId, int page, int size) {
        if (hasta.isBefore(desde) || !hasta.isBefore(desde.plusYears(1))) {
            throw new OperacionInvalidaException("El rango debe ir de desde a hasta y no pasar de un ejercicio");
        }
        var pagina = pagina(page, size);
        var bodegas = alcanceBodegas.pedida(empresaId, bodegaId, sucursalId);
        var filas = existencias.registro(empresaId, desde, hasta, productoId, bodegas, tramo(pagina));
        return pagina(filas.stream().map(mapper::toResponse).toList(), pagina,
                existencias.contarRegistro(empresaId, desde, hasta, productoId, bodegas));
    }

    public PaginaResponse<InventarioFisicoResponse> inventarioFisico(Long empresaId, LocalDate fechaCorte,
                                                                     Long bodegaId, Long sucursalId,
                                                                     int page, int size) {
        var pagina = pagina(page, size);
        var bodegas = alcanceBodegas.pedida(empresaId, bodegaId, sucursalId);
        var cierre = cierres.porFecha(empresaId, fechaCorte);
        if (cierre.isPresent()) {
            long id = cierre.get();
            var filas = cierres.inventario(id, bodegas, tramo(pagina)).stream()
                    .map(e -> mapper.toFisico(e, "CIERRE", id)).toList();
            return pagina(filas, pagina, cierres.contarInventario(id, bodegas));
        }
        var filas = existencias.corte(empresaId, fechaCorte, bodegas, null, tramo(pagina)).stream()
                .map(e -> mapper.toFisico(e, "KARDEX", null)).toList();
        return pagina(filas, pagina, existencias.contarCorte(empresaId, fechaCorte, bodegas, null));
    }

    public PaginaResponse<ExistenciaCorteResponse> corte(Long empresaId, LocalDate fecha, Long bodegaId,
                                                         Long productoId, Long sucursalId, int page,
                                                         int size, boolean porBodega) {
        var pagina = pagina(page, size);
        var bodegas = alcanceBodegas.pedida(empresaId, bodegaId, sucursalId);
        if (porBodega) {
            var filas = existencias.porBodega(empresaId, fecha, bodegas, productoId, tramo(pagina)).stream()
                    .map(mapper::toCorte).toList();
            return pagina(filas, pagina, existencias.contarPorBodega(empresaId, fecha, bodegas, productoId));
        }
        var filas = existencias.corte(empresaId, fecha, bodegas, productoId, tramo(pagina)).stream()
                .map(mapper::toCorte)
                .toList();
        return pagina(filas, pagina, existencias.contarCorte(empresaId, fecha, bodegas, productoId));
    }

    private static PageRequest pagina(int page, int size) {
        return PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, MAXIMO));
    }

    private static TramoConsulta tramo(PageRequest pagina) {
        return new TramoConsulta(pagina.getPageSize(), pagina.getOffset());
    }

    private static <T> PaginaResponse<T> pagina(List<T> filas, PageRequest pagina, long total) {
        return PaginaResponse.de(new PageImpl<>(filas, pagina, total));
    }
}
