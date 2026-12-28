package com.exodia.inventario.aplicacion.comando.impl;

import com.exodia.inventario.aplicacion.comando.ConfiguracionAlmacenService;
import com.exodia.inventario.aplicacion.comando.almacen.UbicacionesDeBodega;
import com.exodia.inventario.domain.enums.CategoriaTipoAlmacen;
import com.exodia.inventario.domain.enums.TipoUbicacion;
import com.exodia.inventario.domain.enums.TipoZona;
import com.exodia.inventario.domain.enums.UbicacionPorDefecto;
import com.exodia.inventario.domain.modelo.almacen.BodegaDefectos;
import com.exodia.inventario.domain.modelo.almacen.ConfigAlmacen;
import com.exodia.inventario.domain.modelo.almacen.ConfigAlmacenTipo;
import com.exodia.inventario.domain.modelo.catalogo.Bodega;
import com.exodia.inventario.domain.modelo.catalogo.Ubicacion;
import com.exodia.inventario.domain.politica.almacen.PoliticaTiposUbicacion;
import com.exodia.inventario.domain.politica.almacen.PoliticaZonas;
import com.exodia.inventario.exception.EntidadNoEncontradaException;
import com.exodia.inventario.exception.OperacionInvalidaException;
import com.exodia.inventario.exception.TipoNoDesactivableException;
import com.exodia.inventario.interfaz.dto.request.ActualizarConfigAlmacenRequest;
import com.exodia.inventario.interfaz.dto.request.ActualizarUbicacionesDefectoRequest;
import com.exodia.inventario.interfaz.dto.response.ConfigAlmacenResponse;
import com.exodia.inventario.interfaz.dto.response.UbicacionesDefectoResponse;
import com.exodia.inventario.interfaz.mapper.ConfigAlmacenMapper;
import com.exodia.inventario.repository.almacen.BodegaDefectosRepository;
import com.exodia.inventario.repository.almacen.ConfigAlmacenRepository;
import com.exodia.inventario.repository.catalogo.BodegaRepository;
import com.exodia.inventario.repository.catalogo.EmpresaRepository;
import com.exodia.inventario.repository.catalogo.UbicacionRepository;
import jakarta.persistence.OptimisticLockException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ConfiguracionAlmacenServiceImpl implements ConfiguracionAlmacenService {

    private final ConfigAlmacenRepository configuraciones;
    private final BodegaDefectosRepository defectosBodega;
    private final EmpresaRepository empresas;
    private final BodegaRepository bodegas;
    private final UbicacionRepository ubicaciones;
    private final UbicacionesDeBodega elecciones;
    private final PoliticaZonas zonas;
    private final PoliticaTiposUbicacion tipos;
    private final ConfigAlmacenMapper mapper;

    @Override
    @Transactional(readOnly = true)
    public ConfigAlmacenResponse obtener(Long empresaId) {
        return presentar(configuraciones.findByEmpresaId(empresaId).orElse(null));
    }

    @Override
    @Transactional
    public ConfigAlmacenResponse actualizar(Long empresaId, ActualizarConfigAlmacenRequest request) {
        ConfigAlmacen config = configuraciones.findByEmpresaId(empresaId).orElse(null);
        exigirVersion(request.version(), config == null ? null : config.getVersion());
        if (config == null) {
            config = ConfigAlmacen.builder().empresa(empresas.findById(empresaId)
                    .orElseThrow(() -> new EntidadNoEncontradaException("Empresa", empresaId))).build();
        }
        if (request.mermaExigeApartar() != null) config.setMermaExigeApartar(request.mermaExigeApartar());
        if (request.prioridadZona() != null) config.setPrioridadZona(request.prioridadZona());
        for (var cambio : request.tipos() == null ? List.<ActualizarConfigAlmacenRequest.Tipo>of() : request.tipos()) {
            aplicar(config, cambio);
        }
        boolean sinZonaDeMerma = config.tipo(CategoriaTipoAlmacen.ZONA, TipoZona.MERMA.name())
                .map(t -> !t.getDisponible()).orElse(false);
        if (config.getMermaExigeApartar() && sinZonaDeMerma) {
            throw new TipoNoDesactivableException("la zona " + zonas.de(TipoZona.MERMA).nombre(),
                    "la empresa exige apartar las mermas en ella");
        }
        config.setModificadoEn(OffsetDateTime.now());
        return presentar(configuraciones.saveAndFlush(config));
    }

    @Override
    @Transactional(readOnly = true)
    public UbicacionesDefectoResponse defectos(Long empresaId, Long bodegaId) {
        buscarBodega(empresaId, bodegaId);
        return presentarDefectos(bodegaId);
    }

    @Override
    @Transactional
    public UbicacionesDefectoResponse actualizarDefectos(Long empresaId, Long bodegaId,
                                                         ActualizarUbicacionesDefectoRequest request) {
        Bodega bodega = buscarBodega(empresaId, bodegaId);
        BodegaDefectos defectos = defectosBodega.findByBodegaId(bodegaId).orElse(null);
        exigirVersion(request.version(), defectos == null ? null : defectos.getVersion());
        if (defectos == null) {
            defectos = BodegaDefectos.builder().bodega(bodega).build();
        }
        elegir(defectos, UbicacionPorDefecto.RECIBO, request.recibo());
        elegir(defectos, UbicacionPorDefecto.MERMA, request.merma());
        elegir(defectos, UbicacionPorDefecto.DESPACHO, request.despacho());
        elegir(defectos, UbicacionPorDefecto.CUARENTENA, request.cuarentena());
        defectos.setModificadoEn(OffsetDateTime.now());
        defectosBodega.saveAndFlush(defectos);
        return presentarDefectos(bodegaId);
    }

    private void elegir(BodegaDefectos defectos, UbicacionPorDefecto proposito, Long ubicacionId) {
        if (ubicacionId == null) {
            defectos.getUbicaciones().remove(proposito);
            return;
        }
        Ubicacion ubicacion = ubicaciones.findById(ubicacionId)
                .filter(u -> u.getBodega().getId().equals(defectos.getBodega().getId()))
                .filter(u -> Boolean.TRUE.equals(u.getActivo()))
                .orElseThrow(() -> new EntidadNoEncontradaException("Ubicación", ubicacionId));
        if (!UbicacionesDeBodega.admite(proposito, ubicacion)) {
            throw new OperacionInvalidaException("La ubicación " + ubicacion.getCodigo() + " no sirve para "
                    + proposito.name().toLowerCase() + ": márcala con la zona " + zonas.de(proposito.zona()).nombre());
        }
        defectos.getUbicaciones().put(proposito, ubicacionId);
    }

    private void aplicar(ConfigAlmacen config, ActualizarConfigAlmacenRequest.Tipo cambio) {
        Ficha ficha = ficha(cambio.categoria(), cambio.codigo());
        if (Boolean.FALSE.equals(cambio.activo()) && ficha.motivoFijo() != null) {
            throw new TipoNoDesactivableException(ficha.nombre(), ficha.motivoFijo());
        }
        if (Boolean.TRUE.equals(cambio.activo()) && ficha.retirado()) {
            throw new TipoNoDesactivableException(ficha.nombre(), "está retirado y no se puede activar");
        }
        ConfigAlmacenTipo tipo = config.tipo(cambio.categoria(), cambio.codigo()).orElseGet(() -> {
            ConfigAlmacenTipo nuevo = ConfigAlmacenTipo.builder().config(config).categoria(cambio.categoria())
                    .codigo(cambio.codigo()).disponible(!ficha.retirado()).orden(ficha.orden()).build();
            config.getTipos().add(nuevo);
            return nuevo;
        });
        if (cambio.nombre() != null) tipo.setNombre(cambio.nombre().isBlank() ? null : cambio.nombre().strip());
        if (cambio.activo() != null) tipo.setDisponible(cambio.activo());
        if (cambio.orden() != null) tipo.setOrden(cambio.orden());
    }

    private record Ficha(String nombre, boolean retirado, String motivoFijo, int orden) {
    }

    private Ficha ficha(CategoriaTipoAlmacen categoria, String codigo) {
        try {
            if (categoria == CategoriaTipoAlmacen.ZONA) {
                TipoZona zona = TipoZona.valueOf(codigo);
                return new Ficha(zonas.de(zona).nombre(), false, zonas.de(zona).motivoFijo(), zona.ordinal());
            }
            TipoUbicacion tipo = TipoUbicacion.valueOf(codigo);
            var regla = tipos.de(tipo);
            return new Ficha(regla.nombre(), regla.retirado(), regla.motivoFijo(), tipo.ordinal());
        } catch (IllegalArgumentException e) {
            throw new OperacionInvalidaException("Tipo desconocido: " + codigo);
        }
    }

    private ConfigAlmacenResponse presentar(ConfigAlmacen config) {
        Comparator<ConfigAlmacenResponse.Tipo> porOrden = Comparator.comparingInt(ConfigAlmacenResponse.Tipo::orden);
        return new ConfigAlmacenResponse(
                config == null ? 0L : config.getVersion() + 1,
                config != null && config.getMermaExigeApartar(),
                config == null ? com.exodia.inventario.domain.enums.PrioridadZona.DESEMPATE : config.getPrioridadZona(),
                Arrays.stream(TipoZona.values())
                        .map(z -> mapper.toTipo(zonas.de(z), propio(config, CategoriaTipoAlmacen.ZONA, z.name())))
                        .sorted(porOrden).toList(),
                Arrays.stream(TipoUbicacion.values())
                        .map(t -> mapper.toTipo(tipos.de(t), propio(config, CategoriaTipoAlmacen.UBICACION, t.name())))
                        .sorted(porOrden).toList());
    }

    private static ConfigAlmacenTipo propio(ConfigAlmacen config, CategoriaTipoAlmacen categoria, String codigo) {
        return config == null ? null : config.tipo(categoria, codigo).orElse(null);
    }

    private UbicacionesDefectoResponse presentarDefectos(Long bodegaId) {
        Long version = defectosBodega.findByBodegaId(bodegaId).map(d -> d.getVersion() + 1).orElse(0L);
        return new UbicacionesDefectoResponse(bodegaId, version,
                mapper.toEleccion(elecciones.elegir(bodegaId, UbicacionPorDefecto.RECIBO)),
                mapper.toEleccion(elecciones.elegir(bodegaId, UbicacionPorDefecto.MERMA)),
                mapper.toEleccion(elecciones.elegir(bodegaId, UbicacionPorDefecto.DESPACHO)),
                mapper.toEleccion(elecciones.elegir(bodegaId, UbicacionPorDefecto.CUARENTENA)));
    }

    /** La versión que se presenta es la de la fila más uno; 0 significa que aún no hay fila. */
    private static void exigirVersion(Long leida, Long actual) {
        if (leida != (actual == null ? 0 : actual + 1)) {
            throw new OptimisticLockException("La configuración cambió desde que se leyó");
        }
    }

    private Bodega buscarBodega(Long empresaId, Long bodegaId) {
        return bodegas.findById(bodegaId)
                .filter(b -> b.getEmpresa().getId().equals(empresaId))
                .filter(b -> Boolean.TRUE.equals(b.getActivo()))
                .orElseThrow(() -> new EntidadNoEncontradaException("Bodega", bodegaId));
    }
}
