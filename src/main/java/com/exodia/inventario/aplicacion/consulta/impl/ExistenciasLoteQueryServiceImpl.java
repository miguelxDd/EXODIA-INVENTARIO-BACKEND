package com.exodia.inventario.aplicacion.consulta.impl;

import com.exodia.inventario.aplicacion.comando.costeo.RelojInventario;
import com.exodia.inventario.aplicacion.consulta.ExistenciasAlcanceQueryService.Pagina;
import com.exodia.inventario.aplicacion.consulta.ExistenciasLoteQueryService;
import com.exodia.inventario.aplicacion.consulta.alcance.RutasDeUbicacion;
import com.exodia.inventario.domain.modelo.catalogo.Unidad;
import com.exodia.inventario.exception.EntidadNoEncontradaException;
import com.exodia.inventario.infraestructura.integracion.ProductoAdapter;
import com.exodia.inventario.interfaz.dto.response.ExistenciasAlcanceResponse;
import com.exodia.inventario.interfaz.dto.response.ExistenciasPorLoteResponse;
import com.exodia.inventario.interfaz.dto.response.LoteContenedorResponse;
import com.exodia.inventario.interfaz.dto.response.PaginaResponse;
import com.exodia.inventario.interfaz.mapper.ExistenciasLoteMapper;
import com.exodia.inventario.interfaz.mapper.ExistenciasMapper;
import com.exodia.inventario.repository.catalogo.UnidadRepository;
import com.exodia.inventario.repository.contenedor.LoteRepository;
import com.exodia.inventario.repository.existencias.ExistenciasLoteRepository;
import com.exodia.inventario.repository.existencias.ExistenciasRepository;
import com.exodia.inventario.repository.existencias.FiltroExistencias;
import com.exodia.inventario.repository.projection.ContenedorExistencia;
import com.exodia.inventario.repository.projection.ExistenciaLote;
import com.exodia.inventario.repository.projection.FiltroPorLote;
import com.exodia.inventario.repository.projection.TotalExistenciaLote;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class ExistenciasLoteQueryServiceImpl implements ExistenciasLoteQueryService {

    private final com.exodia.inventario.aplicacion.acceso.AlcanceBodegas alcanceBodegas;
    private final ExistenciasLoteRepository porLote;
    private final ExistenciasRepository existencias;
    private final LoteRepository lotes;
    private final UnidadRepository unidades;
    private final RutasDeUbicacion rutas;
    private final ProductoAdapter productos;
    private final ExistenciasLoteMapper mapper;
    private final ExistenciasMapper paginas;
    private final RelojInventario reloj;

    @Override
    public ExistenciasPorLoteResponse porLote(Long empresaId, FiltroPorLote filtro, Pagina pagina) {
        var hoy = reloj.hoy();
        var visibles = alcanceBodegas.visibles(empresaId);
        List<TotalExistenciaLote> totales = porLote.totales(empresaId, filtro, visibles, hoy);
        List<ExistenciaLote> filas = porLote.buscar(empresaId, filtro, visibles, hoy, pagina.tamanio(),
                pagina.salto());
        var fichas = filas.isEmpty() ? Map.<Long, ProductoAdapter.Ficha>of() : productos.describir(empresaId,
                filas.stream().map(ExistenciaLote::productoId).collect(Collectors.toSet()));
        return new ExistenciasPorLoteResponse(
                paginas.pagina(filas.stream()
                                .map(f -> mapper.fila(f, fichas.get(f.productoId()), hoy, filtro.diasAviso()))
                                .toList(),
                        pagina.numero(), pagina.tamanio(),
                        totales.stream().mapToLong(TotalExistenciaLote::filas).sum()),
                totales.stream().map(mapper::total).toList());
    }

    @Override
    public PaginaResponse<LoteContenedorResponse> contenedores(Long empresaId, Long loteId, Long bodegaId,
                                                               boolean incluirAgotados, Pagina pagina) {
        lotes.findByIdAndEmpresaId(loteId, empresaId)
                .orElseThrow(() -> new EntidadNoEncontradaException("Lote", loteId));
        // bodegaId es un Long ya validado por Spring, nunca texto del usuario.
        String condicion = "c.lote_id = :alcanceId" + (bodegaId == null ? "" : " AND c.bodega_id = " + bodegaId);
        var filtro = new FiltroExistencias(loteId, condicion, "false", null)
                .acotado(alcanceBodegas.visibles(empresaId));
        var filas = existencias.contenedores(empresaId, filtro, incluirAgotados, pagina.tamanio(), pagina.salto());
        var rutasPorUbicacion = rutas.de(filas.stream().map(ContenedorExistencia::ubicacionId).distinct().toList());
        var nombres = unidades.findAllById(filas.stream().map(ContenedorExistencia::unidadId).distinct().toList())
                .stream().collect(Collectors.toMap(Unidad::getId, Unidad::getNombre));
        return paginas.pagina(filas.stream().map(c -> new LoteContenedorResponse(c.contenedorId(), c.codigoBarras(),
                        c.bodegaId(), c.unidadId(), nombres.get(c.unidadId()), c.estado(), c.saldo(), c.reservado(),
                        c.vendible() ? c.saldo().subtract(c.reservado()).max(BigDecimal.ZERO) : BigDecimal.ZERO,
                        rutasPorUbicacion.get(c.ubicacionId()).stream()
                                .map(t -> new ExistenciasAlcanceResponse.Tramo(t.tipo(), t.id(), t.codigo(), t.nombre()))
                                .toList(), c.sscc())).toList(),
                pagina.numero(), pagina.tamanio(), filas.isEmpty() ? 0 : filas.getFirst().filas());
    }
}
