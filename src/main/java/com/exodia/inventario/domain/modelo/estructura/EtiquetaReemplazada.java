package com.exodia.inventario.domain.modelo.estructura;

import com.exodia.inventario.domain.base.EntidadBase;
import com.exodia.inventario.domain.enums.MotivoReemplazo;
import com.exodia.inventario.domain.enums.TipoEtiquetado;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Entity
@Table(name = "inv_etiquetas_reemplazadas")
@jakarta.persistence.EntityListeners(org.springframework.data.jpa.domain.support.AuditingEntityListener.class)
public class EtiquetaReemplazada extends EntidadBase {

    private static final long serialVersionUID = 1L;

    @Column(name = "empresa_id", nullable = false)
    private Long empresaId;

    @Enumerated(EnumType.STRING)
    @Column(name = "tipo", nullable = false, length = 10)
    private TipoEtiquetado tipo;

    @Column(name = "referencia_id", nullable = false)
    private Long referenciaId;

    @Column(name = "codigo_anterior", nullable = false, length = 100)
    private String codigoAnterior;

    @Column(name = "codigo_nuevo", length = 100)
    private String codigoNuevo;

    @Enumerated(EnumType.STRING)
    @Column(name = "motivo", nullable = false, length = 20)
    private MotivoReemplazo motivo;

    @Column(name = "comentarios", length = 500)
    private String comentarios;

    @Column(name = "creado_en", updatable = false, nullable = false)
    private OffsetDateTime creadoEn;

    @org.springframework.data.annotation.CreatedBy
    @Column(name = "creado_por")
    private Long creadoPor;

    @PrePersist
    protected void alCrear() {
        creadoEn = OffsetDateTime.now();
    }
}
