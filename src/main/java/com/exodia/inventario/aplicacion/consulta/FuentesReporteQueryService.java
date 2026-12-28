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

    private final ExistenciasFechaRepository existencias;
    private final CierreRepository cierres;
    private final RegistroControlMapper mapper;

    public PaginaResponse<RegistroControlResponse> registroControl(Long empresaId, LocalDate desde, LocalDate hasta,
                                                                   Long productoId, Long bodegaId,
                                                                   int page, int size) {
        if (hasta.isBefore(desde) || !hasta.isBefore(desde.plusYears(1))) {
            throw new OperacionInvalidaException("El rango debe ir de desde a hasta y no pasar de un ejercicio");
        }
        var pagina = pagina(page, size);
        var filas = existencias.registro(empresaId, desde, hasta, productoId, bodegaId, tramo(pagina));
        return pagina(filas.stream().map(mapper::toResponse).toList(), pagina,
                existencias.contarRegistro(empresaId, desde, hasta, productoId, bodegaId));
    }

    public PaginaResponse<InventarioFisicoResponse> inventarioFisico(Long empresaId, LocalDate fechaCorte,
                                                                     Long bodegaId, int page, int size) {
        var pagina = pagina(page, size);
        var cierre = cierres.porFecha(empresaId, fechaCorte);
        if (cierre.isPresent()) {
            long id = cierre.get();
            var filas = cierres.inventario(id, bodegaId, tramo(pagina)).stream()
                    .map(e -> mapper.toFisico(e, "CIERRE", id)).toList();
            return pagina(filas, pagina, cierres.contarInventario(id, bodegaId));
        }
        var filas = existencias.corte(empresaId, fechaCorte, bodegaId, null, tramo(pagina)).stream()
                .map(e -> mapper.toFisico(e, "KARDEX", null)).toList();
        return pagina(filas, pagina, existencias.contarCorte(empresaId, fechaCorte, bodegaId, null));
    }

    public PaginaResponse<ExistenciaCorteResponse> corte(Long empresaId, LocalDate fecha, Long bodegaId,
                                                         Long productoId, int page, int size,
                                                         boolean porBodega) {
        var pagina = pagina(page, size);
        if (porBodega) {
            var filas = existencias.porBodega(empresaId, fecha, bodegaId, productoId, tramo(pagina)).stream()
                    .map(mapper::toCorte).toList();
            return pagina(filas, pagina, existencias.contarPorBodega(empresaId, fecha, bodegaId, productoId));
        }
        var filas = existencias.corte(empresaId, fecha, bodegaId, productoId, tramo(pagina)).stream()
                .map(mapper::toCorte)
                .toList();
        return pagina(filas, pagina, existencias.contarCorte(empresaId, fecha, bodegaId, productoId));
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
