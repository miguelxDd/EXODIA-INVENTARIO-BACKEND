package com.exodia.inventario.aplicacion.comando;

import com.exodia.inventario.domain.enums.TipoNodo;
import com.exodia.inventario.domain.modelo.catalogo.Bodega;
import com.exodia.inventario.domain.modelo.estructura.NodoEstructura;
import com.exodia.inventario.domain.politica.EstrategiaCodigoEstructura;
import com.exodia.inventario.domain.politica.PoliticaJerarquiaEstructura;
import com.exodia.inventario.exception.EstructuraConflictoException;
import com.exodia.inventario.exception.OperacionInvalidaException;
import com.exodia.inventario.repository.estructura.NodoEstructuraRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/** Único punto que crea nodos: aplica la política de jerarquía, compone los códigos y evita choques. */
@Component
@RequiredArgsConstructor
public class FabricaNodos {

    private final NodoEstructuraRepository nodoRepository;
    private final PoliticaJerarquiaEstructura politica;
    private final EstrategiaCodigoEstructura estrategia;
    private final VerificadorCodigoLibre verificador;
    private final JdbcTemplate jdbc;

    /** Serializa el montaje de la estructura de una bodega hasta el fin de la transacción. */
    public void bloquear(Long bodegaId) {
        jdbc.query("SELECT pg_advisory_xact_lock(hashtextextended('inv_nodos:' || ?, 0))",
                rs -> { }, bodegaId.toString());
    }

    public String segmento(TipoNodo tipo, String valor) {
        try {
            return estrategia.segmento(tipo, valor);
        } catch (IllegalArgumentException e) {
            throw new OperacionInvalidaException(e.getMessage());
        }
    }

    public NodoEstructura crear(Bodega bodega, NodoEstructura padre, TipoNodo tipo, String segmento,
                                String nombre, String codigoBarras, Integer orden) {
        bloquear(bodega.getId());
        String codigo = estrategia.codigoCompleto(padre == null ? null : padre.getCodigo(), segmento);
        Long empresaId = bodega.getEmpresa().getId();
        if (nodoRepository.findByEmpresaIdAndBodegaIdAndCodigo(empresaId, bodega.getId(), codigo).isPresent()) {
            throw new EstructuraConflictoException("Ya existe un nodo con el código " + codigo + " en la bodega");
        }
        return guardar(bodega, padre, tipo, segmento, codigo, nombre, codigoBarras, orden);
    }

    public NodoEstructura obtenerOCrear(Bodega bodega, NodoEstructura padre, TipoNodo tipo, String segmento,
                                        String nombre) {
        bloquear(bodega.getId());
        String codigo = estrategia.codigoCompleto(padre == null ? null : padre.getCodigo(), segmento);
        return nodoRepository.findByEmpresaIdAndBodegaIdAndCodigo(bodega.getEmpresa().getId(), bodega.getId(), codigo)
                .map(existente -> reutilizar(existente, tipo))
                .orElseGet(() -> guardar(bodega, padre, tipo, segmento, codigo, nombre, null, null));
    }

    public String codigoDe(NodoEstructura padre, String segmento) {
        return estrategia.codigoCompleto(padre == null ? null : padre.getCodigo(), segmento);
    }

    private NodoEstructura reutilizar(NodoEstructura existente, TipoNodo tipo) {
        if (existente.getTipo() != tipo) {
            throw new EstructuraConflictoException("El código " + existente.getCodigo() + " ya es de un nodo "
                    + existente.getTipo().name().toLowerCase());
        }
        if (!Boolean.TRUE.equals(existente.getActivo())) {
            existente.setActivo(true);
            return nodoRepository.save(existente);
        }
        return existente;
    }

    private NodoEstructura guardar(Bodega bodega, NodoEstructura padre, TipoNodo tipo, String segmento,
                                   String codigo, String nombre, String codigoBarras, Integer orden) {
        TipoNodo tipoPadre = padre == null ? null : padre.getTipo();
        if (!politica.permite(tipoPadre, tipo)) {
            throw new OperacionInvalidaException(tipo.getEtiqueta() + " no puede colgar de "
                    + (tipoPadre == null ? "la raíz de la bodega" : tipoPadre.getEtiqueta().toLowerCase())
                    + "; admite: " + politica.hijosPermitidos(tipoPadre));
        }
        String barras = codigoBarras == null || codigoBarras.isBlank()
                ? estrategia.codigoBarras(bodega.getCodigo(), codigo) : codigoBarras.strip();
        verificador.exigirLibreParaNodo(bodega.getEmpresa().getId(), barras, null);
        return nodoRepository.save(NodoEstructura.builder()
                .empresa(bodega.getEmpresa()).bodega(bodega).padre(padre).tipo(tipo)
                .segmento(segmento).codigo(codigo)
                .nombre(nombre == null || nombre.isBlank() ? segmento : nombre.strip())
                .codigoBarras(barras).orden(orden == null ? 0 : orden)
                .build());
    }
}
