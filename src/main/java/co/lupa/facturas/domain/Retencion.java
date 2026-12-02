package co.lupa.facturas.domain;

import java.math.BigDecimal;

/** ReteFuente, ReteIVA o ReteICA practicada por el comprador; se resta del total. */
public record Retencion(String tipo, BigDecimal valor) {
}
