package co.lupa.facturas.domain;

import java.math.BigDecimal;

/** El IVA de una tarifa: base gravable, tarifa en porcentaje y valor del impuesto. */
public record ImpuestoTarifa(BigDecimal tarifa, BigDecimal base, BigDecimal valor) {
}
