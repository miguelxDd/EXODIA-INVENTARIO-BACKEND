package com.exodia.inventario.aplicacion.comando;

import com.exodia.inventario.aplicacion.consulta.LecturaQueryService;
import com.exodia.inventario.domain.enums.TipoLectura;
import com.exodia.inventario.domain.enums.TipoNodo;
import com.exodia.inventario.domain.servicio.CodigosImpresos;
import com.exodia.inventario.exception.EstructuraConflictoException;
import com.exodia.inventario.interfaz.dto.response.LecturaResponse;
import com.exodia.inventario.repository.estructura.NodoEstructuraRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.Set;

/** Reutiliza la cadena de lecturas para que un código impreso identifique una sola cosa en la empresa. */
@Component
@RequiredArgsConstructor
public class VerificadorCodigoLibre {

    private static final Set<TipoLectura> TIPOS_NODO = EnumSet.copyOf(
            Arrays.stream(TipoNodo.values()).map(TipoNodo::getLectura).toList());

    private final LecturaQueryService lecturas;
    private final NodoEstructuraRepository nodoRepository;
    private final HistorialEtiquetas historial;

    private static final Set<TipoLectura> TIPOS_DERIVADOS = EnumSet.of(TipoLectura.BODEGA, TipoLectura.LOTE);

    public void exigirLibreParaBodega(Long empresaId, String codigoBodega) {
        String codigo = CodigosImpresos.bodega(codigoBodega);
        lecturas.buscar(empresaId, codigo).ifPresent(l -> ocupado(codigo, l));
    }

    public void exigirLibreParaNodo(Long empresaId, String codigoBarras, Long nodoPropioId) {
        exigirNoReemplazado(empresaId, codigoBarras);
        lecturas.buscar(empresaId, codigoBarras)
                .filter(l -> !(TIPOS_NODO.contains(l.tipo()) && l.id().equals(nodoPropioId)))
                .ifPresent(l -> ocupado(codigoBarras, l));
        nodoRepository.findByEmpresaIdAndCodigoBarras(empresaId, codigoBarras)
                .filter(n -> !n.getId().equals(nodoPropioId))
                .ifPresent(n -> {
                    throw new EstructuraConflictoException("El código " + codigoBarras + " pertenece al nodo " + n.getCodigo()
                            + (Boolean.TRUE.equals(n.getActivo()) ? "" : " (inactivo)"));
                });
    }

    public void exigirLibreParaContenedor(Long empresaId, String codigo) {
        exigirNoReemplazado(empresaId, codigo);
        lecturas.buscar(empresaId, codigo).ifPresent(l -> ocupado(codigo, l));
        nodoRepository.findByEmpresaIdAndCodigoBarras(empresaId, codigo)
                .ifPresent(n -> {
                    throw new EstructuraConflictoException("El código " + codigo + " pertenece a un nodo");
                });
    }

    /** Las ubicaciones solo repiten códigos entre bodegas; no pueden usar uno de nodo, bodega o lote. */
    public void exigirQueNoSeaDeNodo(Long empresaId, String codigo) {
        if (codigo == null || codigo.isBlank()) {
            return;
        }
        lecturas.buscar(empresaId, codigo)
                .filter(l -> TIPOS_NODO.contains(l.tipo()) || TIPOS_DERIVADOS.contains(l.tipo()))
                .ifPresent(l -> ocupado(codigo, l));
    }

    public void exigirNoReemplazado(Long empresaId, String codigo) {
        historial.reemplazo(empresaId, codigo).ifPresent(r -> {
            throw new EstructuraConflictoException("El código " + codigo + " es de una etiqueta reemplazada");
        });
    }

    /** Ni lecturas, ni nodos, ni ubicaciones lo usan. */
    public boolean libre(Long empresaId, String codigo) {
        return lecturas.buscar(empresaId, codigo).isEmpty()
                && nodoRepository.findByEmpresaIdAndCodigoBarras(empresaId, codigo).isEmpty();
    }

    private void ocupado(String codigo, LecturaResponse existente) {
        throw new EstructuraConflictoException("El código " + codigo + " ya identifica a "
                + existente.tipo().name().toLowerCase() + " " + existente.descripcion());
    }
}
