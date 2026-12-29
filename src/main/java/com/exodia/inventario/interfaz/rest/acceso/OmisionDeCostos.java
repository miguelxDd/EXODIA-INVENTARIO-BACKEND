package com.exodia.inventario.interfaz.rest.acceso;

import com.exodia.inventario.interfaz.dto.response.CampoDeCosto;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import tools.jackson.core.JsonGenerator;
import tools.jackson.databind.BeanDescription;
import tools.jackson.databind.SerializationConfig;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.module.SimpleModule;
import tools.jackson.databind.ser.BeanPropertyWriter;
import tools.jackson.databind.ser.ValueSerializerModifier;

import java.util.List;

/** Se decide al escribir la respuesta: lo que se guarda para repetir un comando conserva los costos. */
@Component
public class OmisionDeCostos extends SimpleModule {
    static final String ATRIBUTO = OmisionDeCostos.class.getName() + ".ocultar";

    public OmisionDeCostos() {
        setSerializerModifier(new ValueSerializerModifier() {
            @Override
            public List<BeanPropertyWriter> changeProperties(SerializationConfig config,
                    BeanDescription.Supplier descripcion, List<BeanPropertyWriter> propiedades) {
                propiedades.replaceAll(p -> p.getAnnotation(CampoDeCosto.class) == null ? p : new Costo(p));
                return propiedades;
            }
        });
    }

    private static final class Costo extends BeanPropertyWriter {
        private Costo(BeanPropertyWriter base) {
            super(base);
        }

        @Override
        public void serializeAsProperty(Object bean, JsonGenerator generador, SerializationContext contexto)
                throws Exception {
            var peticion = RequestContextHolder.getRequestAttributes();
            if (peticion != null && peticion.getAttribute(ATRIBUTO, RequestAttributes.SCOPE_REQUEST) != null) return;
            super.serializeAsProperty(bean, generador, contexto);
        }
    }
}
