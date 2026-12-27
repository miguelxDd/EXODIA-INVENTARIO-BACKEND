package com.exodia.inventario.aplicacion.comando.uso;

import com.exodia.inventario.domain.modelo.catalogo.ConversionUnidad;
import com.exodia.inventario.repository.catalogo.UsoCatalogoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class VerificadorUsoConversion implements VerificadorUso<ConversionUnidad> {

    private final UsoCatalogoRepository usos;

    @Override
    public List<String> usos(ConversionUnidad conversion) {
        usos.bloquearConversion(conversion.getId());
        return new Usos()
                .contar(usos.contenedoresConvertidosConSaldo(conversion.getEmpresa().getId(),
                                conversion.getUnidadOrigen().getId(), conversion.getUnidadDestino().getId(),
                                conversion.getProductoId()),
                        "contenedor con existencias convertidas con esta regla",
                        "contenedores con existencias convertidas con esta regla")
                .lista();
    }

    @Override
    public String descripcion(ConversionUnidad conversion) {
        return "la conversión " + conversion.getUnidadOrigen().getCodigo() + " a "
                + conversion.getUnidadDestino().getCodigo();
    }
}
