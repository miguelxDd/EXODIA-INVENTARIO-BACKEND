package com.exodia.inventario.aplicacion.comando.costeo;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/** Reparte el importe de un producto entre sus líneas por cantidad, al centavo y por resto mayor. */
public final class Reparto {

    private static final int DECIMALES = 2;
    private static final BigDecimal CENTAVO = BigDecimal.ONE.movePointLeft(DECIMALES);

    public record Parte(Long productoId, BigDecimal cantidad) {}

    private Reparto() {}

    /** En el orden de {@code partes}; nulo en las de un producto sin importe. */
    public static List<BigDecimal> porCantidad(Map<Long, BigDecimal> importes, List<Parte> partes) {
        var resultado = new ArrayList<BigDecimal>(java.util.Collections.nCopies(partes.size(), null));
        importes.forEach((producto, importe) -> {
            var indices = java.util.stream.IntStream.range(0, partes.size())
                    .filter(i -> partes.get(i).productoId().equals(producto)).boxed().toList();
            BigDecimal total = indices.stream().map(i -> partes.get(i).cantidad())
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            if (total.signum() == 0) return;
            BigDecimal pendiente = importe.setScale(DECIMALES, RoundingMode.HALF_UP);
            var restos = new java.util.HashMap<Integer, BigDecimal>();
            for (int i : indices) {
                BigDecimal exacto = importe.multiply(partes.get(i).cantidad()).divide(total, 12, RoundingMode.HALF_UP);
                BigDecimal parte = exacto.setScale(DECIMALES, RoundingMode.DOWN);
                resultado.set(i, parte);
                restos.put(i, exacto.subtract(parte));
                pendiente = pendiente.subtract(parte);
            }
            var porResto = indices.stream().sorted(Comparator.comparing((Integer i) -> restos.get(i)).reversed())
                    .toList();
            for (int n = 0; pendiente.signum() > 0; n++) {
                int i = porResto.get(n % porResto.size());
                resultado.set(i, resultado.get(i).add(CENTAVO));
                pendiente = pendiente.subtract(CENTAVO);
            }
        });
        return resultado;
    }
}
