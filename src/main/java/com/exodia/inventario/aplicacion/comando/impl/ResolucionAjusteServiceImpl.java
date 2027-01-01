package com.exodia.inventario.aplicacion.comando.impl;

import com.exodia.sesion.SegundaFirma;
import com.exodia.inventario.aplicacion.comando.ResolucionAjusteService;
import com.exodia.inventario.aplicacion.comando.ajuste.AplicadorAjuste;
import com.exodia.inventario.aplicacion.comando.costeo.CosteoService;
import com.exodia.inventario.aplicacion.comando.unidad.BloqueoProducto;
import com.exodia.inventario.domain.enums.EstadoAjuste;
import com.exodia.inventario.domain.modelo.ajuste.Ajuste;
import com.exodia.inventario.domain.modelo.ajuste.AjusteLinea;
import com.exodia.inventario.domain.modelo.contenedor.Contenedor;
import com.exodia.inventario.exception.AjusteNoAplicableException;
import com.exodia.inventario.exception.AjusteResueltoException;
import com.exodia.inventario.exception.AprobacionPropiaException;
import com.exodia.inventario.exception.EntidadNoEncontradaException;
import com.exodia.inventario.exception.VersionDesactualizadaException;
import com.exodia.inventario.interfaz.dto.response.AjusteResponse;
import com.exodia.inventario.interfaz.mapper.AjusteMapper;
import com.exodia.inventario.repository.ajuste.AjusteRepository;
import com.exodia.inventario.repository.contenedor.ContenedorRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.AuditorAware;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

@Service
@RequiredArgsConstructor
@Slf4j
public class ResolucionAjusteServiceImpl implements ResolucionAjusteService {

    private final AjusteRepository ajusteRepository;
    private final ContenedorRepository contenedorRepository;
    private final BloqueoProducto bloqueoProducto;
    private final CosteoService costeo;
    private final AplicadorAjuste aplicador;
    private final AjusteMapper ajusteMapper;
    private final AuditorAware<Long> auditor;

    @Override
    @Transactional
    public AjusteResponse aprobar(Long empresaId, Long ajusteId, Long version) {
        Ajuste ajuste = exigirPendiente(empresaId, ajusteId, version);
        List<AjusteLinea> lineas = ajuste.getLineas().stream()
                .sorted(Comparator.comparing((AjusteLinea l) -> l.getContenedor().getId()))
                .toList();
        List<Long> contenedorIds = lineas.stream().map(l -> l.getContenedor().getId()).toList();
        bloqueoProducto.exigirLibre(empresaId, contenedorRepository.productosDe(empresaId, contenedorIds));
        List<Contenedor> contenedores = contenedorIds.stream()
                .map(id -> contenedorRepository.findByIdForUpdate(empresaId, id)
                        .orElseThrow(() -> new EntidadNoEncontradaException("Contenedor", id)))
                .toList();
        costeo.bloquear(empresaId, contenedores.stream().map(Contenedor::getProductoId).toList());

        for (int i = 0; i < lineas.size(); i++) {
            AjusteLinea linea = lineas.get(i);
            linea.setContenedor(contenedores.get(i));
            reubicar(ajuste, linea);
            aplicador.aplicar(ajuste, linea);
        }
        return resolver(ajuste, EstadoAjuste.APLICADO, null);
    }

    @Override
    @Transactional
    public AjusteResponse rechazar(Long empresaId, Long ajusteId, Long version, String motivo) {
        return resolver(exigirPendiente(empresaId, ajusteId, version), EstadoAjuste.RECHAZADO, motivo.strip());
    }

    /** Aprueba la diferencia pedida, no el saldo: lo movido desde la solicitud se conserva. */
    private void reubicar(Ajuste ajuste, AjusteLinea linea) {
        Contenedor contenedor = linea.getContenedor();
        if (!contenedor.getBodega().getId().equals(ajuste.getBodega().getId())) {
            throw new AjusteNoAplicableException("El contenedor " + contenedor.getCodigoBarras()
                    + " se trasladó a otra bodega después de la solicitud: recházala y vuelve a pedir el ajuste");
        }
        if (!Objects.equals(linea.getUnidad().getId(), contenedor.getUnidad().getId())) {
            throw new AjusteNoAplicableException("El contenedor " + contenedor.getCodigoBarras()
                    + " cambió de unidad después de la solicitud: recházala y vuelve a pedir el ajuste");
        }
        if (linea.getCantidadNueva() == null) {
            return;
        }
        BigDecimal diferencia = linea.getCantidadAjuste();
        if (diferencia.signum() < 0) {
            var resultado = aplicador.evaluarDeduccion(contenedor, diferencia.negate());
            if (!resultado.valido()) {
                throw new AjusteNoAplicableException("El contenedor " + contenedor.getCodigoBarras()
                        + " ya no admite la salida de " + diferencia.negate().stripTrailingZeros().toPlainString()
                        + ": " + resultado.razon());
            }
        }
        linea.setCantidadNueva(aplicador.existencia(contenedor).add(diferencia));
    }

    private Ajuste exigirPendiente(Long empresaId, Long ajusteId, Long version) {
        Ajuste ajuste = ajusteRepository.bloquear(empresaId, ajusteId)
                .filter(a -> Boolean.TRUE.equals(a.getActivo()))
                .orElseThrow(() -> new EntidadNoEncontradaException("Ajuste", ajusteId));
        if (ajuste.getEstado() != EstadoAjuste.PENDIENTE) {
            throw new AjusteResueltoException(ajuste.getEstado());
        }
        Long usuario = auditor.getCurrentAuditor().orElse(null);
        if (usuario == null || usuario.equals(ajuste.getSolicitadoPor()) && !SegundaFirma.exento()) {
            throw new AprobacionPropiaException("Quien pidió el ajuste no puede aprobarlo ni rechazarlo: "
                    + "lo debe resolver otra persona");
        }
        if (!Objects.equals(ajuste.getVersion(), version)) {
            throw new VersionDesactualizadaException();
        }
        return ajuste;
    }

    private AjusteResponse resolver(Ajuste ajuste, EstadoAjuste estado, String motivoRechazo) {
        ajuste.setEstado(estado);
        ajuste.setResueltoPor(auditor.getCurrentAuditor().orElse(null));
        ajuste.setNotaAprobacion(estado == EstadoAjuste.APLICADO
                ? SegundaFirma.constancia(ajuste.getSolicitadoPor()) : null);
        ajuste.setResueltoEn(OffsetDateTime.now());
        ajuste.setMotivoRechazo(motivoRechazo);
        Ajuste guardado = ajusteRepository.saveAndFlush(ajuste);
        log.info("Ajuste {} {} por el usuario {}", guardado.getNumeroAjuste(), estado, guardado.getResueltoPor());
        return ajusteMapper.toResponse(guardado);
    }
}
