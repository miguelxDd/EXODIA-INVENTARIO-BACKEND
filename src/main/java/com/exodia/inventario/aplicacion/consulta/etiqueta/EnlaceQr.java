package com.exodia.inventario.aplicacion.consulta.etiqueta;

import com.exodia.codigos.EnlaceErp;
import com.exodia.inventario.domain.modelo.catalogo.Empresa;
import com.exodia.inventario.domain.modelo.extension.ConfiguracionEmpresa;
import com.exodia.inventario.repository.catalogo.EmpresaRepository;
import com.exodia.inventario.repository.extension.ConfiguracionEmpresaRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Optional;

/** Qué lleva un QR: el código impreso o el enlace al ERP que lo contiene. */
@Component
public class EnlaceQr {

    private final Optional<EnlaceErp> enlaces;
    private final EmpresaRepository empresas;
    private final ConfiguracionEmpresaRepository configuraciones;

    public EnlaceQr(@Value("${EXODIA_ENLACE_BASE:}") String base, EmpresaRepository empresas,
                    ConfiguracionEmpresaRepository configuraciones) {
        this.enlaces = base.isBlank() ? Optional.empty() : Optional.of(new EnlaceErp(base));
        this.empresas = empresas;
        this.configuraciones = configuraciones;
    }

    public String contenido(Long empresaId, String codigo) {
        // Sin fila todavía, la empresa es nueva y le corresponde el valor por defecto.
        boolean comoEnlace = enlaces.isPresent() && configuraciones.findByEmpresaId(empresaId)
                .map(ConfiguracionEmpresa::getQrComoEnlace).orElse(true);
        return comoEnlace
                ? enlaces.get().enlace(codigo, empresas.findById(empresaId).map(Empresa::getCodigo).orElse(null))
                : codigo;
    }

    /** El código de un enlace de este ERP para esa empresa; vacío si la lectura no es un enlace suyo. */
    public Optional<String> codigoDe(String lectura) {
        return enlaces.flatMap(e -> e.codigoDe(lectura));
    }
}
