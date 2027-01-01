package com.exodia.inventario.aplicacion.consulta.impl;

import com.exodia.sesion.FechaNegocio;
import com.exodia.inventario.aplicacion.comando.ConfiguracionEmpresaService;
import com.exodia.inventario.aplicacion.consulta.ExistenciasAlcanceQueryService;
import com.exodia.inventario.aplicacion.consulta.alcance.Alcance;
import com.exodia.inventario.aplicacion.consulta.alcance.SelectorAlcance;
import com.exodia.inventario.domain.enums.SemaforoVencimiento;
import com.exodia.inventario.domain.enums.TipoAlcance;
import com.exodia.inventario.domain.servicio.EvaluadorVencimiento;
import com.exodia.inventario.interfaz.dto.response.ExistenciasAlcanceResponse;
import com.exodia.inventario.interfaz.mapper.ExistenciasMapper;
import com.exodia.inventario.repository.existencias.ExistenciasRepository;
import com.exodia.inventario.repository.projection.ContenedorExistencia;
import com.exodia.inventario.repository.projection.GrupoExistencia;
import com.exodia.inventario.repository.projection.TotalExistencias;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class ExistenciasAlcanceQueryServiceImpl implements ExistenciasAlcanceQueryService {

    private static final int ULTIMOS_MOVIMIENTOS = 20;

    private final SelectorAlcance selector;
    private final ExistenciasRepository existencias;
    private final ExistenciasMapper mapper;
    private final ConfiguracionEmpresaService configuracion;

    // Una sola foto de la base para que totales, productos y contenedores cuadren entre sí.
    @Override
    @Transactional(isolation = Isolation.REPEATABLE_READ)
    public ExistenciasAlcanceResponse consultar(Long empresaId, String codigo, TipoAlcance tipo, Long id,
                                                Pagina paginaContenedores, Pagina paginaProductos) {
        var ajustes = configuracion.obtenerEntidadOCrear(empresaId);
        var vencimiento = new EvaluadorVencimiento(FechaNegocio.hoy(), ajustes.getDiasAlertaCritica(),
                ajustes.getDiasAlertaVencimiento());
        Alcance alcance = selector.resolver(empresaId, codigo, tipo, id);
        var filtro = alcance.filtro();

        TotalExistencias totales = existencias.totales(empresaId, filtro, vencimiento.diasCritico(),
                vencimiento.diasAlerta());
        List<GrupoExistencia> productos = existencias.productos(empresaId, filtro, paginaProductos.tamanio(),
                paginaProductos.salto());
        var lotes = existencias.lotes(empresaId, filtro,
                productos.stream().map(GrupoExistencia::productoId).distinct().toList());
        List<ContenedorExistencia> contenedores = existencias.contenedores(empresaId, filtro,
                alcance.tipo() == TipoAlcance.CONTENEDOR, paginaContenedores.tamanio(), paginaContenedores.salto());

        return new ExistenciasAlcanceResponse(
                new ExistenciasAlcanceResponse.Alcance(alcance.tipo(), alcance.id(), alcance.codigo(),
                        alcance.codigoBarras(), alcance.nombre(), alcance.bodegaId(), alcance.productoId(),
                        alcance.ruta().stream()
                                .map(t -> new ExistenciasAlcanceResponse.Tramo(t.tipo(), t.id(), t.codigo(), t.nombre()))
                                .toList()),
                new ExistenciasAlcanceResponse.Semaforo(vencimiento.diasCritico(), vencimiento.diasAlerta()),
                totales(totales),
                mapper.pagina(productos.stream()
                                .map(p -> mapper.producto(p, lotes.stream()
                                        .filter(l -> l.productoId() == p.productoId() && l.unidadId() == p.unidadId()
                                                && l.numeroLote() != null)
                                        .toList(), vencimiento))
                                .toList(),
                        paginaProductos.numero(), paginaProductos.tamanio(),
                        productos.isEmpty() ? totales.productos() : productos.getFirst().filas()),
                mapper.pagina(contenedores.stream().map(c -> mapper.contenedor(c, vencimiento)).toList(),
                        paginaContenedores.numero(), paginaContenedores.tamanio(),
                        contenedores.isEmpty() ? totales.contenedores() : contenedores.getFirst().filas()),
                alcance.hijos().apply(existencias.saldosPorUbicacion(empresaId, filtro)).stream()
                        .map(h -> new ExistenciasAlcanceResponse.Hijo(h.tipo(), h.id(), h.codigo(), h.codigoBarras(),
                                h.nombre(), h.contenedores(), h.productos(), h.saldo()))
                        .toList(),
                existencias.movimientos(empresaId, filtro, false, ULTIMOS_MOVIMIENTOS, 0).stream()
                        .map(mapper::movimiento).toList());
    }

    private ExistenciasAlcanceResponse.Totales totales(TotalExistencias t) {
        Map<SemaforoVencimiento, Long> vencimientos = new LinkedHashMap<>();
        vencimientos.put(SemaforoVencimiento.VENCIDO, t.vencidos());
        vencimientos.put(SemaforoVencimiento.CRITICO, t.criticos());
        vencimientos.put(SemaforoVencimiento.PROXIMO, t.proximos());
        vencimientos.put(SemaforoVencimiento.VIGENTE, t.vigentes());
        vencimientos.put(SemaforoVencimiento.SIN_VENCIMIENTO, t.sinVencimiento());
        return new ExistenciasAlcanceResponse.Totales(t.productos(), t.lotes(), t.contenedores(), t.saldo(),
                t.reservado(), t.noDisponible(), t.disponible(), t.enTransito(), vencimientos,
                t.consignado());
    }
}
