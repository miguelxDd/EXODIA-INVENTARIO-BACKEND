package com.exodia.inventario.aplicacion.comando.impl;

import com.exodia.inventario.exception.MotivoRepetidoException;
import com.exodia.inventario.aplicacion.comando.MotivoAjusteService;
import com.exodia.inventario.domain.modelo.ajuste.MotivoAjuste;
import com.exodia.inventario.exception.EntidadNoEncontradaException;
import com.exodia.inventario.interfaz.dto.request.ActualizarMotivoAjusteRequest;
import com.exodia.inventario.interfaz.dto.request.CrearMotivoAjusteRequest;
import com.exodia.inventario.interfaz.dto.response.MotivoAjusteResponse;
import com.exodia.inventario.interfaz.mapper.MotivoAjusteMapper;
import com.exodia.inventario.repository.ajuste.MotivoAjusteRepository;
import com.exodia.inventario.repository.catalogo.EmpresaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MotivoAjusteServiceImpl implements MotivoAjusteService {

    private final MotivoAjusteRepository motivos;
    private final EmpresaRepository empresas;
    private final MotivoAjusteMapper mapper;

    @Override
    @Transactional
    public MotivoAjusteResponse crear(Long empresaId, CrearMotivoAjusteRequest request) {
        motivos.findByEmpresaIdAndCodigo(empresaId, request.codigo()).ifPresent(existente -> {
            throw new MotivoRepetidoException(request.codigo(), !Boolean.TRUE.equals(existente.getActivo()));
        });
        return mapper.toResponse(motivos.saveAndFlush(MotivoAjuste.builder()
                .empresa(empresas.findById(empresaId)
                        .orElseThrow(() -> new EntidadNoEncontradaException("Empresa", empresaId)))
                .codigo(request.codigo())
                .nombre(request.nombre())
                .descripcion(request.descripcion())
                .build()));
    }

    @Override
    public List<MotivoAjusteResponse> listar(Long empresaId, boolean incluirInactivos) {
        var lista = incluirInactivos ? motivos.findByEmpresaIdOrderByCodigo(empresaId)
                : motivos.findByEmpresaIdAndActivoTrueOrderByCodigo(empresaId);
        return lista.stream().map(mapper::toResponse).toList();
    }

    @Override
    public MotivoAjusteResponse obtener(Long empresaId, Long id) {
        return mapper.toResponse(exigir(empresaId, id));
    }

    @Override
    @Transactional
    public MotivoAjusteResponse actualizar(Long empresaId, Long id, ActualizarMotivoAjusteRequest request) {
        MotivoAjuste motivo = exigir(empresaId, id);
        if (request.nombre() != null) motivo.setNombre(request.nombre());
        if (request.descripcion() != null) motivo.setDescripcion(request.descripcion());
        return mapper.toResponse(motivos.saveAndFlush(motivo));
    }

    @Override
    @Transactional
    public void desactivar(Long empresaId, Long id) {
        exigir(empresaId, id).setActivo(false);
    }

    @Override
    @Transactional
    public MotivoAjusteResponse reactivar(Long empresaId, Long id) {
        MotivoAjuste motivo = motivos.findByIdAndEmpresaId(id, empresaId)
                .orElseThrow(() -> new EntidadNoEncontradaException("MotivoAjuste", id));
        motivo.setActivo(true);
        return mapper.toResponse(motivos.saveAndFlush(motivo));
    }

    @Override
    public MotivoAjuste exigir(Long empresaId, Long id) {
        if (id == null) {
            return null;
        }
        return motivos.findByIdAndEmpresaIdAndActivoTrue(id, empresaId)
                .orElseThrow(() -> new EntidadNoEncontradaException("MotivoAjuste", id));
    }
}
