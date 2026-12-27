package com.exodia.inventario.domain.politica.almacen;

import com.exodia.inventario.domain.enums.TipoUbicacion;

/** Un tipo retirado no admite altas nuevas; las ubicaciones que ya lo tienen siguen funcionando. */
public record ReglaTipoUbicacion(TipoUbicacion tipo, String nombre, boolean despacha, boolean retirado,
                                 String efecto, String motivoFijo) {
}
