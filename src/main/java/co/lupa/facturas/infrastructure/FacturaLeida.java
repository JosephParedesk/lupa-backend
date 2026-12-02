package co.lupa.facturas.infrastructure;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;

import java.util.List;

/**
 * La forma en que Claude devuelve la factura (salida estructurada). Los montos y fechas van como
 * texto para que lo ilegible pueda ir vacío en vez de inventado; se convierten al modelo del
 * dominio en {@link LectorClaude}.
 */
record FacturaLeida(
        @JsonPropertyDescription("Razón social del proveedor que emite la factura, tal como aparece.") String proveedor,
        @JsonPropertyDescription("NIT del proveedor solo con dígitos: sin puntos, sin guion y sin el dígito de verificación.") String nit,
        @JsonPropertyDescription("Dígito de verificación del NIT (el número después del guion). Vacío si no aparece.") String digitoVerificacion,
        @JsonPropertyDescription("Número o consecutivo de la factura, con su prefijo, por ejemplo FE-1042.") String numero,
        @JsonPropertyDescription("Fecha de expedición en formato AAAA-MM-DD.") String fecha,
        @JsonPropertyDescription("Fecha de vencimiento en formato AAAA-MM-DD. Vacío si no aparece.") String vencimiento,
        @JsonPropertyDescription("CUFE de la factura electrónica, completo, sin espacios. Vacío si no aparece.") String cufe,
        @JsonPropertyDescription("Cada producto o servicio facturado, en el orden de la factura.") List<LineaLeida> lineas,
        @JsonPropertyDescription("Subtotal antes de impuestos, tal como lo dice la factura.") String subtotal,
        @JsonPropertyDescription("El IVA discriminado por tarifa, tal como lo dice la factura.") List<IvaLeido> iva,
        @JsonPropertyDescription("Retenciones que la factura resta del total (ReteFuente, ReteIVA, ReteICA). Lista vacía si no hay.") List<RetencionLeida> retenciones,
        @JsonPropertyDescription("Total a pagar, tal como lo dice la factura.") String total,
        @JsonPropertyDescription("Campos que no se pudieron leer con seguridad, con la ruta del campo: por ejemplo total, nit o lineas[2].cantidad.") List<String> ilegibles) {

    record LineaLeida(
            @JsonPropertyDescription("Descripción del producto.") String descripcion,
            @JsonPropertyDescription("Cantidad.") String cantidad,
            @JsonPropertyDescription("Valor unitario antes de IVA.") String valorUnitario,
            @JsonPropertyDescription("Descuento de la línea en pesos; 0 si no hay.") String descuento,
            @JsonPropertyDescription("Tarifa de IVA de la línea en porcentaje: 0, 5 o 19.") String tarifaIva,
            @JsonPropertyDescription("Total de la línea antes de IVA, tal como lo dice la factura.") String total) {
    }

    record IvaLeido(
            @JsonPropertyDescription("Tarifa en porcentaje: 0, 5 o 19.") String tarifa,
            @JsonPropertyDescription("Base gravable de esa tarifa.") String base,
            @JsonPropertyDescription("Valor del IVA de esa tarifa.") String valor) {
    }

    record RetencionLeida(
            @JsonPropertyDescription("Tipo: ReteFuente, ReteIVA o ReteICA.") String tipo,
            @JsonPropertyDescription("Valor retenido.") String valor) {
    }
}
