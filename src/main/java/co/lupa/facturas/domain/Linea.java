package co.lupa.facturas.domain;

import java.math.BigDecimal;

/** Un renglón de la factura. La tarifa de IVA va en porcentaje (0, 5 o 19). */
public record Linea(String descripcion, BigDecimal cantidad, BigDecimal valorUnitario, BigDecimal descuento,
                    BigDecimal tarifaIva, BigDecimal total) {
}
