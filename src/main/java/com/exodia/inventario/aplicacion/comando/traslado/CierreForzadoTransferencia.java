package com.exodia.inventario.aplicacion.comando.traslado;

import com.exodia.inventario.aplicacion.comando.BarcodeService;
import com.exodia.inventario.aplicacion.comando.MotivoAjusteService;
import com.exodia.inventario.aplicacion.comando.OperacionService;
import com.exodia.inventario.aplicacion.comando.costeo.CosteoService;
import com.exodia.inventario.aplicacion.consulta.StockQueryService;
import com.exodia.inventario.domain.enums.EstadoContenedorCodigo;
import com.exodia.inventario.domain.enums.EstadoTransferenciaCodigo;
import com.exodia.inventario.domain.enums.TipoOperacionCodigo;
import com.exodia.inventario.domain.enums.TipoReferencia;
import com.exodia.inventario.domain.modelo.ajuste.Ajuste;
import com.exodia.inventario.domain.modelo.ajuste.AjusteLinea;
import com.exodia.inventario.domain.modelo.contenedor.Contenedor;
import com.exodia.inventario.domain.modelo.contenedor.Operacion;
import com.exodia.inventario.domain.modelo.transferencia.Transferencia;
import com.exodia.inventario.domain.modelo.transferencia.TransferenciaContenedor;
import com.exodia.inventario.domain.servicio.ValidadorEstadoTransferencia;
import com.exodia.inventario.exception.EntidadNoEncontradaException;
import com.exodia.inventario.exception.EstadoTransferenciaException;
import com.exodia.inventario.exception.OperacionInvalidaException;
import com.exodia.inventario.interfaz.dto.request.CierreForzadoRequest;
import com.exodia.inventario.interfaz.dto.response.TransferenciaResponse;
import com.exodia.inventario.interfaz.mapper.TransferenciaMapper;
import com.exodia.inventario.repository.ajuste.AjusteRepository;
import com.exodia.inventario.repository.catalogo.EstadoContenedorRepository;
import com.exodia.inventario.repository.catalogo.EstadoTransferenciaRepository;
import com.exodia.inventario.repository.catalogo.TipoAjusteRepository;
import com.exodia.inventario.repository.contenedor.ContenedorRepository;
import com.exodia.inventario.repository.transferencia.TransferenciaRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class CierreForzadoTransferencia {

    private final TransferenciaRepository transferencias;
    private final EstadoTransferenciaRepository estadosTransferencia;
    private final EstadoContenedorRepository estadosContenedor;
    private final ContenedorRepository contenedores;
    private final AjusteRepository ajustes;
    private final TipoAjusteRepository tiposAjuste;
    private final MotivoAjusteService motivos;
    private final OperacionService operaciones;
    private final CosteoService costeo;
    private final StockQueryService stock;
    private final BarcodeService barcodes;
    private final ValidadorEstadoTransferencia validador;
    private final TransferenciaMapper mapper;

    @Transactional
    public TransferenciaResponse cerrar(Long empresaId, Long transferenciaId, CierreForzadoRequest request) {
        Transferencia transferencia = transferencias.bloquear(empresaId, transferenciaId)
                .filter(t -> Boolean.TRUE.equals(t.getActivo()))
                .orElseThrow(() -> new EntidadNoEncontradaException("Transferencia", transferenciaId));
        String actual = transferencia.getEstadoTransferencia().getCodigo();
        if (!validador.esTransicionValida(EstadoTransferenciaCodigo.valueOf(actual),
                EstadoTransferenciaCodigo.CIERRE_FORZADO)) {
            throw new EstadoTransferenciaException(actual, EstadoTransferenciaCodigo.CIERRE_FORZADO.getCodigo());
        }
        List<TransferenciaContenedor> pendientes = transferencia.getContenedores().stream()
                .filter(c -> pendiente(c).signum() > 0)
                .sorted(Comparator.comparing(c -> c.getContenedor().getId()))
                .toList();
        if (pendientes.isEmpty()) {
            throw new OperacionInvalidaException("La transferencia no tiene nada en transito");
        }
        // Mismo orden de candados que ajustes y picking: contenedores y después productos.
        pendientes.forEach(c -> contenedores.findByIdForUpdate(empresaId, c.getContenedor().getId()));
        costeo.bloquear(empresaId, pendientes.stream().map(c -> c.getContenedor().getProductoId()).toList());

        Ajuste ajuste = ajustes.save(Ajuste.builder()
                .empresa(transferencia.getEmpresa())
                .numeroAjuste(barcodes.generarBarcode(empresaId, "AJU"))
                .bodega(transferencia.getBodegaOrigen())
                .tipoAjuste(tiposAjuste.findByCodigo("FALTANTE_TRANSFERENCIA")
                        .orElseThrow(() -> new OperacionInvalidaException("Tipo de ajuste no encontrado")))
                .motivo(request.motivo())
                .motivoAjuste(motivos.exigir(empresaId, request.motivoAjusteId()))
                .tipoReferencia(TipoReferencia.TRANSFERENCIA)
                .referenciaId(transferencia.getId())
                .build());

        for (TransferenciaContenedor enTransito : pendientes) {
            ajuste.getLineas().add(registrarFaltante(transferencia, ajuste, enTransito, request.motivo()));
        }

        transferencia.setEstadoTransferencia(estadosTransferencia
                .findByCodigo(EstadoTransferenciaCodigo.CIERRE_FORZADO.getCodigo())
                .orElseThrow(() -> new OperacionInvalidaException("Estado transferencia no encontrado")));
        transferencia.setMotivoCierre(request.motivo());
        transferencia.setFechaCierre(OffsetDateTime.now());
        transferencia.setAjusteCierreId(ajustes.save(ajuste).getId());
        log.info("Transferencia {} cerrada con {} faltantes",
                transferencia.getNumeroTransferencia(), pendientes.size());
        return mapper.toResponse(transferencias.save(transferencia));
    }

    private static BigDecimal pendiente(TransferenciaContenedor c) {
        return c.getCantidad().subtract(c.getCantidadRecibida());
    }

    /** El faltante vuelve del transito al contenedor y sale como ajuste, para que el kardex lo muestre. */
    private AjusteLinea registrarFaltante(Transferencia transferencia, Ajuste ajuste,
                                          TransferenciaContenedor enTransito, String motivo) {
        Contenedor contenedor = contenedores
                .findByIdForUpdate(transferencia.getEmpresa().getId(), enTransito.getContenedor().getId()).orElseThrow();
        BigDecimal faltante = pendiente(enTransito);
        String comentario = "Cierre forzado " + transferencia.getNumeroTransferencia() + ": " + motivo;
        operaciones.crearOperacion(contenedor, TipoOperacionCodigo.ENTRADA_TRANSFERENCIA, faltante, comentario,
                TipoReferencia.TRANSFERENCIA, transferencia.getId(), enTransito.getId());
        BigDecimal antes = stock.obtenerStockContenedor(contenedor.getId());
        Operacion salida = operaciones.crearOperacion(contenedor, TipoOperacionCodigo.AJUSTE_NEGATIVO, faltante,
                comentario, TipoReferencia.TRANSFERENCIA, transferencia.getId(), enTransito.getId());
        BigDecimal despues = antes.subtract(faltante);

        if (despues.signum() == 0
                && EstadoContenedorCodigo.EN_TRANSITO.getCodigo().equals(contenedor.getEstado().getCodigo())
                && transferencias.contarOtrosTransitos(contenedor.getId(), transferencia.getId()) == 0) {
            contenedor.setEstado(estadosContenedor.findByCodigo(EstadoContenedorCodigo.AGOTADO.getCodigo())
                    .orElseThrow(() -> new OperacionInvalidaException("Estado AGOTADO no encontrado")));
        }
        return AjusteLinea.builder()
                .ajuste(ajuste)
                .contenedor(contenedor)
                .cantidadAnterior(antes)
                .cantidadNueva(despues)
                .cantidadAjuste(faltante.negate())
                .operacion(salida)
                .build();
    }
}
