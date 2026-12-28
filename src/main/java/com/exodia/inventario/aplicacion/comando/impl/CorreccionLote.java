package com.exodia.inventario.aplicacion.comando.impl;

import com.exodia.inventario.domain.enums.EstadoLote;
import com.exodia.inventario.domain.modelo.contenedor.Contenedor;
import com.exodia.inventario.domain.modelo.contenedor.Lote;
import com.exodia.inventario.domain.modelo.extension.Auditoria;
import com.exodia.inventario.exception.LoteDuplicadoException;
import com.exodia.inventario.exception.OperacionInvalidaException;
import com.exodia.inventario.interfaz.dto.request.ActualizarLoteRequest;
import com.exodia.inventario.repository.contenedor.LoteRepository;
import com.exodia.inventario.repository.contenedor.SeleccionContenedorRepository;
import com.exodia.inventario.repository.extension.AuditoriaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.AuditorAware;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.Objects;

/** Corrige número y vencimiento en el lote y sus contenedores; el kardex conserva lo que se sabía al mover. */
@Component
@RequiredArgsConstructor
class CorreccionLote {

    private final LoteRepository lotes;
    private final SeleccionContenedorRepository contenedores;
    private final AuditoriaRepository auditorias;
    private final AuditorAware<Long> auditor;

    void corregir(Lote lote, ActualizarLoteRequest request) {
        if (request.motivo() == null || request.motivo().isBlank()) {
            throw new OperacionInvalidaException("Indica el motivo de la correccion del lote");
        }
        if (request.numeroLote() != null && request.numeroLote().isBlank()) {
            throw new OperacionInvalidaException("El número de lote no puede quedar vacío");
        }
        String numero = request.numeroLote() == null ? lote.getNumeroLote() : request.numeroLote().trim();
        LocalDate vencimiento = request.fechaVencimiento() == null
                ? lote.getFechaVencimiento() : request.fechaVencimiento();
        if (numero.equals(lote.getNumeroLote()) && Objects.equals(vencimiento, lote.getFechaVencimiento())) {
            return;
        }
        if (!numero.equals(lote.getNumeroLote())) {
            exigirNumeroLibre(lote, numero);
        }
        String antes = describir(lote);
        lote.setNumeroLote(numero);
        lote.setFechaVencimiento(vencimiento);
        if (lote.getEstado() == EstadoLote.VENCIDO && vencimiento != null && !vencimiento.isBefore(LocalDate.now())) {
            lote.setEstado(EstadoLote.ACTIVO);
        }
        for (Contenedor contenedor : contenedores.bloquearPorLote(lote.getId())) {
            contenedor.setNumeroLote(numero);
            contenedor.setFechaVencimiento(vencimiento);
        }
        auditorias.save(Auditoria.builder()
                .empresa(lote.getEmpresa())
                .entidad("Lote")
                .entidadId(lote.getId())
                .accion("LOTE_CORREGIDO")
                .datosAnteriores(antes)
                .datosNuevos(describir(lote) + ", motivo=" + request.motivo().trim())
                .usuarioId(auditor.getCurrentAuditor().orElse(null))
                .build());
    }

    private void exigirNumeroLibre(Lote lote, String numero) {
        Long empresaId = lote.getEmpresa().getId();
        lotes.bloquearNumero(empresaId + ":" + lote.getProductoId() + ":" + numero);
        if (lotes.findByEmpresaIdAndNumeroLoteAndProductoId(empresaId, numero, lote.getProductoId()).isPresent()) {
            throw new LoteDuplicadoException(numero);
        }
    }

    private static String describir(Lote lote) {
        return "numeroLote=" + lote.getNumeroLote() + ", fechaVencimiento=" + lote.getFechaVencimiento();
    }
}
