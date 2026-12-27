package com.exodia.inventario.domain.modelo.catalogo;

import com.exodia.inventario.domain.base.EntidadAuditable;
import com.exodia.inventario.domain.enums.TipoUbicacion;
import com.exodia.inventario.domain.enums.TipoZona;
import com.exodia.inventario.domain.modelo.estructura.NodoEstructura;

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

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Entity
@Table(name = "inv_ubicaciones", uniqueConstraints = {
        @UniqueConstraint(name = "uq_ubicaciones_bodega_codigo", columnNames = {"bodega_id", "codigo"})
})
public class Ubicacion extends EntidadAuditable {

    private static final long serialVersionUID = 1L;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "bodega_id", nullable = false)
    private Bodega bodega;

    @Column(name = "codigo", nullable = false, length = 50)
    private String codigo;

    @Column(name = "nombre", nullable = false, length = 200)
    private String nombre;

    @Column(name = "codigo_barras", length = 100)
    private String codigoBarras;

    @Enumerated(EnumType.STRING)
    @Column(name = "tipo_ubicacion", nullable = false, length = 30)
    @Builder.Default
    private TipoUbicacion tipoUbicacion = TipoUbicacion.GENERAL;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "nodo_id")
    private NodoEstructura nodo;

    // --- Layout físico ---

    @Column(name = "zona", length = 30)
    private String zona;

    @Column(name = "subzona", length = 30)
    private String subzona;

    @Column(name = "pasillo", length = 20)
    private String pasillo;

    @Column(name = "estante", length = 20)
    private String estante;

    @Column(name = "nivel", length = 20)
    private String nivel;

    @Column(name = "posicion", length = 20)
    private String posicion;

    @Enumerated(EnumType.STRING)
    @Column(name = "tipo_zona", length = 30)
    private TipoZona tipoZona;

    @Column(name = "ambiente", length = 20)
    private String ambiente;

    // --- Dimensiones ---

    @Column(name = "ancho_cm", precision = 10, scale = 2)
    private BigDecimal anchoCm;

    @Column(name = "alto_cm", precision = 10, scale = 2)
    private BigDecimal altoCm;

    @Column(name = "profundidad_cm", precision = 10, scale = 2)
    private BigDecimal profundidadCm;

    @Column(name = "volumen_maximo_m3", precision = 12, scale = 2)
    private BigDecimal volumenMaximoM3;

    @Column(name = "peso_maximo_kg", precision = 12, scale = 2)
    private BigDecimal pesoMaximoKg;

    @Column(name = "maximo_contenedores")
    private Integer maximoContenedores;

    // --- Permisos operativos ---

    @Column(name = "permite_picking", nullable = false)
    @Builder.Default
    private Boolean permitePicking = true;

    @Column(name = "permite_reserva", nullable = false)
    @Builder.Default
    private Boolean permiteReserva = true;

    @Column(name = "permite_cuarentena", nullable = false)
    @Builder.Default
    private Boolean permiteCuarentena = false;
}
