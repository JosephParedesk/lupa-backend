package co.lupa.facturas.domain;

/** Quien vende. El NIT va sin puntos ni guiones; el dígito de verificación aparte. */
public record Proveedor(String razonSocial, String nit, String digitoVerificacion) {
}
