package com.exodia.inventario.domain.modelo.picking;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

import com.exodia.inventario.domain.base.EntidadBase;
import com.exodia.inventario.domain.modelo.catalogo.Unidad;
import com.exodia.inventario.domain.modelo.contenedor.Contenedor;
import com.exodia.inventario.domain.modelo.contenedor.Operacion;

import jakarta.persistence.Column;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Entity
@Table(name = "inv_picking_lineas")
public class PickingLinea extends EntidadBase {

    private static final long serialVersionUID = 1L;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "orden_picking_id", nullable = false)
    private OrdenPicking ordenPicking;

    @Column(name = "producto_id", nullable = false)
    private Long productoId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "unidad_id", nullable = false)
    private Unidad unidad;

    @Column(name = "cantidad_solicitada", nullable = false, precision = 18, scale = 6)
    private BigDecimal cantidadSolicitada;

    @Column(name = "cantidad_pickeada", precision = 18, scale = 6)
    @Builder.Default
    private BigDecimal cantidadPickeada = BigDecimal.ZERO;

    @Column(name = "contenedor_solicitado_id")
    private Long contenedorId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "contenedor_id")
    private Contenedor contenedor;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "operacion_id")
    private Operacion operacion;

    @OneToMany(mappedBy = "pickingLinea", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("creadoEn ASC, id ASC")
    @Builder.Default
    private List<PickingLineaAsignacion> asignaciones = new ArrayList<>();

    @Column(name = "creado_en", updatable = false)
    private OffsetDateTime creadoEn;

    public BigDecimal getCantidadPendiente() {
        BigDecimal surtida = cantidadPickeada != null ? cantidadPickeada : BigDecimal.ZERO;
        return cantidadSolicitada.subtract(surtida).max(BigDecimal.ZERO);
    }

    @PrePersist
    protected void onCreate() {
        this.creadoEn = OffsetDateTime.now();
    }
}
