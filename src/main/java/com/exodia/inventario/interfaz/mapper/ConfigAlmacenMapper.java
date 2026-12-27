package com.exodia.inventario.interfaz.mapper;

import com.exodia.inventario.aplicacion.comando.almacen.UbicacionesDeBodega;
import com.exodia.inventario.domain.modelo.almacen.ConfigAlmacenTipo;
import com.exodia.inventario.domain.politica.almacen.ReglaTipoUbicacion;
import com.exodia.inventario.domain.politica.almacen.ReglaZona;
import com.exodia.inventario.interfaz.dto.response.ConfigAlmacenResponse;
import com.exodia.inventario.interfaz.dto.response.UbicacionesDefectoResponse;
import org.springframework.stereotype.Component;

@Component
public class ConfigAlmacenMapper {

    public ConfigAlmacenResponse.Tipo toTipo(ReglaZona regla, ConfigAlmacenTipo propio) {
        return tipo(regla.tipo().name(), regla.nombre(), regla.tipo().ordinal(), false, regla.motivoFijo(),
                regla.efecto(), regla.despacha(), regla.reserva(), regla.exigeMotivo(), propio);
    }

    public ConfigAlmacenResponse.Tipo toTipo(ReglaTipoUbicacion regla, ConfigAlmacenTipo propio) {
        return tipo(regla.tipo().name(), regla.nombre(), regla.tipo().ordinal(), regla.retirado(), regla.motivoFijo(),
                regla.efecto(), regla.despacha(), true, false, propio);
    }

    public UbicacionesDefectoResponse.Eleccion toEleccion(UbicacionesDeBodega.Eleccion eleccion) {
        var efectiva = eleccion.efectiva();
        return new UbicacionesDefectoResponse.Eleccion(eleccion.configuradaId(),
                efectiva == null ? null : efectiva.getId(), efectiva == null ? null : efectiva.getCodigo(),
                efectiva == null ? "NINGUNA" : eleccion.automatica() ? "AUTOMATICA" : "CONFIGURADA");
    }

    private static ConfigAlmacenResponse.Tipo tipo(String codigo, String nombreSistema, int orden, boolean retirado,
                                                   String motivoFijo, String efecto, boolean despacha,
                                                   boolean reserva, boolean exigeMotivo, ConfigAlmacenTipo propio) {
        String nombre = propio == null || propio.getNombre() == null ? nombreSistema : propio.getNombre();
        boolean activo = !retirado && (propio == null || propio.getDisponible());
        return new ConfigAlmacenResponse.Tipo(codigo, nombre, nombreSistema, activo,
                propio == null ? orden : propio.getOrden(), retirado, motivoFijo == null, motivoFijo, efecto,
                despacha, reserva, exigeMotivo);
    }
}
