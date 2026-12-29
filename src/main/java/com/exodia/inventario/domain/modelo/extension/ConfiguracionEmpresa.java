package com.exodia.inventario.domain.modelo.extension;

import java.math.BigDecimal;

import com.exodia.inventario.domain.base.EntidadAuditable;
import com.exodia.inventario.domain.enums.ModoAprobacionAjuste;
import com.exodia.inventario.domain.modelo.catalogo.Empresa;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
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
@Table(name = "inv_configuracion_empresa", uniqueConstraints = {
        @UniqueConstraint(name = "uq_config_empresa", columnNames = {"empresa_id"})
})
public class ConfiguracionEmpresa extends EntidadAuditable {

    private static final long serialVersionUID = 1L;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "empresa_id", nullable = false)
    private Empresa empresa;

    @Column(name = "expiracion_reserva_horas", nullable = false)
    @Builder.Default
    private Integer expiracionReservaHoras = 48;

    @Column(name = "dias_alerta_vencimiento", nullable = false)
    @Builder.Default
    private Integer diasAlertaVencimiento = 90;

    @Column(name = "dias_alerta_critica", nullable = false)
    @Builder.Default
    private Integer diasAlertaCritica = 30;

    @Column(name = "vender_vencidos", nullable = false)
    @Builder.Default
    private Boolean venderVencidos = false;

    @Column(name = "barcode_prefijo", nullable = false, length = 20)
    @Builder.Default
    private String barcodePrefijo = "INV";

    @Column(name = "barcode_longitud_padding", nullable = false)
    @Builder.Default
    private Integer barcodeLongitudPadding = 8;

    @Column(name = "politica_salida", nullable = false, length = 20)
    @Builder.Default
    private String politicaSalida = "FEFO";

    @Column(name = "reusar_codigo", nullable = false)
    @Builder.Default
    private Boolean reusarCodigo = true;

    @Column(name = "reservar_traslados", nullable = false)
    @Builder.Default
    private Boolean reservarTraslados = false;

    @Column(name = "qr_como_enlace", nullable = false)
    @Builder.Default
    private Boolean qrComoEnlace = true;

    @Enumerated(EnumType.STRING)
    @Column(name = "ajuste_aprobacion", nullable = false, length = 20)
    @Builder.Default
    private ModoAprobacionAjuste ajusteAprobacion = ModoAprobacionAjuste.NUNCA;

    @Column(name = "ajuste_umbral_unidades", precision = 18, scale = 6)
    private BigDecimal ajusteUmbralUnidades;

    @Column(name = "ajuste_umbral_valor", precision = 18, scale = 6)
    private BigDecimal ajusteUmbralValor;
}
