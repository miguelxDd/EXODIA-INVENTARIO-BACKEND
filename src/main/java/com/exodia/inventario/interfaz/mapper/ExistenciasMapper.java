package com.exodia.inventario.interfaz.mapper;

import com.exodia.inventario.domain.servicio.CodigosImpresos;
import com.exodia.inventario.domain.servicio.EvaluadorVencimiento;
import com.exodia.inventario.interfaz.dto.response.ContenedorAlcanceResponse;
import com.exodia.inventario.interfaz.dto.response.ExistenciasAlcanceResponse;
import com.exodia.inventario.interfaz.dto.response.MovimientoAlcanceResponse;
import com.exodia.inventario.interfaz.dto.response.PaginaResponse;
import com.exodia.inventario.repository.projection.ContenedorExistencia;
import com.exodia.inventario.repository.projection.GrupoExistencia;
import com.exodia.inventario.repository.projection.MovimientoExistencia;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

@Component
public class ExistenciasMapper {

    public <T> PaginaResponse<T> pagina(List<T> contenido, int pagina, int tamanio, long total) {
        int paginas = (int) ((total + tamanio - 1) / tamanio);
        return new PaginaResponse<>(contenido, pagina, tamanio, total, paginas, pagina == 0, pagina >= paginas - 1);
    }

    public ContenedorAlcanceResponse contenedor(ContenedorExistencia c, EvaluadorVencimiento vencimiento) {
        BigDecimal disponible = c.vendible() ? c.saldo().subtract(c.reservado()).max(BigDecimal.ZERO) : BigDecimal.ZERO;
        return new ContenedorAlcanceResponse(c.contenedorId(), c.codigoBarras(), c.productoId(), c.unidadId(),
                c.loteId(), c.numeroLote(), c.fechaVencimiento(), vencimiento.evaluar(c.fechaVencimiento()),
                c.estado(), c.saldo(), c.reservado(), disponible, c.bodegaId(), c.ubicacionId(), c.ubicacionCodigo(),
                c.nodoCodigo(), c.sscc(), c.consignanteId());
    }

    public MovimientoAlcanceResponse movimiento(MovimientoExistencia m) {
        return new MovimientoAlcanceResponse(m.operacionId(), m.fecha(), m.tipo(), m.cantidad(), m.contenedorId(),
                m.codigoBarras(), m.productoId(), m.numeroLote(), m.ubicacionId(), m.referenciaTipo(),
                m.referenciaId(), m.referenciaLineaId(), m.creadoPor());
    }

    public ExistenciasAlcanceResponse.Producto producto(GrupoExistencia p, List<GrupoExistencia> lotes,
                                                        EvaluadorVencimiento vencimiento) {
        return new ExistenciasAlcanceResponse.Producto(p.productoId(), p.unidadId(), p.unidad(), p.saldo(),
                p.reservado(), p.noDisponible(), p.disponible(), p.enTransito(), p.contenedores(), p.vencimiento(),
                vencimiento.evaluar(p.vencimiento()), lotes.stream().map(l -> lote(l, vencimiento)).toList(), p.consignado());
    }

    private ExistenciasAlcanceResponse.Lote lote(GrupoExistencia l, EvaluadorVencimiento vencimiento) {
        return new ExistenciasAlcanceResponse.Lote(l.loteId(), l.numeroLote(), CodigosImpresos.lote(l.loteId()),
                l.vencimiento(), vencimiento.evaluar(l.vencimiento()), l.saldo(), l.reservado(), l.noDisponible(),
                l.disponible(), l.enTransito(), l.contenedores(), l.consignado());
    }
}
