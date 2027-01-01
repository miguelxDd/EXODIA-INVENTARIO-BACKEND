package com.exodia.inventario.domain.modelo.ajuste;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

import com.exodia.inventario.domain.base.EntidadAuditable;
import com.exodia.inventario.domain.enums.EstadoAjuste;
import com.exodia.inventario.domain.enums.TipoReferencia;
import com.exodia.inventario.domain.modelo.catalogo.Bodega;
import com.exodia.inventario.domain.modelo.catalogo.Empresa;
import com.exodia.inventario.domain.modelo.catalogo.TipoAjuste;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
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
@Table(name = "inv_ajustes")
public class Ajuste extends EntidadAuditable {

    private static final long serialVersionUID = 1L;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "empresa_id", nullable = false)
    private Empresa empresa;

    @Column(name = "numero_ajuste", nullable = false, length = 50)
    private String numeroAjuste;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "bodega_id", nullable = false)
    private Bodega bodega;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tipo_ajuste_id", nullable = false)
    private TipoAjuste tipoAjuste;

    @Column(name = "motivo", columnDefinition = "TEXT")
    private String motivo;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "motivo_ajuste_id")
    private MotivoAjuste motivoAjuste;

    @Enumerated(EnumType.STRING)
    @Column(name = "estado", nullable = false, length = 20)
    @Builder.Default
    private EstadoAjuste estado = EstadoAjuste.APLICADO;

    @Column(name = "solicitado_por")
    private Long solicitadoPor;

    @Column(name = "resuelto_por")
    private Long resueltoPor;

    @Column(name = "resuelto_en")
    private OffsetDateTime resueltoEn;

    @Column(name = "motivo_rechazo", length = 500)
    private String motivoRechazo;

    @Enumerated(EnumType.STRING)
    @Column(name = "tipo_referencia", length = 50)
    private TipoReferencia tipoReferencia;

    @Column(name = "referencia_id")
    private Long referenciaId;

    @OneToMany(mappedBy = "ajuste", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<AjusteLinea> lineas = new ArrayList<>();
    @Column(name = "nota_aprobacion", length = 100)
    private String notaAprobacion;
}
