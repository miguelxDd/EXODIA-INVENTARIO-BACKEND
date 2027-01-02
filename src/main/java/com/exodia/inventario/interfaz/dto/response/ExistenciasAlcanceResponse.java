package com.exodia.inventario.interfaz.dto.response;

import com.exodia.inventario.domain.enums.SemaforoVencimiento;
import com.exodia.inventario.domain.enums.TipoAlcance;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Schema(description = "Ficha de existencias de un alcance: bodega, nodo, ubicacion, contenedor, lote o producto")
public record ExistenciasAlcanceResponse(
        Alcance alcance,
        Semaforo semaforo,
        Totales totales,
        PaginaResponse<Producto> productos,
        PaginaResponse<ContenedorAlcanceResponse> contenedores,
        List<Hijo> hijos,
        List<MovimientoAlcanceResponse> ultimosMovimientos
) {
    public record Alcance(TipoAlcance tipo, Long id, String codigo, String codigoBarras, String nombre, Long bodegaId,
                          Long productoId, List<Tramo> ruta) {
    }

    public record Tramo(TipoAlcance tipo, Long id, String codigo, String nombre) {
    }

    public record Semaforo(int diasCritico, int diasAlerta) {
    }

    @Schema(description = "saldo, reservado, noDisponible y disponible suman las unidades de todos los productos")
    public record Totales(long productos, long lotes, long contenedores, BigDecimal saldo, BigDecimal reservado,
                          BigDecimal noDisponible, BigDecimal disponible, BigDecimal enTransito,
                          Map<SemaforoVencimiento, Long> vencimientos,
                          @Schema(description = "Parte del saldo que es de proveedores") BigDecimal consignado) {

        @com.fasterxml.jackson.annotation.JsonProperty
        public BigDecimal propio() {
            return saldo == null || consignado == null ? null : saldo.subtract(consignado);
        }
    }

    public record Producto(Long productoId, Long unidadId, String unidad, BigDecimal saldo, BigDecimal reservado,
                           BigDecimal noDisponible, BigDecimal disponible, BigDecimal enTransito, long contenedores,
                           LocalDate proximoVencimiento, SemaforoVencimiento semaforo, List<Lote> lotes,
                           BigDecimal consignado) {

        @com.fasterxml.jackson.annotation.JsonProperty
        public BigDecimal propio() {
            return saldo == null || consignado == null ? null : saldo.subtract(consignado);
        }
    }

    public record Lote(Long loteId, String numeroLote, String codigoBarras, LocalDate fechaVencimiento,
                       SemaforoVencimiento semaforo, BigDecimal saldo, BigDecimal reservado, BigDecimal noDisponible,
                       BigDecimal disponible, BigDecimal enTransito, long contenedores, BigDecimal consignado) {

        @com.fasterxml.jackson.annotation.JsonProperty
        public BigDecimal propio() {
            return saldo == null || consignado == null ? null : saldo.subtract(consignado);
        }
    }

    public record Hijo(TipoAlcance tipo, Long id, String codigo, String codigoBarras, String nombre,
                       long contenedores, long productos, BigDecimal saldo) {
    }
}
