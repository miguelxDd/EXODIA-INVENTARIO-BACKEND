package com.exodia.inventario.unit.infraestructura.etiqueta;

import com.exodia.inventario.domain.enums.SimbologiaEtiqueta;
import com.exodia.inventario.exception.OperacionInvalidaException;
import com.exodia.inventario.infraestructura.etiqueta.BloqueZplCode128;
import com.exodia.inventario.infraestructura.etiqueta.BloqueZplQr;
import com.exodia.inventario.infraestructura.etiqueta.ConstructorZpl;
import com.exodia.inventario.infraestructura.etiqueta.DisenoEtiqueta;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Tag("unit")
class ConstructorZplTest {

    private final ConstructorZpl zpl = new ConstructorZpl(List.of(new BloqueZplCode128(), new BloqueZplQr()));

    private DisenoEtiqueta diseno(SimbologiaEtiqueta simbologia) {
        return new DisenoEtiqueta("Z01-P03", "Pasillo P03", "B1-Z01-P03", List.of("Bodega: Central · ñ", "Zona: Z01"), simbologia);
    }

    @Test
    void code128UsaBcYQrUsaBq() {
        String lineal = zpl.construir(diseno(SimbologiaEtiqueta.CODE_128));
        assertTrue(lineal.contains("^BCN,100,Y,N,N"));
        assertTrue(lineal.contains("^FDB1-Z01-P03^FS"));
        assertFalse(lineal.contains("^BQN"));

        String qr = zpl.construir(diseno(SimbologiaEtiqueta.QR));
        assertTrue(qr.contains("^BQN,2,7"));
        assertTrue(qr.contains("^FDQA,B1-Z01-P03^FS"));
        assertFalse(qr.contains("^BCN"));
    }

    @Test
    void textosSeLimpianParaLaImpresora() {
        String etiqueta = zpl.construir(diseno(SimbologiaEtiqueta.CODE_128));
        assertTrue(etiqueta.contains("^FDBodega: Central ? n^FS"));
        assertTrue(etiqueta.startsWith("^XA") && etiqueta.endsWith("^XZ"));
    }

    @Test
    void loteConcatenaUnaEtiquetaPorElemento() {
        String lote = zpl.construirLote(List.of(diseno(SimbologiaEtiqueta.QR), diseno(SimbologiaEtiqueta.CODE_128)));
        assertEquals(2, lote.split("\\^XA", -1).length - 1);
        assertEquals(2, lote.split("\\^XZ", -1).length - 1);
    }

    @Test
    void sinBloqueParaLaSimbologiaFalla() {
        ConstructorZpl soloLineal = new ConstructorZpl(List.of(new BloqueZplCode128()));
        assertThrows(OperacionInvalidaException.class, () -> soloLineal.construir(diseno(SimbologiaEtiqueta.QR)));
    }
}
