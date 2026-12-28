package com.exodia.inventario.domain.modelo.extension;

import com.exodia.inventario.domain.enums.MotivoMermaCodigo;
import com.exodia.inventario.domain.base.EntidadBase;
import com.exodia.inventario.domain.modelo.catalogo.Empresa;
import com.exodia.inventario.domain.modelo.contenedor.Contenedor;
import com.exodia.inventario.domain.modelo.contenedor.Operacion;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Entity
@Table(name = "inv_apartados_merma")
@jakarta.persistence.EntityListeners(org.springframework.data.jpa.domain.support.AuditingEntityListener.class)
public class ApartadoMerma extends EntidadBase {

    private static final long serialVersionUID = 1L;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "empresa_id", nullable = false)
    private Empresa empresa;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "contenedor_id", nullable = false)
    private Contenedor contenedor;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "contenedor_origen_id", nullable = false)
    private Contenedor contenedorOrigen;

    @Column(name = "cantidad", nullable = false, precision = 18, scale = 6)
    private BigDecimal cantidad;

    @Column(name = "cantidad_baja", nullable = false, precision = 18, scale = 6)
    @Builder.Default
    private BigDecimal cantidadBaja = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(name = "motivo_codigo", nullable = false, length = 40)
    private MotivoMermaCodigo motivoCodigo;

    @Column(name = "comentarios", columnDefinition = "TEXT")
    private String comentarios;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "operacion_salida_id")
    private Operacion operacionSalida;

    @Column(name = "creado_en", updatable = false, nullable = false)
    private OffsetDateTime creadoEn;

    @org.springframework.data.annotation.CreatedBy
    @Column(name = "creado_por")
    private Long creadoPor;

    public BigDecimal pendiente() {
        return cantidad.subtract(cantidadBaja);
    }

    @PrePersist
    protected void alCrear() {
        creadoEn = OffsetDateTime.now();
    }
}
