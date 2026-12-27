package com.exodia.inventario.domain.modelo.almacen;

import com.exodia.inventario.domain.base.EntidadAuditable;
import com.exodia.inventario.domain.enums.UbicacionPorDefecto;
import com.exodia.inventario.domain.modelo.catalogo.Bodega;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapKeyColumn;
import jakarta.persistence.MapKeyEnumerated;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.EnumMap;
import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Entity
@Table(name = "inv_bodega_defectos")
public class BodegaDefectos extends EntidadAuditable {

    private static final long serialVersionUID = 1L;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "bodega_id", nullable = false)
    private Bodega bodega;

    @ElementCollection
    @CollectionTable(name = "inv_bodega_defecto_ubicaciones", joinColumns = @JoinColumn(name = "defecto_id"))
    @MapKeyColumn(name = "proposito", length = 20)
    @MapKeyEnumerated(EnumType.STRING)
    @Column(name = "ubicacion_id", nullable = false)
    @Builder.Default
    private Map<UbicacionPorDefecto, Long> ubicaciones = new EnumMap<>(UbicacionPorDefecto.class);
}
