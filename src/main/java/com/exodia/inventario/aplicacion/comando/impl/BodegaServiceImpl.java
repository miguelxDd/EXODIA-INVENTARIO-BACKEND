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
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;

@Service
@RequiredArgsConstructor
@Slf4j
public class BodegaServiceImpl implements BodegaService {

    private final com.exodia.inventario.repository.consignacion.ConsignacionRepository consignaciones;
    private final com.exodia.inventario.aplicacion.acceso.AlcanceBodegas alcanceBodegas;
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

        alcanceBodegas.exigirBodegaNueva(empresaId, request.sucursalId());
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
    public BodegaResponse obtenerAunDesactivada(Long empresaId, Long bodegaId) {
        Bodega bodega = bodegaRepository.findById(bodegaId)
                .filter(b -> b.getEmpresa().getId().equals(empresaId))
                .orElseThrow(() -> new EntidadNoEncontradaException("Bodega", bodegaId));
        return sucursales.presentar(empresaId, bodega);
    }

    @Override
    @Transactional(readOnly = true)
    public List<BodegaResponse> listarPorEmpresa(Long empresaId, Long sucursalId) {
        var visibles = alcanceBodegas.visibles(empresaId);
        List<Bodega> bodegas = bodegaRepository.findByEmpresaIdAndActivoTrue(empresaId).stream()
                .filter(b -> visibles.isEmpty() || visibles.contains(b.getId()))
                .toList();
        return sucursales.presentar(empresaId, sucursales.filtrar(empresaId, bodegas, sucursalId));
    }

    @Override
    @Transactional
    public BodegaResponse actualizar(Long empresaId, Long bodegaId, ActualizarBodegaRequest request) {
        Bodega bodega = request.sucursalId() == null ? buscarBodega(empresaId, bodegaId)
                : propia(bodegaRepository.findByIdForUpdate(empresaId, bodegaId), empresaId, bodegaId);
        var limpiar = camposAVaciar(request);
        if (request.sucursalId() != null) alcanceBodegas.exigirBodegaNueva(empresaId, request.sucursalId());
        asignacion.cambiar(bodega, request.sucursalId());

        if (request.nombre() != null) bodega.setNombre(request.nombre());
        if (request.direccion() != null) bodega.setDireccion(request.direccion());
        if (request.ciudad() != null) bodega.setCiudad(request.ciudad());
        if (request.pais() != null) bodega.setPais(request.pais());
        if (request.esProductoTerminado() != null) bodega.setEsProductoTerminado(request.esProductoTerminado());
        if (request.esConsignacion() != null && !request.esConsignacion().equals(bodega.getEsConsignacion())) {
            if (consignaciones.bodegaConSaldo(empresaId, bodegaId)) {
                throw new com.exodia.inventario.exception.OperacionInvalidaException(
                        "La bodega tiene existencias: vacíela antes de cambiar si es de consignación");
            }
            bodega.setEsConsignacion(request.esConsignacion());
        }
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

        Bodega editada = bodega;
        limpiar.forEach(campo -> VACIABLES.get(campo).accept(editada));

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

    private static final Map<String, Consumer<Bodega>> VACIABLES = Map.ofEntries(
            Map.entry("direccion", b -> b.setDireccion(null)),
            Map.entry("ciudad", b -> b.setCiudad(null)),
            Map.entry("latitud", b -> b.setLatitud(null)),
            Map.entry("longitud", b -> b.setLongitud(null)),
            Map.entry("mapProvider", b -> b.setMapProvider(null)),
            Map.entry("mapPlaceId", b -> b.setMapPlaceId(null)),
            Map.entry("capacidadAreaM2", b -> b.setCapacidadAreaM2(null)),
            Map.entry("capacidadVolumenM3", b -> b.setCapacidadVolumenM3(null)),
            Map.entry("capacidadPesoKg", b -> b.setCapacidadPesoKg(null)),
            Map.entry("muellesCarga", b -> b.setMuellesCarga(null)),
            Map.entry("telefono", b -> b.setTelefono(null)),
            Map.entry("email", b -> b.setEmail(null)),
            Map.entry("contactoResponsable", b -> b.setContactoResponsable(null)),
            Map.entry("horarioOperacion", b -> b.setHorarioOperacion(null)));

    private static Set<String> camposAVaciar(ActualizarBodegaRequest request) {
        Set<String> campos = request.limpiar() == null ? Set.of() : request.limpiar();
        if (campos.contains("ubicacionStandbyId")) {
            throw new OperacionInvalidaException(
                    "Toda bodega necesita una ubicación de standby: no se puede dejar vacía, elija otra");
        }
        var desconocidos = new TreeSet<>(campos);
        desconocidos.removeAll(VACIABLES.keySet());
        if (!desconocidos.isEmpty()) {
            throw new OperacionInvalidaException("Estos campos de la bodega no se pueden vaciar: "
                    + String.join(", ", desconocidos));
        }
        if (campos.contains("latitud") != campos.contains("longitud")) {
            throw new OperacionInvalidaException("La latitud y la longitud se vacían juntas");
        }
        if ((campos.contains("latitud") && (request.latitud() != null || request.longitud() != null))
                || (campos.contains("direccion") && request.direccion() != null)) {
            throw new OperacionInvalidaException("No se puede enviar un valor y pedir vaciar el mismo campo");
        }
        return campos;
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
