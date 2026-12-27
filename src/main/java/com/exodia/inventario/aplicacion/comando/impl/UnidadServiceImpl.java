package com.exodia.inventario.aplicacion.comando.impl;

import com.exodia.inventario.aplicacion.comando.UnidadService;
import com.exodia.inventario.aplicacion.comando.unidad.AdministracionUnidades;
import com.exodia.inventario.interfaz.dto.response.UsoUnidadResponse;
import com.exodia.inventario.domain.modelo.catalogo.Empresa;
import com.exodia.inventario.domain.modelo.catalogo.Unidad;
import com.exodia.inventario.exception.EntidadNoEncontradaException;
import com.exodia.inventario.interfaz.dto.request.ActualizarUnidadRequest;
import com.exodia.inventario.interfaz.dto.request.CrearUnidadRequest;
import com.exodia.inventario.interfaz.dto.response.UnidadResponse;
import com.exodia.inventario.interfaz.mapper.UnidadMapper;
import com.exodia.inventario.repository.catalogo.EmpresaRepository;
import com.exodia.inventario.repository.catalogo.UnidadRepository;
import com.exodia.inventario.aplicacion.comando.uso.VerificadorUso;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class UnidadServiceImpl implements UnidadService {

    private final UnidadRepository unidadRepository;
    private final EmpresaRepository empresaRepository;
    private final UnidadMapper unidadMapper;
    private final VerificadorUso<Unidad> usoUnidad;
    private final AdministracionUnidades administracion;

    @Override
    @Transactional
    public UnidadResponse crear(Long empresaId, CrearUnidadRequest request) {
        administracion.exigirLocal();
        Empresa empresa = empresaRepository.findById(empresaId)
                .orElseThrow(() -> new EntidadNoEncontradaException("Empresa", empresaId));

        Unidad unidad = Unidad.builder()
                .empresa(empresa)
                .codigo(request.codigo())
                .nombre(request.nombre())
                .abreviatura(request.abreviatura())
                .build();

        unidad = unidadRepository.save(unidad);
        log.info("Unidad {} creada para empresa {}", unidad.getCodigo(), empresaId);
        return unidadMapper.toResponse(unidad);
    }

    @Override
    @Transactional(readOnly = true)
    public UnidadResponse obtenerPorId(Long empresaId, Long unidadId) {
        Unidad unidad = buscarUnidad(empresaId, unidadId);
        return unidadMapper.toResponse(unidad);
    }

    @Override
    @Transactional(readOnly = true)
    public List<UnidadResponse> listarPorEmpresa(Long empresaId, boolean incluirInactivas) {
        List<Unidad> unidades = incluirInactivas ? unidadRepository.findByEmpresaIdOrderById(empresaId)
                : unidadRepository.findByEmpresaIdAndActivoTrue(empresaId);
        return unidadMapper.toResponseList(unidades);
    }

    @Override
    @Transactional
    public UnidadResponse actualizar(Long empresaId, Long unidadId, ActualizarUnidadRequest request) {
        administracion.exigirLocal();
        Unidad unidad = buscarUnidad(empresaId, unidadId);

        if (request.nombre() != null) unidad.setNombre(request.nombre());
        if (request.abreviatura() != null) unidad.setAbreviatura(request.abreviatura());

        unidad = unidadRepository.save(unidad);
        log.info("Unidad {} actualizada", unidadId);
        return unidadMapper.toResponse(unidad);
    }

    @Override
    @Transactional
    public void desactivar(Long empresaId, Long unidadId) {
        administracion.exigirLocal();
        Unidad unidad = buscarUnidad(empresaId, unidadId);
        usoUnidad.exigirSinUso(unidad);
        unidad.setActivo(false);
        unidadRepository.save(unidad);
        log.info("Unidad {} desactivada", unidadId);
    }

    @Override
    @Transactional
    public UsoUnidadResponse uso(Long empresaId, Long unidadId) {
        Unidad unidad = unidadRepository.findById(unidadId)
                .filter(u -> u.getEmpresa().getId().equals(empresaId))
                .orElseThrow(() -> new EntidadNoEncontradaException("Unidad", unidadId));
        List<String> usos = usoUnidad.usos(unidad);
        return new UsoUnidadResponse(unidadId, !usos.isEmpty(), usos);
    }

    private Unidad buscarUnidad(Long empresaId, Long unidadId) {
        return unidadRepository.findById(unidadId)
                .filter(u -> u.getEmpresa().getId().equals(empresaId))
                .filter(u -> Boolean.TRUE.equals(u.getActivo()))
                .orElseThrow(() -> new EntidadNoEncontradaException("Unidad", unidadId));
    }
}
