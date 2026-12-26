package com.exodia.inventario.infraestructura.etiqueta;

import com.exodia.inventario.domain.enums.SimbologiaEtiqueta;
import org.springframework.stereotype.Component;

@Component
public class BloqueZplQr implements BloqueZpl {

    @Override
    public SimbologiaEtiqueta simbologia() {
        return SimbologiaEtiqueta.QR;
    }

    @Override
    public int alto() {
        return 230;
    }

    @Override
    public String bloque(int x, int y, String codigoEscapado) {
        return "^FO" + x + "," + y + "^BQN,2,7\n^FDQA," + codigoEscapado + "^FS\n"
                + "^CF0,30\n^FO" + (x + 260) + "," + (y + 90) + "^FD" + codigoEscapado + "^FS\n";
    }
}
