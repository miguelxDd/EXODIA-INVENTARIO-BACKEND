package com.exodia.inventario.aplicacion.consulta.impl;

import com.exodia.sesion.FechaNegocio;
import com.exodia.inventario.aplicacion.comando.ConfiguracionEmpresaService;
import com.exodia.inventario.aplicacion.consulta.ExistenciasAlcanceQueryService.Pagina;
import com.exodia.inventario.aplicacion.consulta.TrazabilidadLoteQueryService;
import com.exodia.inventario.domain.modelo.contenedor.Lote;
import com.exodia.inventario.domain.servicio.CodigosImpresos;
import com.exodia.inventario.domain.servicio.EvaluadorVencimiento;
import com.exodia.inventario.exception.EntidadNoEncontradaException;
import com.exodia.inventario.interfaz.dto.response.TrazabilidadLoteResponse;
import com.exodia.inventario.interfaz.mapper.ExistenciasMapper;
import com.exodia.inventario.repository.contenedor.LoteRepository;
import com.exodia.inventario.repository.existencias.ExistenciasRepository;
import com.exodia.inventario.repository.existencias.FiltroExistencias;
import com.exodia.inventario.repository.existencias.TrazabilidadRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;


@Service
@RequiredArgsConstructor
public class TrazabilidadLoteQueryServiceImpl implements TrazabilidadLoteQueryService {

    private static final int MAX_CONTENEDORES = 500;

    private final com.exodia.inventario.aplicacion.acceso.AlcanceBodegas alcanceBodegas;
    private final LoteRepository lotes;
    private final ExistenciasRepository existencias;
    private final TrazabilidadRepository trazabilidad;
    private final ExistenciasMapper mapper;
    private final ConfiguracionEmpresaService configuracion;

    @Override
    @Transactional(isolation = Isolation.REPEATABLE_READ)
    public TrazabilidadLoteResponse consultar(Long empresaId, Long loteId, Pagina paginaMovimientos) {
        var ajustes = configuracion.obtenerEntidadOCrear(empresaId);
        var vencimiento = new EvaluadorVencimiento(FechaNegocio.hoy(), ajustes.getDiasAlertaCritica(),
                ajustes.getDiasAlertaVencimiento());
        Lote lote = lotes.findByIdAndEmpresaId(loteId, empresaId)
                .orElseThrow(() -> new EntidadNoEncontradaException("Lote", loteId));
        var visibles = alcanceBodegas.visibles(empresaId);
        var filtro = new FiltroExistencias(loteId, "c.lote_id = :alcanceId", "c.lote_id = :alcanceId",
                "c.lote_id = :alcanceId").acotado(visibles);
        var totales = existencias.totales(empresaId, filtro, vencimiento.diasCritico(), vencimiento.diasAlerta());
        var flujo = trazabilidad.entradasSalidas(empresaId, loteId, visibles);
        var movimientos = existencias.movimientos(empresaId, filtro, true, paginaMovimientos.tamanio(),
                paginaMovimientos.salto());

        return new TrazabilidadLoteResponse(
                new TrazabilidadLoteResponse.Lote(lote.getId(), lote.getProductoId(), lote.getNumeroLote(),
                        CodigosImpresos.lote(lote.getId()), lote.getEstado().name(), lote.getFechaProduccion(),
                        lote.getFechaVencimiento(), vencimiento.evaluar(lote.getFechaVencimiento()),
                        lote.getProveedorId(), lote.getNotas()),
                new TrazabilidadLoteResponse.Resumen(flujo.entradas(), flujo.salidas(), totales.saldo(),
                        totales.reservado(), totales.disponible(), totales.enTransito()),
                trazabilidad.origen(empresaId, loteId, visibles),
                existencias.contenedores(empresaId, filtro, false, MAX_CONTENEDORES, 0).stream()
                        .map(c -> mapper.contenedor(c, vencimiento)).toList(),
                mapper.pagina(movimientos.stream().map(mapper::movimiento).toList(), paginaMovimientos.numero(),
                        paginaMovimientos.tamanio(), movimientos.isEmpty() ? 0 : movimientos.getFirst().filas()),
                trazabilidad.ventas(empresaId, loteId, visibles));
    }
}
