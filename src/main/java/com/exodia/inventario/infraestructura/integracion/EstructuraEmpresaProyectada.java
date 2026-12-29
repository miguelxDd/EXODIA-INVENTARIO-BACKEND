package com.exodia.inventario.infraestructura.integracion;

import com.exodia.inventario.domain.vo.Sucursal;
import com.exodia.inventario.exception.EstructuraNoDisponibleException;
import com.exodia.inventario.exception.SucursalNoActivaException;
import com.exodia.inventario.repository.integracion.SucursalProyeccionRepository;
import com.exodia.inventario.repository.integracion.SucursalProyeccionRepository.Fila;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Component
public class EstructuraEmpresaProyectada implements EstructuraEmpresa {

    private final SucursalProyeccionRepository proyeccion;
    private final CanalEstructura canal;
    private final Duration vigencia;
    private final TransactionTemplate aparte;

    public EstructuraEmpresaProyectada(SucursalProyeccionRepository proyeccion, CanalEstructura canal,
                                       @Value("${exodia.estructura.vigencia:5m}") Duration vigencia,
                                       PlatformTransactionManager transacciones) {
        this.proyeccion = proyeccion;
        this.canal = canal;
        this.vigencia = vigencia;
        // Lo aprendido se conserva aunque la petición sea de solo lectura o termine en error.
        this.aparte = new TransactionTemplate(transacciones);
        this.aparte.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    @Override
    public Vista vista(long empresaId, Set<Long> sucursalIds) {
        var filas = proyeccion.listar(empresaId, vigencia);
        if (caducadas(filas, sucursalIds)) {
            try {
                var recibidas = canal.sucursales(empresaId);
                // Se relee en la misma transacción: una consulta REPEATABLE_READ no vería lo recién guardado.
                filas = aparte.execute(t -> {
                    recibidas.forEach(s -> proyeccion.guardar(empresaId, s));
                    return proyeccion.listar(empresaId, vigencia);
                });
            } catch (RuntimeException e) {
                log.warn("Sin canal de estructura para la empresa {}: se usa la proyección ({})",
                        empresaId, e.getMessage());
            }
        }
        var porId = filas.stream().map(Fila::sucursal).collect(Collectors.toMap(Sucursal::id, Function.identity()));
        return new Vista(porId.values().stream().filter(Sucursal::esCasaMatriz).findFirst(), Map.copyOf(porId));
    }

    @Override
    public Sucursal casaMatriz(long empresaId) {
        return vista(empresaId, Set.of()).casaMatriz().orElseThrow(EstructuraNoDisponibleException::new);
    }

    @Override
    public Sucursal exigirActiva(long empresaId, long sucursalId) {
        Sucursal sucursal = actual(empresaId, sucursalId).orElseThrow(SucursalNoActivaException::inexistente);
        if (!sucursal.activa()) throw SucursalNoActivaException.inactiva(sucursal.nombre());
        return sucursal;
    }

    private Optional<Sucursal> actual(long empresaId, long sucursalId) {
        try {
            var respuesta = canal.sucursal(empresaId, sucursalId);
            respuesta.ifPresent(s -> guardar(empresaId, List.of(s)));
            return respuesta;
        } catch (RuntimeException e) {
            log.warn("Sin canal de estructura para la empresa {}: se valida con la proyección ({})",
                    empresaId, e.getMessage());
            return Optional.of(proyeccion.listar(empresaId, vigencia).stream().map(Fila::sucursal)
                    .filter(s -> s.id() == sucursalId).findFirst()
                    .orElseThrow(EstructuraNoDisponibleException::new));
        }
    }

    private boolean caducadas(List<Fila> filas, Set<Long> sucursalIds) {
        if (filas.stream().noneMatch(f -> f.sucursal().esCasaMatriz() && f.vigente())) return true;
        var vigentes = filas.stream().filter(Fila::vigente).map(f -> f.sucursal().id()).collect(Collectors.toSet());
        return !vigentes.containsAll(sucursalIds);
    }

    private void guardar(long empresaId, List<Sucursal> sucursales) {
        aparte.executeWithoutResult(t -> sucursales.forEach(s -> proyeccion.guardar(empresaId, s)));
    }
}
