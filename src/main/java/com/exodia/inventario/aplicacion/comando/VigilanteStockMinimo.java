package com.exodia.inventario.aplicacion.comando;

import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.Comparator;
import java.util.Set;
import java.util.TreeSet;

/** Revisa los mínimos al confirmar, con el efecto neto de todos los movimientos de la transacción. */
@Component
@RequiredArgsConstructor
public class VigilanteStockMinimo {

    private final RecalculoMaximoMinimo recalculo;
    private final EntityManager entidades;

    private record Saldo(long empresaId, long bodegaId, long productoId) {}

    // Mismo orden que el bloqueo de reglas, para que dos transacciones no se crucen.
    private static final Comparator<Saldo> ORDEN = Comparator.comparingLong(Saldo::empresaId)
            .thenComparingLong(Saldo::bodegaId).thenComparingLong(Saldo::productoId);

    public void anotar(Long empresaId, Long bodegaId, Long productoId) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) return;
        @SuppressWarnings("unchecked")
        var tocados = (Set<Saldo>) TransactionSynchronizationManager.getResource(this);
        if (tocados == null) {
            tocados = new TreeSet<>(ORDEN);
            TransactionSynchronizationManager.bindResource(this, tocados);
            TransactionSynchronizationManager.registerSynchronization(new AlConfirmar(tocados));
        }
        tocados.add(new Saldo(empresaId, bodegaId, productoId));
    }

    private final class AlConfirmar implements TransactionSynchronization {
        private final Set<Saldo> tocados;

        private AlConfirmar(Set<Saldo> tocados) {
            this.tocados = tocados;
        }

        @Override
        public void suspend() {
            TransactionSynchronizationManager.unbindResource(VigilanteStockMinimo.this);
        }

        @Override
        public void resume() {
            TransactionSynchronizationManager.bindResource(VigilanteStockMinimo.this, tocados);
        }

        @Override
        public void beforeCommit(boolean soloLectura) {
            entidades.flush();
            tocados.forEach(s -> recalculo.recalcular(s.empresaId(), s.bodegaId(), s.productoId()));
        }

        @Override
        public void afterCompletion(int estado) {
            TransactionSynchronizationManager.unbindResourceIfPossible(VigilanteStockMinimo.this);
        }
    }
}
