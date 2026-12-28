package com.exodia.inventario.aplicacion.comando.impl;

import com.exodia.inventario.aplicacion.comando.HistorialEtiquetas;
import com.exodia.inventario.domain.enums.TipoEtiquetado;
import com.exodia.inventario.domain.enums.MotivoReemplazo;
import com.exodia.inventario.aplicacion.comando.VaciadoUbicacion;
import com.exodia.inventario.domain.modelo.estructura.NodoEstructura;
import com.exodia.inventario.domain.servicio.SugerenciaUbicacion;
import com.exodia.inventario.domain.servicio.CodigosImpresos;
import com.exodia.inventario.domain.servicio.RutaEstructura;
import com.exodia.inventario.exception.OperacionInvalidaException;
import com.exodia.inventario.interfaz.dto.response.VistaPreviaUbicacionResponse;
import com.exodia.inventario.aplicacion.comando.UbicacionNodoAsignador;
import com.exodia.inventario.aplicacion.comando.UbicacionService;
import com.exodia.inventario.aplicacion.comando.VerificadorCodigoLibre;
import com.exodia.inventario.domain.enums.TipoUbicacion;
import com.exodia.inventario.domain.enums.TipoZona;
import com.exodia.inventario.domain.modelo.catalogo.Bodega;
import com.exodia.inventario.domain.modelo.catalogo.Ubicacion;
import com.exodia.inventario.exception.EntidadNoEncontradaException;
import com.exodia.inventario.interfaz.dto.request.ActualizarUbicacionRequest;
import com.exodia.inventario.interfaz.dto.request.CrearUbicacionRequest;
import com.exodia.inventario.interfaz.dto.response.UbicacionResponse;
import com.exodia.inventario.interfaz.mapper.UbicacionMapper;
import com.exodia.inventario.repository.catalogo.BodegaRepository;
import com.exodia.inventario.repository.catalogo.UbicacionRepository;
import com.exodia.inventario.aplicacion.comando.uso.VerificadorUso;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class UbicacionServiceImpl implements UbicacionService {

    private final UbicacionRepository ubicacionRepository;
    private final BodegaRepository bodegaRepository;
    private final UbicacionMapper ubicacionMapper;
    private final UbicacionNodoAsignador asignador;
    private final VerificadorCodigoLibre verificador;
    private final VerificadorUso<Ubicacion> usoUbicacion;
    private final com.exodia.inventario.aplicacion.comando.almacen.CambioDeZona cambioDeZona;
    private final VaciadoUbicacion vaciado;
    private final HistorialEtiquetas historial;
    private final com.exodia.inventario.aplicacion.comando.almacen.CatalogoTiposAlmacen catalogo;

    @Override
    @Transactional
    public UbicacionResponse crear(Long empresaId, CrearUbicacionRequest request) {
        Bodega bodega = bodegaActiva(empresaId, request.bodegaId());
        Ubicacion ubicacion = armar(empresaId, bodega, request);

        verificador.exigirQueNoSeaDeNodo(empresaId, ubicacion.getCodigo());
        verificador.exigirQueNoSeaDeNodo(empresaId, ubicacion.getCodigoBarras());
        verificador.exigirNoReemplazado(empresaId, ubicacion.getCodigoBarras());
        if (ubicacion.getNodo() == null && asignador.tieneRutaEnTexto(ubicacion)) {
            asignador.resolverRuta(bodega, ubicacion, Boolean.TRUE.equals(request.crearNodos()))
                    .ifPresent(ubicacion::setNodo);
        }

        ubicacion = ubicacionRepository.save(ubicacion);
        log.info("Ubicacion {} creada en bodega {}", ubicacion.getCodigo(), request.bodegaId());
        return ubicacionMapper.toResponse(ubicacion);
    }

    @Override
    @Transactional(readOnly = true)
    public VistaPreviaUbicacionResponse vistaPrevia(Long empresaId, CrearUbicacionRequest request) {
        Bodega bodega = bodegaActiva(empresaId, request.bodegaId());
        Ubicacion ubicacion = armar(empresaId, bodega, request);
        boolean sinNodo = ubicacion.getNodo() == null;
        NodoEstructura nodo = sinNodo ? asignador.nodoExistente(bodega, ubicacion).orElse(null) : ubicacion.getNodo();
        return new VistaPreviaUbicacionResponse(ubicacion.getCodigo(), ubicacion.getNombre(),
                ubicacion.getCodigoBarras(),
                ubicacionRepository.existsByBodegaIdAndCodigo(bodega.getId(), ubicacion.getCodigo()),
                nodo == null ? null : nodo.getId(), nodo == null ? null : RutaEstructura.legible(nodo),
                sinNodo ? asignador.nodosPorCrear(bodega, ubicacion) : List.of());
    }

    private Bodega bodegaActiva(Long empresaId, Long bodegaId) {
        return bodegaRepository.findById(bodegaId)
                .filter(b -> b.getEmpresa().getId().equals(empresaId))
                .filter(b -> Boolean.TRUE.equals(b.getActivo()))
                .orElseThrow(() -> new EntidadNoEncontradaException("Bodega", bodegaId));
    }

    private Ubicacion armar(Long empresaId, Bodega bodega, CrearUbicacionRequest request) {
        TipoUbicacion tipo = request.tipoUbicacion() != null
                ? TipoUbicacion.valueOf(request.tipoUbicacion())
                : TipoUbicacion.GENERAL;

        TipoZona tipoZona = request.tipoZona() != null
                ? TipoZona.valueOf(request.tipoZona())
                : null;

        catalogo.exigirDisponible(empresaId, tipo);
        catalogo.exigirDisponible(empresaId, tipoZona);

        NodoEstructura nodo = request.nodoId() == null ? null
                : asignador.nodoDeBodega(empresaId, bodega, request.nodoId());
        String codigo = SugerenciaUbicacion.codigo(request.codigo(), nodo, request.posicion());
        String nombre = request.nombre() != null && !request.nombre().isBlank() ? request.nombre().strip() : codigo;
        String barras = request.codigoBarras();
        if ((request.codigo() == null || request.codigo().isBlank()) && (barras == null || barras.isBlank())) {
            barras = CodigosImpresos.enBodega(bodega.getCodigo(), codigo);
        }

        Ubicacion ubicacion = Ubicacion.builder()
                .bodega(bodega)
                .codigo(codigo)
                .nombre(nombre)
                .codigoBarras(barras)
                .tipoUbicacion(tipo)
                .zona(request.zona())
                .subzona(request.subzona())
                .pasillo(request.pasillo())
                .estante(request.estante())
                .nivel(request.nivel())
                .posicion(request.posicion())
                .tipoZona(tipoZona)
                .ambiente(request.ambiente())
                .anchoCm(request.anchoCm())
                .altoCm(request.altoCm())
                .profundidadCm(request.profundidadCm())
                .volumenMaximoM3(request.volumenMaximoM3())
                .pesoMaximoKg(request.pesoMaximoKg())
                .permitePicking(request.permitePicking() != null ? request.permitePicking() : true)
                .permiteReserva(request.permiteReserva() != null ? request.permiteReserva() : true)
                .permiteCuarentena(request.permiteCuarentena() != null ? request.permiteCuarentena() : false)
                .maximoContenedores(request.maximoContenedores())
                .build();
        if (nodo != null) {
            asignador.asignar(ubicacion, nodo);
        }
        return ubicacion;
    }

    @Override
    @Transactional(readOnly = true)
    public UbicacionResponse obtenerPorId(Long empresaId, Long ubicacionId) {
        return ubicacionMapper.toResponse(deLaEmpresa(empresaId, ubicacionId));
    }

    @Override
    @Transactional(readOnly = true)
    public List<UbicacionResponse> listarPorBodega(Long empresaId, Long bodegaId, boolean incluirInactivas) {
        bodegaRepository.findById(bodegaId)
                .filter(b -> b.getEmpresa().getId().equals(empresaId))
                .orElseThrow(() -> new EntidadNoEncontradaException("Bodega", bodegaId));

        List<Ubicacion> ubicaciones = incluirInactivas ? ubicacionRepository.findByBodegaId(bodegaId)
                : ubicacionRepository.findByBodegaIdAndActivoTrue(bodegaId);
        return ubicacionMapper.toResponseList(ubicaciones);
    }

    @Override
    @Transactional
    public UbicacionResponse actualizar(Long empresaId, Long ubicacionId, ActualizarUbicacionRequest request) {
        Ubicacion ubicacion = buscarUbicacion(empresaId, ubicacionId);
        exigirSinContradiccion(request);
        String rutaAnterior = ruta(ubicacion);
        String barrasAnteriores = ubicacion.getCodigoBarras();
        if (request.codigoBarras() != null && !request.codigoBarras().equals(barrasAnteriores)) {
            verificador.exigirNoReemplazado(empresaId, request.codigoBarras());
        }

        if (request.nombre() != null) ubicacion.setNombre(request.nombre());
        if (request.codigoBarras() != null) ubicacion.setCodigoBarras(request.codigoBarras());
        if (request.tipoUbicacion() != null) {
            TipoUbicacion tipo = TipoUbicacion.valueOf(request.tipoUbicacion());
            if (tipo != ubicacion.getTipoUbicacion()) catalogo.exigirDisponible(empresaId, tipo);
            ubicacion.setTipoUbicacion(tipo);
        }
        if (request.zona() != null) ubicacion.setZona(request.zona());
        if (request.subzona() != null) ubicacion.setSubzona(request.subzona());
        if (request.pasillo() != null) ubicacion.setPasillo(request.pasillo());
        if (request.estante() != null) ubicacion.setEstante(request.estante());
        if (request.nivel() != null) ubicacion.setNivel(request.nivel());
        if (request.posicion() != null) ubicacion.setPosicion(request.posicion());
        if (request.tipoZona() != null) {
            TipoZona zona = TipoZona.valueOf(request.tipoZona());
            if (zona != ubicacion.getTipoZona()) {
                catalogo.exigirDisponible(empresaId, zona);
                cambioDeZona.exigirPosible(ubicacion, zona);
            }
            ubicacion.setTipoZona(zona);
        }
        if (request.ambiente() != null) ubicacion.setAmbiente(request.ambiente());
        if (request.anchoCm() != null) ubicacion.setAnchoCm(request.anchoCm());
        if (request.altoCm() != null) ubicacion.setAltoCm(request.altoCm());
        if (request.profundidadCm() != null) ubicacion.setProfundidadCm(request.profundidadCm());
        if (request.volumenMaximoM3() != null) ubicacion.setVolumenMaximoM3(request.volumenMaximoM3());
        if (request.pesoMaximoKg() != null) ubicacion.setPesoMaximoKg(request.pesoMaximoKg());
        if (request.permitePicking() != null) ubicacion.setPermitePicking(request.permitePicking());
        if (request.permiteReserva() != null) {
            if (!request.permiteReserva()) cambioDeZona.exigirSinReservas(ubicacion);
            ubicacion.setPermiteReserva(request.permiteReserva());
        }
        if (request.maximoContenedores() != null) ubicacion.setMaximoContenedores(request.maximoContenedores());
        if (request.permiteCuarentena() != null) ubicacion.setPermiteCuarentena(request.permiteCuarentena());

        verificador.exigirQueNoSeaDeNodo(empresaId, request.codigoBarras());
        if (request.nodoId() != null) {
            asignador.asignar(ubicacion, asignador.nodoDeBodega(empresaId, ubicacion.getBodega(), request.nodoId()));
        } else if (!rutaAnterior.equals(ruta(ubicacion))) {
            asignador.resolverRuta(ubicacion.getBodega(), ubicacion, Boolean.TRUE.equals(request.crearNodos()))
                    .ifPresent(ubicacion::setNodo);
        }
        vaciado.vaciar(ubicacion, request.limpiar());
        if (barrasAnteriores != null && !barrasAnteriores.equals(ubicacion.getCodigoBarras())) {
            historial.registrar(empresaId, TipoEtiquetado.UBICACION, ubicacionId, barrasAnteriores,
                    ubicacion.getCodigoBarras(), MotivoReemplazo.RECODIFICACION, null);
        }

        ubicacion = ubicacionRepository.save(ubicacion);
        log.info("Ubicacion {} actualizada", ubicacionId);
        return ubicacionMapper.toResponse(ubicacion);
    }

    @Override
    @Transactional
    public void desactivar(Long empresaId, Long ubicacionId) {
        Ubicacion ubicacion = buscarUbicacion(empresaId, ubicacionId);
        usoUbicacion.exigirSinUso(ubicacion);
        ubicacion.setActivo(false);
        ubicacionRepository.save(ubicacion);
        log.info("Ubicacion {} desactivada", ubicacionId);
    }

    private static String ruta(Ubicacion u) {
        return String.join("/", String.valueOf(u.getZona()), String.valueOf(u.getPasillo()),
                String.valueOf(u.getEstante()), String.valueOf(u.getNivel()));
    }

    private static void exigirSinContradiccion(ActualizarUbicacionRequest r) {
        if (r.limpiar() == null) return;
        var enviados = new java.util.HashMap<String, Object>();
        enviados.put("codigoBarras", r.codigoBarras());
        enviados.put("zona", r.zona());
        enviados.put("subzona", r.subzona());
        enviados.put("pasillo", r.pasillo());
        enviados.put("estante", r.estante());
        enviados.put("nivel", r.nivel());
        enviados.put("posicion", r.posicion());
        enviados.put("tipoZona", r.tipoZona());
        enviados.put("ambiente", r.ambiente());
        enviados.put("anchoCm", r.anchoCm());
        enviados.put("altoCm", r.altoCm());
        enviados.put("profundidadCm", r.profundidadCm());
        enviados.put("volumenMaximoM3", r.volumenMaximoM3());
        enviados.put("pesoMaximoKg", r.pesoMaximoKg());
        enviados.put("maximoContenedores", r.maximoContenedores());
        enviados.put("nodoId", r.nodoId());
        r.limpiar().stream().filter(c -> enviados.get(c) != null).findFirst().ifPresent(c -> {
            throw new OperacionInvalidaException("El campo " + c + " no puede enviarse y vaciarse a la vez");
        });
    }

    private Ubicacion buscarUbicacion(Long empresaId, Long ubicacionId) {
        Ubicacion ubicacion = deLaEmpresa(empresaId, ubicacionId);
        if (!Boolean.TRUE.equals(ubicacion.getActivo())) {
            throw new EntidadNoEncontradaException("Ubicación", ubicacionId);
        }
        return ubicacion;
    }

    private Ubicacion deLaEmpresa(Long empresaId, Long ubicacionId) {
        return ubicacionRepository.findById(ubicacionId)
                .filter(u -> u.getBodega().getEmpresa().getId().equals(empresaId))
                .orElseThrow(() -> new EntidadNoEncontradaException("Ubicación", ubicacionId));
    }
}
