package com.exodia.inventario.aplicacion.comando;

import com.exodia.inventario.aplicacion.consulta.Rotulos;
import java.util.Set;
import com.exodia.inventario.aplicacion.comando.costeo.CosteoService;
import com.exodia.inventario.aplicacion.comando.costeo.RelojInventario;
import com.exodia.inventario.exception.CierreConflictoException;
import com.exodia.inventario.exception.EntidadNoEncontradaException;
import com.exodia.inventario.exception.OperacionInvalidaException;
import com.exodia.inventario.interfaz.dto.request.CrearCierreRequest;
import com.exodia.inventario.interfaz.dto.response.CierreResponse;
import com.exodia.inventario.interfaz.mapper.CierreMapper;
import com.exodia.inventario.repository.costeo.CierreRepository;
import com.exodia.inventario.repository.costeo.ExistenciasFechaRepository;
import com.exodia.inventario.repository.projection.ExistenciaCorte;
import com.exodia.inventario.repository.projection.TramoConsulta;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.AuditorAware;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CierreInventarioService {

    private static final int DIAS_DE_CONTEO = 31;
    private static final BigDecimal RESIDUO = new BigDecimal("0.000001");

    private final CierreRepository cierres;
    private final ExistenciasFechaRepository existencias;
    private final CosteoService costeo;
    private final RelojInventario reloj;
    private final AuditorAware<Long> auditor;
    private final CierreMapper mapper;
    private final Rotulos rotulos;

    private record Clave(long productoId, long bodegaId) implements Comparable<Clave> {
        @Override
        public int compareTo(Clave o) {
            return productoId != o.productoId ? Long.compare(productoId, o.productoId)
                    : Long.compare(bodegaId, o.bodegaId);
        }
    }

    @Transactional
    public CierreResponse crear(Long empresaId, CrearCierreRequest request) {
        LocalDate corte = request.fechaCorte();
        if (corte.getYear() != request.ejercicio() || corte.isAfter(reloj.hoy())) {
            throw new OperacionInvalidaException("La fecha de corte debe ser del ejercicio y no futura");
        }
        var conteoIds = new LinkedHashSet<>(request.conteoIds());
        costeo.bloquear(empresaId, cierres.productosConCosto(empresaId));
        if (cierres.existeEjercicio(empresaId, request.ejercicio())) {
            throw new CierreConflictoException("El ejercicio " + request.ejercicio() + " ya está cerrado");
        }
        conteoIds.forEach(id -> validarConteo(empresaId, id, corte));

        List<String> sinContar = cierres.sinContar(empresaId, corte, conteoIds);
        if (!sinContar.isEmpty()) {
            throw new OperacionInvalidaException("Faltan " + sinContar.size() + " contenedores por contar: "
                    + String.join(", ", sinContar.subList(0, Math.min(10, sinContar.size()))));
        }

        Map<Clave, ExistenciaCorte> kardex = new TreeMap<>();
        existencias.porBodega(empresaId, corte, Set.of(), null)
                .forEach(e -> kardex.put(new Clave(e.productoId(), e.bodegaId()), e));
        Map<Clave, CierreRepository.Diferencia> diferencias = new TreeMap<>();
        cierres.diferencias(empresaId, corte, conteoIds)
                .forEach(d -> diferencias.put(new Clave(d.productoId(), d.bodegaId()), d));
        List<ExistenciaCorte> empresa = existencias.corte(empresaId, corte, Set.of(), null,
                new TramoConsulta(Integer.MAX_VALUE, 0));
        Map<Long, ExistenciaCorte> porProducto = empresa.stream()
                .collect(Collectors.toMap(ExistenciaCorte::productoId, e -> e));

        Map<Long, String> motivos = request.justificaciones() == null ? Map.of() : request.justificaciones().stream()
                .collect(Collectors.toMap(CrearCierreRequest.Justificacion::productoId,
                        CrearCierreRequest.Justificacion::motivo, (a, b) -> a + "; " + b));
        var sinMotivo = diferencias.values().stream()
                .filter(d -> d.cantidad().abs().compareTo(RESIDUO) > 0 && !motivos.containsKey(d.productoId()))
                .map(CierreRepository.Diferencia::productoId).distinct().toList();
        if (!sinMotivo.isEmpty()) {
            throw new OperacionInvalidaException("Justifique las diferencias de: " + sinMotivo.stream().limit(10)
                    .map(id -> rotulos.producto(empresaId, id)).collect(Collectors.joining(", "))
                    + (sinMotivo.size() > 10 ? " y " + (sinMotivo.size() - 10) + " más" : ""));
        }

        var claves = new java.util.TreeSet<>(kardex.keySet());
        claves.addAll(diferencias.keySet());
        List<CierreRepository.Linea> lineas = new ArrayList<>();
        for (Clave clave : claves) {
            var existencia = kardex.get(clave);
            var diferencia = diferencias.get(clave);
            var referencia = existencia != null ? existencia : porProducto.get(clave.productoId());
            if (referencia == null && diferencia == null) continue;
            BigDecimal enKardex = existencia == null ? BigDecimal.ZERO : existencia.cantidad();
            BigDecimal total = diferencia == null ? BigDecimal.ZERO : diferencia.cantidad();
            BigDecimal contada = enKardex.add(diferencia == null ? BigDecimal.ZERO : diferencia.posterior())
                    .max(BigDecimal.ZERO);
            BigDecimal costo = referencia != null ? referencia.costoUnitario()
                    : diferencia.importe().divide(diferencia.cantidad(), 10, java.math.RoundingMode.HALF_UP);
            long unidad = referencia != null ? referencia.unidadId() : unidadDe(empresaId, clave.productoId());
            lineas.add(new CierreRepository.Linea(clave.productoId(), clave.bodegaId(), unidad, contada, enKardex,
                    total, costo, diferencia == null ? BigDecimal.ZERO : diferencia.importe(),
                    total.abs().compareTo(RESIDUO) > 0 ? motivos.get(clave.productoId()) : null));
        }
        empresa.stream().filter(e -> e.enTransito().abs().compareTo(RESIDUO) > 0).forEach(e ->
                lineas.add(new CierreRepository.Linea(e.productoId(), null, e.unidadId(), e.enTransito(),
                        e.enTransito(), BigDecimal.ZERO, e.costoUnitario(), BigDecimal.ZERO, "En tránsito")));

        long id = cierres.insertar(empresaId, request.ejercicio(), corte, request.comentarios(),
                auditor.getCurrentAuditor().orElse(null), conteoIds, lineas);
        return obtener(empresaId, id);
    }

    @Transactional(readOnly = true)
    public CierreResponse obtener(Long empresaId, Long id) {
        var cierre = cierres.buscar(empresaId, id)
                .orElseThrow(() -> new EntidadNoEncontradaException("Cierre", id));
        return mapper.toResponse(cierre, cierres.lineas(id));
    }

    @Transactional(readOnly = true)
    public List<CierreResponse> listar(Long empresaId) {
        return cierres.listar(empresaId).stream().map(c -> mapper.toResponse(c, null)).toList();
    }

    private void validarConteo(Long empresaId, Long id, LocalDate corte) {
        var conteo = cierres.conteo(empresaId, id)
                .orElseThrow(() -> new EntidadNoEncontradaException("ConteoFisico", id));
        if (!"APLICADO".equals(conteo.estado())) {
            throw new OperacionInvalidaException("El conteo " + conteo.numero() + " no está aplicado");
        }
        if (Math.abs(ChronoUnit.DAYS.between(corte, conteo.fecha())) > DIAS_DE_CONTEO) {
            throw new OperacionInvalidaException("El conteo " + conteo.numero() + " no es del cierre: se hizo el " + conteo.fecha());
        }
        cierres.cambioDeUnidadPosterior(empresaId, id, corte).ifPresent(numero -> {
            throw new OperacionInvalidaException("El conteo es anterior al cambio de unidad " + numero
                    + " y la fecha de corte es posterior: cuente de nuevo en la unidad vigente");
        });
        if (conteo.usado()) {
            throw new CierreConflictoException("El conteo " + conteo.numero() + " ya está en otro cierre");
        }
    }

    private long unidadDe(Long empresaId, long productoId) {
        return cierres.unidadBase(empresaId, productoId);
    }
}
