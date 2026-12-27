package com.exodia.inventario.aplicacion.comando;

import com.exodia.inventario.repository.contenedor.ContenedorRepository;
import com.exodia.inventario.repository.extension.SecuenciaBarcodeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Códigos que ya salieron de la secuencia de la empresa (preimpresos) y ningún contenedor usa todavía. */
@Component
@RequiredArgsConstructor
public class CodigosReservados {

    private final ConfiguracionEmpresaService configuracion;
    private final SecuenciaBarcodeRepository secuencias;
    private final ContenedorRepository contenedores;

    public boolean sinUsar(Long empresaId, String codigo) {
        String prefijo = configuracion.obtenerEntidadOCrear(empresaId).getBarcodePrefijo();
        if (codigo == null || !codigo.startsWith(prefijo)) {
            return false;
        }
        String numero = codigo.substring(prefijo.length());
        if (!numero.matches("\\d{1,18}")) {
            return false;
        }
        long valor = Long.parseLong(numero);
        return secuencias.findByEmpresaIdAndPrefijo(empresaId, prefijo)
                .filter(s -> valor > 0 && valor <= s.getUltimoValor()
                        && codigo.equals(prefijo + String.format("%0" + s.getLongitudPadding() + "d", valor)))
                .isPresent()
                && contenedores.findByEmpresaIdAndCodigoBarras(empresaId, codigo).isEmpty();
    }
}
