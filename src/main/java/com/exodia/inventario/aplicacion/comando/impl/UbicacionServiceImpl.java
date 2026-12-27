package com.exodia.inventario.aplicacion.comando.impl;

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
    private final com.exodia.inventario.aplicacion.comando.almacen.CatalogoTiposAlmacen catalogo;

    @Override
    @Transactional
    public UbicacionResponse crear(Long empresaId, CrearUbicacionRequest request) {
        Bodega bodega = bodegaRepository.findById(request.bodegaId())
                .filter(b -> b.getEmpresa().getId().equals(empresaId))
                .filter(b -> Boolean.TRUE.equals(b.getActivo()))
                .orElseThrow(() -> new EntidadNoEncontradaException("Bodega", request.bodegaId()));

        TipoUbicacion tipo = request.tipoUbicacion() != null
                ? TipoUbicacion.valueOf(request.tipoUbicacion())
                : TipoUbicacion.GENERAL;

        TipoZona tipoZona = request.tipoZona() != null
                ? TipoZona.valueOf(request.tipoZona())
                : null;

        catalogo.exigirDisponible(empresaId, tipo);
        catalogo.exigirDisponible(empresaId, tipoZona);

        Ubicacion ubicacion = Ubicacion.builder()
                .bodega(bodega)
                .codigo(request.codigo())
                .nombre(request.nombre())
                .codigoBarras(request.codigoBarras())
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

        verificador.exigirQueNoSeaDeNodo(empresaId, ubicacion.getCodigo());
        verificador.exigirQueNoSeaDeNodo(empresaId, ubicacion.getCodigoBarras());
        if (request.nodoId() != null) {
            asignador.asignar(ubicacion, asignador.nodoDeBodega(empresaId, bodega, request.nodoId()));
        } else if (asignador.tieneRutaEnTexto(ubicacion)) {
            asignador.resolverRuta(bodega, ubicacion).ifPresent(ubicacion::setNodo);
        }

        ubicacion = ubicacionRepository.save(ubicacion);
        log.info("Ubicacion {} creada en bodega {}", ubicacion.getCodigo(), request.bodegaId());
        return ubicacionMapper.toResponse(ubicacion);
    }

    @Override
    @Transactional(readOnly = true)
    public UbicacionResponse obtenerPorId(Long empresaId, Long ubicacionId) {
        Ubicacion ubicacion = buscarUbicacion(empresaId, ubicacionId);
        return ubicacionMapper.toResponse(ubicacion);
    }

    @Override
    @Transactional(readOnly = true)
    public List<UbicacionResponse> listarPorBodega(Long empresaId, Long bodegaId) {
        // Validar que la bodega pertenece a la empresa
        bodegaRepository.findById(bodegaId)
                .filter(b -> b.getEmpresa().getId().equals(empresaId))
                .filter(b -> Boolean.TRUE.equals(b.getActivo()))
                .orElseThrow(() -> new EntidadNoEncontradaException("Bodega", bodegaId));

        List<Ubicacion> ubicaciones = ubicacionRepository.findByBodegaIdAndActivoTrue(bodegaId);
        return ubicacionMapper.toResponseList(ubicaciones);
    }

    @Override
    @Transactional
    public UbicacionResponse actualizar(Long empresaId, Long ubicacionId, ActualizarUbicacionRequest request) {
        Ubicacion ubicacion = buscarUbicacion(empresaId, ubicacionId);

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
        } else if (cambioRutaEnTexto(request)) {
            asignador.resolverRuta(ubicacion.getBodega(), ubicacion).ifPresent(ubicacion::setNodo);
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

    private boolean cambioRutaEnTexto(ActualizarUbicacionRequest request) {
        return request.zona() != null || request.pasillo() != null || request.estante() != null || request.nivel() != null;
    }

    private Ubicacion buscarUbicacion(Long empresaId, Long ubicacionId) {
        return ubicacionRepository.findById(ubicacionId)
                .filter(u -> u.getBodega().getEmpresa().getId().equals(empresaId))
                .filter(u -> Boolean.TRUE.equals(u.getActivo()))
                .orElseThrow(() -> new EntidadNoEncontradaException("Ubicacion", ubicacionId));
    }
}
