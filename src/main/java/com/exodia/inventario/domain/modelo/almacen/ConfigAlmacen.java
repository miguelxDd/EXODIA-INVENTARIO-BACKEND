package com.exodia.inventario.domain.modelo.almacen;

import com.exodia.inventario.domain.base.EntidadAuditable;
import com.exodia.inventario.domain.enums.CategoriaTipoAlmacen;
import com.exodia.inventario.domain.enums.PrioridadZona;
import com.exodia.inventario.domain.modelo.catalogo.Empresa;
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

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Entity
@Table(name = "inv_config_almacen")
public class ConfigAlmacen extends EntidadAuditable {

    private static final long serialVersionUID = 1L;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "empresa_id", nullable = false)
    private Empresa empresa;

    @Column(name = "merma_exige_apartar", nullable = false)
    @Builder.Default
    private Boolean mermaExigeApartar = false;

    @Enumerated(EnumType.STRING)
    @Column(name = "prioridad_zona", nullable = false, length = 20)
    @Builder.Default
    private PrioridadZona prioridadZona = PrioridadZona.DESEMPATE;

    @OneToMany(mappedBy = "config", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<ConfigAlmacenTipo> tipos = new ArrayList<>();

    public Optional<ConfigAlmacenTipo> tipo(CategoriaTipoAlmacen categoria, String codigo) {
        return tipos.stream().filter(t -> t.getCategoria() == categoria && t.getCodigo().equals(codigo)).findFirst();
    }
}
