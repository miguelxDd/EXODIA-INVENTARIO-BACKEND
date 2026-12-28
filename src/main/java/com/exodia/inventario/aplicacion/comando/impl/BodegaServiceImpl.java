package com.exodia.inventario.aplicacion.comando.impl;

import com.exodia.inventario.exception.OperacionInvalidaException;
import com.exodia.inventario.aplicacion.comando.BodegaService;
import com.exodia.inventario.aplicacion.comando.InicializadorBodega;
import com.exodia.inventario.aplicacion.comando.VerificadorCodigoLibre;
import com.exodia.inventario.repository.catalogo.UbicacionRepository;
import com.exodia.inventario.domain.enums.RegimenTemperatura;
import com.exodia.inventario.domain.modelo.catalogo.Bodega;
import com.exodia.inventario.domain.modelo.catalogo.Empresa;
import com.exodia.inventario.exception.EntidadNoEncontradaException;
import com.exodia.inventario.interfaz.dto.request.ActualizarBodegaRequest;
import com.exodia.inventario.interfaz.dto.request.CrearBodegaRequest;
import com.exodia.inventario.interfaz.dto.response.BodegaResponse;
import com.exodia.inventario.aplicacion.comando.AsignacionSucursal;
import com.exodia.inventario.aplicacion.consulta.SucursalDeBodega;
import com.exodia.inventario.repository.catalogo.BodegaRepository;
import com.exodia.inventario.repository.catalogo.EmpresaRepository;
import com.exodia.inventario.aplicacion.comando.uso.VerificadorUso;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class BodegaServiceImpl implements BodegaService {

    private final BodegaRepository bodegaRepository;
    private final EmpresaRepository empresaRepository;
    private final AsignacionSucursal asignacion;
    private final SucursalDeBodega sucursales;
    private final VerificadorCodigoLibre verificadorCodigoLibre;
    private final VerificadorUso<Bodega> usoBodega;
    private final InicializadorBodega inicializador;
    private final UbicacionRepository ubicacionRepository;

    @Override
    @Transactional
    public BodegaResponse crear(Long empresaId, CrearBodegaRequest request) {
        Empresa empresa = empresaRepository.findById(empresaId)
                .orElseThrow(() -> new EntidadNoEncontradaException("Empresa", empresaId));

        RegimenTemperatura regimen = request.regimenTemperatura() != null
                ? RegimenTemperatura.valueOf(request.regimenTemperatura())
                : null;

        verificadorCodigoLibre.exigirLibreParaBodega(empresaId, request.codigo());

        Bodega bodega = Bodega.builder()
                .empresa(empresa)
                .sucursalId(asignacion.paraBodegaNueva(empresaId, request.sucursalId()))
                .codigo(request.codigo())
                .nombre(request.nombre())
                .direccion(request.direccion())
                .ciudad(request.ciudad())
                .pais(request.pais())
                .esProductoTerminado(request.esProductoTerminado() != null ? request.esProductoTerminado() : false)
                .esConsignacion(request.esConsignacion() != null ? request.esConsignacion() : false)
                .latitud(request.latitud())
                .longitud(request.longitud())
                .mapProvider(request.mapProvider())
                .mapPlaceId(request.mapPlaceId())
                .capacidadAreaM2(request.capacidadAreaM2())
                .capacidadVolumenM3(request.capacidadVolumenM3())
                .capacidadPesoKg(request.capacidadPesoKg())
                .muellesCarga(request.muellesCarga())
                .telefono(request.telefono())
                .email(request.email())
                .contactoResponsable(request.contactoResponsable())
                .horarioOperacion(request.horarioOperacion())
                .regimenTemperatura(regimen)
                .tipoOperacion(request.tipoOperacion())
                .build();

        bodega = bodegaRepository.save(bodega);
        inicializador.inicializar(bodega);
        log.info("Bodega {} creada para empresa {}", bodega.getCodigo(), empresaId);
        return sucursales.presentar(empresaId, bodega);
    }

    @Override
    @Transactional(readOnly = true)
    public BodegaResponse obtenerPorId(Long empresaId, Long bodegaId) {
        Bodega bodega = buscarBodega(empresaId, bodegaId);
        return sucursales.presentar(empresaId, bodega);
    }

    @Override
    @Transactional(readOnly = true)
    public List<BodegaResponse> listarPorEmpresa(Long empresaId, Long sucursalId) {
        List<Bodega> bodegas = bodegaRepository.findByEmpresaIdAndActivoTrue(empresaId);
        return sucursales.presentar(empresaId, sucursales.filtrar(empresaId, bodegas, sucursalId));
    }

    @Override
    @Transactional
    public BodegaResponse actualizar(Long empresaId, Long bodegaId, ActualizarBodegaRequest request) {
        Bodega bodega = request.sucursalId() == null ? buscarBodega(empresaId, bodegaId)
                : propia(bodegaRepository.findByIdForUpdate(bodegaId), empresaId, bodegaId);
        rechazarVaciado(request.limpiar());
        asignacion.cambiar(bodega, request.sucursalId());

        if (request.nombre() != null) bodega.setNombre(request.nombre());
        if (request.direccion() != null) bodega.setDireccion(request.direccion());
        if (request.ciudad() != null) bodega.setCiudad(request.ciudad());
        if (request.pais() != null) bodega.setPais(request.pais());
        if (request.esProductoTerminado() != null) bodega.setEsProductoTerminado(request.esProductoTerminado());
        if (request.esConsignacion() != null) bodega.setEsConsignacion(request.esConsignacion());
        if (request.latitud() != null) bodega.setLatitud(request.latitud());
        if (request.longitud() != null) bodega.setLongitud(request.longitud());
        if (request.mapProvider() != null) bodega.setMapProvider(request.mapProvider());
        if (request.mapPlaceId() != null) bodega.setMapPlaceId(request.mapPlaceId());
        if (request.capacidadAreaM2() != null) bodega.setCapacidadAreaM2(request.capacidadAreaM2());
        if (request.capacidadVolumenM3() != null) bodega.setCapacidadVolumenM3(request.capacidadVolumenM3());
        if (request.capacidadPesoKg() != null) bodega.setCapacidadPesoKg(request.capacidadPesoKg());
        if (request.muellesCarga() != null) bodega.setMuellesCarga(request.muellesCarga());
        if (request.telefono() != null) bodega.setTelefono(request.telefono());
        if (request.email() != null) bodega.setEmail(request.email());
        if (request.contactoResponsable() != null) bodega.setContactoResponsable(request.contactoResponsable());
        if (request.horarioOperacion() != null) bodega.setHorarioOperacion(request.horarioOperacion());
        if (request.regimenTemperatura() != null) bodega.setRegimenTemperatura(RegimenTemperatura.valueOf(request.regimenTemperatura()));
        if (request.tipoOperacion() != null) bodega.setTipoOperacion(request.tipoOperacion());

        if (request.ubicacionStandbyId() != null) {
            bodega.setUbicacionStandby(ubicacionRepository.findById(request.ubicacionStandbyId())
                    .filter(u -> u.getBodega().getId().equals(bodegaId))
                    .filter(u -> Boolean.TRUE.equals(u.getActivo()))
                    .orElseThrow(() -> new EntidadNoEncontradaException("Ubicación", request.ubicacionStandbyId())));
        }

        bodega = bodegaRepository.save(bodega);
        log.info("Bodega {} actualizada", bodegaId);
        return sucursales.presentar(empresaId, bodega);
    }

    @Override
    @Transactional
    public void desactivar(Long empresaId, Long bodegaId) {
        Bodega bodega = buscarBodega(empresaId, bodegaId);
        usoBodega.exigirSinUso(bodega);
        bodega.setActivo(false);
        bodegaRepository.save(bodega);
        log.info("Bodega {} desactivada", bodegaId);
    }

    private static void rechazarVaciado(java.util.Set<String> campos) {
        if (campos == null || campos.isEmpty()) return;
        throw new OperacionInvalidaException(campos.contains("ubicacionStandbyId")
                ? "Toda bodega necesita una ubicación de standby: no se puede dejar vacía, elija otra"
                : "La bodega no tiene campos que se puedan vaciar: " + String.join(", ", new java.util.TreeSet<>(campos)));
    }

    private Bodega buscarBodega(Long empresaId, Long bodegaId) {
        return propia(bodegaRepository.findById(bodegaId), empresaId, bodegaId);
    }

    private Bodega propia(Optional<Bodega> encontrada, Long empresaId, Long bodegaId) {
        return encontrada
                .filter(b -> b.getEmpresa().getId().equals(empresaId))
                .filter(b -> Boolean.TRUE.equals(b.getActivo()))
                .orElseThrow(() -> new EntidadNoEncontradaException("Bodega", bodegaId));
    }
}
