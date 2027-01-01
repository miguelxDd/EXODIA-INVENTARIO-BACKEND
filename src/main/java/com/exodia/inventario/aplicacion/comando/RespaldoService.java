package com.exodia.inventario.aplicacion.comando;

import com.exodia.inventario.domain.enums.RecursoBodega;
import com.exodia.inventario.domain.enums.ReferenciaRespaldo;
import com.exodia.inventario.exception.EntidadNoEncontradaException;
import com.exodia.inventario.exception.RespaldoConflictoException;
import com.exodia.inventario.infraestructura.integracion.TerceroAdapter;
import com.exodia.inventario.interfaz.dto.request.AdjuntarDocumentoRequest;
import com.exodia.inventario.interfaz.dto.request.DocumentoRequest;
import com.exodia.inventario.repository.costeo.RespaldoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.AuditorAware;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Documento de respaldo y tercero de un movimiento: se escriben una sola vez. */
@Service
@RequiredArgsConstructor
public class RespaldoService {

    private final com.exodia.inventario.aplicacion.acceso.AlcanceBodegas alcanceBodegas;
    private final RespaldoRepository respaldos;
    private final TerceroAdapter terceros;
    private final AuditorAware<Long> auditor;

    @Transactional
    public void registrar(Long empresaId, ReferenciaRespaldo tipo, Long referenciaId,
                          DocumentoRequest documento, Long terceroId) {
        if (documento == null && terceroId == null) {
            return;
        }
        var respaldo = new RespaldoRepository.Respaldo(
                documento == null ? null : documento.tipo(),
                documento == null ? null : documento.numero(),
                documento == null ? null : documento.fecha(), terceroId);
        var previo = respaldos.buscar(empresaId, tipo, referenciaId);
        if (previo.isEmpty()) {
            var tercero = terceroId == null ? null : terceros.describir(empresaId, terceroId).orElse(null);
            if (respaldos.insertar(empresaId, tipo, referenciaId, respaldo,
                    tercero == null ? null : tercero.nombre(), tercero == null ? null : tercero.codigoPais(),
                    auditor.getCurrentAuditor().orElse(null))) {
                return;
            }
            previo = respaldos.buscar(empresaId, tipo, referenciaId);
        }
        if (!previo.map(respaldo::equals).orElse(false)) {
            throw new RespaldoConflictoException();
        }
    }

    @Transactional
    public void adjuntar(Long empresaId, AdjuntarDocumentoRequest request) {
        if (!respaldos.existeMovimiento(empresaId, request.tipoReferencia(), request.referenciaId())) {
            throw new EntidadNoEncontradaException("Movimiento", request.referenciaId());
        }
        switch (request.tipoReferencia()) {
            case RECEPCION -> exigir(empresaId, RecursoBodega.RECEPCION, request.referenciaId());
            case VENTA -> exigir(empresaId, RecursoBodega.SALIDA_VENTA, request.referenciaId());
            case PICKING -> exigir(empresaId, RecursoBodega.PICKING, request.referenciaId());
            case AJUSTE -> exigir(empresaId, RecursoBodega.AJUSTE, request.referenciaId());
            case MERMA -> exigir(empresaId, RecursoBodega.MERMA, request.referenciaId());
            case CONTEO_FISICO -> exigir(empresaId, RecursoBodega.CONTEO, request.referenciaId());
            case CAMBIO_UNIDAD, AJUSTE_COSTO, DEVOLUCION_PROVEEDOR, CONSIGNACION -> alcanceBodegas.exigirTodaLaEmpresa();
        }
        registrar(empresaId, request.tipoReferencia(), request.referenciaId(),
                request.documento(), request.terceroId());
    }

    private void exigir(Long empresaId, RecursoBodega recurso, Long id) {
        alcanceBodegas.exigir(empresaId, recurso, id);
    }
}
