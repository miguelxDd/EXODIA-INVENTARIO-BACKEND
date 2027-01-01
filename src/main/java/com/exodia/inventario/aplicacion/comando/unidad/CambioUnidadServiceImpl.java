package com.exodia.inventario.aplicacion.comando.unidad;

import com.exodia.inventario.aplicacion.comando.costeo.CosteoService;
import com.exodia.inventario.aplicacion.consulta.Rotulos;
import com.exodia.inventario.domain.enums.EstadoCambioUnidad;
import com.exodia.inventario.domain.modelo.catalogo.Unidad;
import com.exodia.inventario.domain.modelo.contenedor.Contenedor;
import com.exodia.inventario.domain.servicio.ReglaBloqueoCambio;
import com.exodia.inventario.domain.vo.BloqueoCambio;
import com.exodia.inventario.domain.vo.Equivalencia;
import com.exodia.inventario.domain.vo.MedidaUnidad;
import com.exodia.inventario.exception.CambioUnidadConflictoException;
import com.exodia.inventario.exception.EntidadNoEncontradaException;
import com.exodia.inventario.exception.OperacionInvalidaException;
import com.exodia.inventario.interfaz.dto.request.CrearCambioUnidadRequest;
import com.exodia.inventario.interfaz.dto.response.CambioUnidadResponse;
import com.exodia.inventario.interfaz.dto.response.ResumenCambioUnidadResponse;
import com.exodia.inventario.repository.contenedor.ContenedorRepository;
import com.exodia.inventario.repository.costeo.CostoRepository;
import com.exodia.inventario.repository.unidad.CambioUnidadRepository;
import com.exodia.inventario.repository.unidad.CambioUnidadRepository.CambioUnidad;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.AuditorAware;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class CambioUnidadServiceImpl implements CambioUnidadService {

    private final com.exodia.inventario.repository.consignacion.ConsignacionRepository consignaciones;
    private final CambioUnidadRepository cambios;
    private final List<ReglaBloqueoCambio> reglas;
    private final PlanificadorCambioUnidad planificador;
    private final EjecutorCambioUnidad ejecutor;
    private final ContenedorRepository contenedores;
    private final CostoRepository costos;
    private final CosteoService costeo;
    private final LocalizadorUnidad unidades;
    private final Rotulos rotulos;
    private final AdministracionUnidades administracion;
    private final AuditorAware<Long> auditor;
    private final ObjectMapper json;

    @Override
    @Transactional
    public CambioUnidadResponse simular(Long empresaId, CrearCambioUnidadRequest request) {
        var datos = datos(empresaId, request);
        var plan = planificador.planificar(datos,
                contenedores.findByEmpresaIdAndProductoIdOrderById(empresaId, datos.productoId()));
        return new CambioUnidadResponse(null, null, null, bloqueos(datos, plan), plan.resumen());
    }

    @Override
    @Transactional
    public CambioUnidadResponse preparar(Long empresaId, UUID cambioId, CrearCambioUnidadRequest request) {
        String huella = huella(request);
        var previo = cambios.buscar(empresaId, cambioId);
        if (previo.isPresent()) {
            return repetido(previo.get(), huella);
        }
        var datos = datos(empresaId, request);
        cambios.bloquearProducto(empresaId, datos.productoId());
        previo = cambios.buscar(empresaId, cambioId);
        if (previo.isPresent()) {
            return repetido(previo.get(), huella);
        }
        var plan = planificador.planificar(datos,
                contenedores.findByEmpresaIdAndProductoIdOrderById(empresaId, datos.productoId()));
        var bloqueos = bloqueos(datos, plan);
        if (!bloqueos.isEmpty()) {
            return new CambioUnidadResponse(cambioId, EstadoCambioUnidad.RECHAZADO.name(), null, bloqueos,
                    plan.resumen());
        }
        cambios.insertar(new CambioUnidadRepository.Nuevo(empresaId, cambioId, datos.productoId(),
                datos.unidadAnteriorId(), datos.unidadNuevaId(), datos.factor(), datos.decimales(), huella, escribir(plan.resumen()), usuario()));
        log.info("Cambio de unidad {} preparado en la empresa {}", cambioId, empresaId);
        return new CambioUnidadResponse(cambioId, EstadoCambioUnidad.BLOQUEADO.name(), null, List.of(),
                plan.resumen());
    }

    @Override
    @Transactional
    public CambioUnidadResponse aplicar(Long empresaId, UUID cambioId) {
        CambioUnidad cambio = paraActualizar(empresaId, cambioId);
        if (cambio.estado() == EstadoCambioUnidad.APLICADO || cambio.estado() == EstadoCambioUnidad.FINALIZADO) {
            return respuesta(cambio);
        }
        if (cambio.estado() != EstadoCambioUnidad.BLOQUEADO) {
            throw new CambioUnidadConflictoException("El cambio de unidad fue liberado sin aplicarse");
        }
        cambios.bloquearProducto(empresaId, cambio.productoId());
        List<Contenedor> delProducto = contenedores.bloquearDelProducto(empresaId, cambio.productoId());
        costeo.bloquear(empresaId, List.of(cambio.productoId()));

        var datos = new PlanificadorCambioUnidad.Datos(empresaId, cambio.productoId(), cambio.unidadAnteriorId(),
                cambio.unidadNuevaId(), cambio.factor(), cambio.decimales());
        var plan = planificador.planificar(datos, delProducto);
        var bloqueos = revisar(datos, plan);
        if (!bloqueos.isEmpty()) {
            throw new CambioUnidadConflictoException("El cambio de unidad está bloqueado: "
                    + bloqueos.stream().map(BloqueoCambio::mensaje).collect(Collectors.joining("; ")));
        }
        long consecutivo = cambios.siguienteConsecutivo(empresaId);
        cambio = cambio.conNumero("CU-%06d".formatted(consecutivo));
        cambios.numerar(cambio.id(), consecutivo, cambio.numero());
        ejecutor.ejecutar(empresaId, cambio, plan, unidad(empresaId, cambio.unidadNuevaId()), usuario());
        cambios.cambiarEstado(cambio.id(), EstadoCambioUnidad.APLICADO, escribir(plan.resumen()), usuario());
        log.info("Cambio de unidad {} aplicado en la empresa {}", cambio.numero(), empresaId);
        return new CambioUnidadResponse(cambioId, EstadoCambioUnidad.APLICADO.name(), cambio.numero(), List.of(),
                plan.resumen());
    }

    @Override
    @Transactional
    public CambioUnidadResponse finalizar(Long empresaId, UUID cambioId) {
        CambioUnidad cambio = paraActualizar(empresaId, cambioId);
        if (cambio.estado() == EstadoCambioUnidad.APLICADO) {
            cambios.cambiarEstado(cambio.id(), EstadoCambioUnidad.FINALIZADO, null, usuario());
        } else if (cambio.estado() != EstadoCambioUnidad.FINALIZADO) {
            throw new CambioUnidadConflictoException("Solo se finaliza un cambio aplicado; este está "
                    + cambio.estado());
        }
        return consultar(empresaId, cambioId);
    }

    @Override
    @Transactional
    public Optional<CambioUnidadResponse> liberar(Long empresaId, UUID cambioId) {
        var cambio = cambios.buscarParaActualizar(empresaId, cambioId);
        if (cambio.isEmpty()) {
            return Optional.empty();
        }
        var actual = cambio.get();
        if (actual.estado() == EstadoCambioUnidad.APLICADO || actual.estado() == EstadoCambioUnidad.FINALIZADO) {
            throw new CambioUnidadConflictoException("El cambio " + actual.numero() + " ya se aplicó");
        }
        cambios.cambiarEstado(actual.id(), EstadoCambioUnidad.LIBERADO, null, usuario());
        return Optional.of(consultar(empresaId, cambioId));
    }

    @Override
    @Transactional(readOnly = true)
    public CambioUnidadResponse consultar(Long empresaId, UUID cambioId) {
        return respuesta(cambios.buscar(empresaId, cambioId).orElseThrow(CambioUnidadServiceImpl::inexistente));
    }

    private CambioUnidad paraActualizar(Long empresaId, UUID cambioId) {
        return cambios.buscarParaActualizar(empresaId, cambioId)
                .orElseThrow(CambioUnidadServiceImpl::inexistente);
    }

    private static EntidadNoEncontradaException inexistente() {
        return new EntidadNoEncontradaException("Cambio de unidad", "solicitado");
    }

    private CambioUnidadResponse repetido(CambioUnidad previo, String huella) {
        if (!previo.huella().equals(huella)) {
            throw new CambioUnidadConflictoException("El cambio de unidad se creó con otros datos");
        }
        return respuesta(previo);
    }

    private CambioUnidadResponse respuesta(CambioUnidad cambio) {
        try {
            return new CambioUnidadResponse(cambio.cambioId(), cambio.estado().name(), cambio.numero(), List.of(),
                    json.readValue(cambio.resultado(), ResumenCambioUnidadResponse.class));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("No se pudo leer el resultado del cambio", e);
        }
    }

    private List<BloqueoCambio> revisar(PlanificadorCambioUnidad.Datos datos, PlanCambioUnidad plan) {
        var bloqueos = new ArrayList<BloqueoCambio>();
        reglas.forEach(r -> bloqueos.addAll(r.revisar(datos.empresaId(), datos.productoId())));
        bloqueos.addAll(plan.bloqueos());
        if (consignaciones.pendiente(datos.empresaId(), datos.productoId())) {
            bloqueos.add(new BloqueoCambio("CONSIGNACION_PENDIENTE", "Consignación",
                    "Hay existencia en consignación o consumos sin liquidar del producto"));
        }
        if (administracion.enCatalogo()) {
            cambios.reglasSinMigrar(datos.empresaId(), datos.productoId(), datos.unidadAnteriorId())
                    .forEach(par -> bloqueos.add(new BloqueoCambio("EQUIVALENCIAS_SIN_MIGRAR", par,
                            "La equivalencia " + par + " aún no está en Catálogo: impórtala antes del cambio")));
        }
        costos.unidadBase(datos.empresaId(), datos.productoId())
                .filter(base -> base != datos.unidadAnteriorId())
                .ifPresent(base -> {
                    String unidad = rotulos.unidad(datos.empresaId(), base);
                    bloqueos.add(new BloqueoCambio("UNIDAD_BASE_DISTINTA", unidad, "En Inventario la unidad base es "
                            + unidad + ", no la anterior del cambio"));
                });
        return bloqueos;
    }

    private List<BloqueoCambio> bloqueos(PlanificadorCambioUnidad.Datos datos, PlanCambioUnidad plan) {
        var bloqueos = new ArrayList<BloqueoCambio>();
        cambios.cambioActivo(datos.empresaId(), datos.productoId()).ifPresent(numero -> bloqueos.add(
                new BloqueoCambio("CAMBIO_ACTIVO", numero, "Hay un cambio de unidad abierto (" + numero + ")")));
        bloqueos.addAll(revisar(datos, plan));
        if (bloqueos.isEmpty()) {
            return bloqueos;
        }
        return rotulos.ficha(datos.empresaId(), datos.productoId())
                .map(ficha -> bloqueos.stream()
                        .map(b -> new BloqueoCambio(b.codigo(), b.referencia(), ficha + ": " + b.mensaje()))
                        .toList())
                .orElse(bloqueos);
    }

    private PlanificadorCambioUnidad.Datos datos(Long empresaId, CrearCambioUnidadRequest request) {
        Unidad anterior = unidad(empresaId, request.unidadAnterior().id());
        Unidad nueva = unidad(empresaId, request.unidadNueva().id());
        if (anterior.getId().equals(nueva.getId())) {
            throw new OperacionInvalidaException("La unidad nueva debe ser distinta de la anterior");
        }
        Integer decimales = request.unidadNueva().decimales();
        return new PlanificadorCambioUnidad.Datos(empresaId, request.productoId(), anterior.getId(), nueva.getId(),
                factor(request, anterior, nueva), decimales != null ? decimales : Math.min(nueva.getDecimales(), 6));
    }

    /** Entre unidades de una misma magnitud manda el cociente de referencias, no el factor redondeado. */
    private static Equivalencia factor(CrearCambioUnidadRequest request, Unidad anterior, Unidad nueva) {
        var de = new MedidaUnidad(anterior.getMagnitud(), anterior.getFactorReferencia());
        var a = new MedidaUnidad(nueva.getMagnitud(), nueva.getFactorReferencia());
        if (!de.comparableCon(a)) {
            return new Equivalencia(request.factor(), BigDecimal.ONE);
        }
        BigDecimal numerador = request.unidadAnterior().factorReferencia();
        BigDecimal denominador = request.unidadNueva().factorReferencia();
        return new Equivalencia(numerador != null ? numerador : de.factorReferencia(),
                denominador != null ? denominador : a.factorReferencia());
    }

    private Unidad unidad(Long empresaId, Long unidadId) {
        return unidades.buscar(empresaId, unidadId)
                .filter(u -> u.getEmpresa().getId().equals(empresaId))
                .orElseThrow(() -> new EntidadNoEncontradaException("Unidad", "solicitada"));
    }

    private Long usuario() {
        return auditor.getCurrentAuditor().orElse(null);
    }

    private String escribir(ResumenCambioUnidadResponse resumen) {
        try {
            return json.writeValueAsString(resumen);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("No se pudo guardar el resultado del cambio", e);
        }
    }

    private String huella(CrearCambioUnidadRequest request) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(json.writeValueAsString(request).getBytes(StandardCharsets.UTF_8)));
        } catch (JsonProcessingException | NoSuchAlgorithmException e) {
            throw new IllegalStateException("No se pudo calcular la huella del cambio", e);
        }
    }
}
