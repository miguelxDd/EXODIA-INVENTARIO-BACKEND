package com.exodia.inventario.aplicacion.comando.impl;

import com.exodia.inventario.aplicacion.comando.ApartadoMermaService;
import com.exodia.inventario.aplicacion.comando.OperacionService;
import com.exodia.inventario.aplicacion.comando.almacen.CatalogoTiposAlmacen;
import com.exodia.inventario.aplicacion.comando.almacen.UbicacionesDeBodega;
import com.exodia.inventario.aplicacion.comando.ingreso.GuardiaIngreso;
import com.exodia.inventario.aplicacion.comando.ingreso.Ingreso;
import com.exodia.inventario.aplicacion.comando.merma.ApartadosPendientes;
import com.exodia.inventario.aplicacion.comando.merma.DivisorContenedor;
import com.exodia.inventario.aplicacion.comando.merma.LimitesMerma;
import com.exodia.inventario.aplicacion.comando.merma.LocalizadorContenedor;
import com.exodia.inventario.aplicacion.consulta.StockQueryService;
import com.exodia.inventario.domain.enums.TipoOperacionCodigo;
import com.exodia.inventario.domain.enums.TipoReferencia;
import com.exodia.inventario.domain.enums.TipoZona;
import com.exodia.inventario.domain.enums.UbicacionPorDefecto;
import com.exodia.inventario.domain.modelo.catalogo.Ubicacion;
import com.exodia.inventario.domain.modelo.contenedor.Contenedor;
import com.exodia.inventario.domain.modelo.extension.ApartadoMerma;
import com.exodia.inventario.domain.modelo.contenedor.Operacion;
import com.exodia.inventario.domain.politica.PoliticaDeduccionStock;
import com.exodia.inventario.exception.EntidadNoEncontradaException;
import com.exodia.inventario.exception.OperacionInvalidaException;
import com.exodia.inventario.exception.StockInsuficienteException;
import com.exodia.inventario.interfaz.dto.request.ApartarMermaRequest;
import com.exodia.inventario.interfaz.dto.response.ApartadoMermaResponse;
import com.exodia.inventario.interfaz.dto.response.EvaluacionMermaResponse;
import com.exodia.inventario.interfaz.mapper.ApartadoMermaMapper;
import com.exodia.inventario.repository.catalogo.UbicacionRepository;
import com.exodia.inventario.repository.contenedor.ContenedorRepository;
import com.exodia.inventario.repository.extension.ApartadoMermaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ApartadoMermaServiceImpl implements ApartadoMermaService {

    private final com.exodia.inventario.aplicacion.acceso.AlcanceBodegas alcanceBodegas;
    private final ApartadoMermaRepository apartados;
    private final UbicacionRepository ubicaciones;
    private final ContenedorRepository contenedores;
    private final LocalizadorContenedor localizador;
    private final DivisorContenedor divisor;
    private final LimitesMerma limites;
    private final ApartadosPendientes pendientes;
    private final UbicacionesDeBodega ubicacionesDeBodega;
    private final CatalogoTiposAlmacen catalogo;
    private final GuardiaIngreso guardia;
    private final StockQueryService stockQueryService;
    private final PoliticaDeduccionStock politicaDeduccion;
    private final OperacionService operacionService;
    private final ApartadoMermaMapper mapper;

    @Override
    @Transactional
    public ApartadoMermaResponse apartar(Long empresaId, ApartarMermaRequest request) {
        Contenedor origen = localizador.bloqueado(empresaId, request.contenedorId(), request.codigoBarras());
        BigDecimal disponible = stockQueryService.obtenerStockDisponible(origen.getId())
                .subtract(pendientes.de(origen.getId()));
        if (!politicaDeduccion.evaluar(origen.getEstado().getCodigo(), disponible, request.cantidad()).valido()) {
            throw new StockInsuficienteException(origen.getId(), request.cantidad(), disponible);
        }
        limites.validar(empresaId, origen.getProductoId(), origen.getBodega().getId(), request.cantidad(), disponible);

        Ubicacion destino = destino(origen, request.ubicacionId());
        String motivo = request.comentarios() != null && !request.comentarios().isBlank()
                ? request.comentarios() : "Merma por " + request.motivoCodigo().getNombre().toLowerCase();
        String descripcion = "Apartado de merma (" + request.motivoCodigo().getNombre() + "): " + motivo;

        ApartadoMerma apartado = ApartadoMerma.builder()
                .empresa(origen.getEmpresa())
                .contenedorOrigen(origen)
                .cantidad(request.cantidad())
                .motivoCodigo(request.motivoCodigo())
                .comentarios(request.comentarios())
                .build();
        BigDecimal total = stockQueryService.obtenerStockContenedor(origen.getId());
        boolean completo = total.compareTo(request.cantidad()) == 0;

        if (completo && origen.getUbicacion().getId().equals(destino.getId())) {
            apartado.setContenedor(origen);
        } else {
            guardia.exigir(new Ingreso(origen, origen.getUbicacion(), destino, motivo));
            Operacion salida = mover(origen, TipoOperacionCodigo.SALIDA_MOVIMIENTO, request.cantidad(), descripcion);
            Contenedor apartadoEn = origen;
            if (completo) {
                origen.setUbicacion(destino);
                contenedores.save(origen);
            } else {
                apartadoEn = divisor.crearParte(origen, destino);
            }
            mover(apartadoEn, TipoOperacionCodigo.ENTRADA_MOVIMIENTO, request.cantidad(), descripcion);
            apartado.setContenedor(apartadoEn);
            apartado.setOperacionSalida(salida);
        }
        return mapper.toResponse(apartados.save(apartado));
    }

    @Override
    @Transactional(readOnly = true)
    public List<ApartadoMermaResponse> pendientes(Long empresaId, Long bodegaId) {
        var visibles = alcanceBodegas.visibles(empresaId);
        return apartados.pendientes(empresaId, bodegaId, TipoZona.MERMA).stream()
                .filter(a -> visibles.isEmpty() || visibles.contains(a.getContenedor().getBodega().getId()))
                .map(mapper::toResponse).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public EvaluacionMermaResponse evaluar(Long empresaId, Long contenedorId, String codigoBarras) {
        Long id = localizador.id(empresaId, contenedorId, codigoBarras);
        Contenedor c = contenedores.findById(id)
                .filter(x -> x.getEmpresa().getId().equals(empresaId))
                .orElseThrow(() -> new EntidadNoEncontradaException("Contenedor", id));
        BigDecimal disponible = stockQueryService.obtenerStockDisponible(id);
        var limite = limites.calcular(empresaId, c.getProductoId(), c.getBodega().getId(), disponible);
        Ubicacion merma = ubicacionesDeBodega.elegir(c.getBodega().getId(), UbicacionPorDefecto.MERMA).efectiva();
        return new EvaluacionMermaResponse(c.getId(), c.getCodigoBarras(), c.getProductoId(), c.getUnidad().getId(),
                c.getBodega().getId(), c.getUbicacion().getId(), c.getUbicacion().getCodigo(), c.getNumeroLote(),
                disponible, limite.config() == null ? null : limite.config().getId(), limite.porcentaje(),
                limite.maximo(), limite.ultimaEnVentana(), catalogo.mermaExigeApartar(empresaId), pendientes.de(id),
                merma == null ? null : merma.getId(), merma == null ? null : merma.getCodigo());
    }

    private Ubicacion destino(Contenedor origen, Long ubicacionId) {
        Long bodegaId = origen.getBodega().getId();
        if (ubicacionId == null) {
            Ubicacion merma = ubicacionesDeBodega.elegir(bodegaId, UbicacionPorDefecto.MERMA).efectiva();
            if (merma == null) {
                throw new OperacionInvalidaException("La bodega no tiene ubicación en zona de merma: créala");
            }
            return merma;
        }
        Ubicacion elegida = ubicaciones.findById(ubicacionId)
                .filter(u -> u.getBodega().getId().equals(bodegaId))
                .orElseThrow(() -> new EntidadNoEncontradaException("Ubicación", ubicacionId));
        if (!Boolean.TRUE.equals(elegida.getActivo()) || elegida.getTipoZona() != TipoZona.MERMA) {
            throw new OperacionInvalidaException("La ubicación " + elegida.getCodigo() + " no es de zona de merma");
        }
        return elegida;
    }

    private Operacion mover(Contenedor contenedor, TipoOperacionCodigo tipo, BigDecimal cantidad, String descripcion) {
        return operacionService.crearOperacion(contenedor, tipo, cantidad, descripcion,
                TipoReferencia.MOVIMIENTO, contenedor.getId(), null);
    }
}
