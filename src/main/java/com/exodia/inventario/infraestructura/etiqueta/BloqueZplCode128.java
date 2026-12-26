package com.exodia.inventario.infraestructura.etiqueta;

import com.exodia.inventario.domain.enums.SimbologiaEtiqueta;
import org.springframework.stereotype.Component;

@Component
public class BloqueZplCode128 implements BloqueZpl {

    @Override
    public SimbologiaEtiqueta simbologia() {
        return SimbologiaEtiqueta.CODE_128;
    }

    @Override
    public int alto() {
        return 150;
    }

    @Override
    public String bloque(int x, int y, String codigoEscapado) {
        return "^BY2,3,90\n^FO" + x + "," + y + "^BCN,100,Y,N,N\n^FD" + codigoEscapado + "^FS\n";
    }
}
