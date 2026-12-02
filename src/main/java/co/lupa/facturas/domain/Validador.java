package co.lupa.facturas.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;

/**
 * Revisa una factura con aritmética, sin IA: lo que la IA leyó se contrasta consigo mismo. Cada
 * revisión usa los valores que trae la factura (no los recalculados), así un error no arrastra
 * otros y cada hallazgo apunta al campo que realmente está mal.
 */
public final class Validador {

    /** Pesos de la DIAN para el dígito de verificación, del dígito de la derecha hacia la izquierda. */
    private static final int[] PESOS_DIAN = {3, 7, 13, 17, 19, 23, 29, 37, 41, 43, 47, 53, 59, 67, 71};
    private static final Set<BigDecimal> TARIFAS_IVA = Set.of(BigDecimal.ZERO, new BigDecimal("5"), new BigDecimal("19"));
    /** Un peso de diferencia es redondeo normal en una factura colombiana. */
    private static final BigDecimal TOLERANCIA = BigDecimal.ONE;
    private static final BigDecimal CIEN = new BigDecimal("100");

    private Validador() {
    }

    public static List<Hallazgo> validar(Factura f, LocalDate hoy) {
        List<Hallazgo> h = new ArrayList<>();
        proveedor(f.proveedor(), h);
        if (vacio(f.numero())) {
            h.add(Hallazgo.error("numero", "No se leyó el número de la factura."));
        }
        fechas(f, hoy, h);
        cufe(f.cufe(), h);
        lineas(f.lineas(), h);
        totales(f, h);
        for (String campo : f.ilegibles()) {
            h.add(Hallazgo.aviso(campo, "Este dato no se leyó con seguridad; compáralo con la factura."));
        }
        return List.copyOf(h);
    }

    /** Dígito de verificación de un NIT según el método de la DIAN (módulo 11). */
    public static int digitoVerificacion(String nit) {
        int suma = 0;
        for (int i = 0; i < nit.length(); i++) {
            int digito = nit.charAt(nit.length() - 1 - i) - '0';
            suma += digito * PESOS_DIAN[i];
        }
        int residuo = suma % 11;
        return residuo > 1 ? 11 - residuo : residuo;
    }

    private static void proveedor(Proveedor p, List<Hallazgo> h) {
        if (p == null || vacio(p.razonSocial())) {
            h.add(Hallazgo.error("proveedor.razonSocial", "No se leyó el nombre del proveedor."));
        }
        String nit = p == null ? null : p.nit();
        if (vacio(nit)) {
            h.add(Hallazgo.error("proveedor.nit", "No se leyó el NIT del proveedor."));
            return;
        }
        if (!nit.matches("\\d{6,15}")) {
            h.add(Hallazgo.error("proveedor.nit", "El NIT debe tener solo números, de 6 a 15 dígitos, sin el dígito de verificación."));
            return;
        }
        int esperado = digitoVerificacion(nit);
        if (vacio(p.digitoVerificacion())) {
            h.add(Hallazgo.aviso("proveedor.digitoVerificacion", "No se leyó el dígito de verificación; debería ser " + esperado + "."));
        } else if (!p.digitoVerificacion().trim().equals(String.valueOf(esperado))) {
            h.add(Hallazgo.error("proveedor.digitoVerificacion",
                    "El dígito de verificación de este NIT debería ser " + esperado + ", no " + p.digitoVerificacion().trim() + "."));
        }
    }

    private static void fechas(Factura f, LocalDate hoy, List<Hallazgo> h) {
        if (f.fecha() == null) {
            h.add(Hallazgo.error("fecha", "No se leyó la fecha de expedición."));
        } else if (f.fecha().isAfter(hoy)) {
            h.add(Hallazgo.error("fecha", "La fecha de expedición está en el futuro."));
        }
        if (f.vencimiento() != null && f.fecha() != null && f.vencimiento().isBefore(f.fecha())) {
            h.add(Hallazgo.error("vencimiento", "El vencimiento es anterior a la fecha de expedición."));
        }
    }

    private static void cufe(String cufe, List<Hallazgo> h) {
        if (vacio(cufe)) {
            h.add(Hallazgo.aviso("cufe", "No tiene CUFE: puede no ser una factura electrónica."));
        } else if (!cufe.trim().matches("[0-9a-fA-F]{96}")) {
            h.add(Hallazgo.error("cufe", "El CUFE debe tener 96 caracteres hexadecimales."));
        }
    }

    private static void lineas(List<Linea> lineas, List<Hallazgo> h) {
        if (lineas.isEmpty()) {
            h.add(Hallazgo.error("lineas", "No se leyó ningún producto."));
            return;
        }
        for (int i = 0; i < lineas.size(); i++) {
            Linea l = lineas.get(i);
            String c = "lineas[" + i + "].";
            if (vacio(l.descripcion())) {
                h.add(Hallazgo.aviso(c + "descripcion", "Este producto no tiene descripción."));
            }
            if (l.cantidad() != null && l.cantidad().signum() <= 0) {
                h.add(Hallazgo.error(c + "cantidad", "La cantidad debe ser mayor que cero."));
            }
            if (l.valorUnitario() != null && l.valorUnitario().signum() < 0) {
                h.add(Hallazgo.error(c + "valorUnitario", "El valor unitario no puede ser negativo."));
            }
            if (l.tarifaIva() != null && TARIFAS_IVA.stream().noneMatch(t -> t.compareTo(l.tarifaIva()) == 0)) {
                h.add(Hallazgo.aviso(c + "tarifaIva", "La tarifa de IVA " + texto(l.tarifaIva()) + " % no es 0, 5 ni 19 %."));
            }
            if (l.cantidad() == null || l.valorUnitario() == null || l.total() == null) {
                h.add(Hallazgo.error(c + "total", "Faltan la cantidad, el valor unitario o el total de este producto."));
                continue;
            }
            BigDecimal esperado = l.cantidad().multiply(l.valorUnitario()).subtract(cero(l.descuento()));
            if (difiere(l.total(), esperado, TOLERANCIA)) {
                h.add(Hallazgo.error(c + "total", "Cantidad × valor unitario − descuento da " + pesos(esperado)
                        + ", pero la línea dice " + pesos(l.total()) + "."));
            }
        }
    }

    private static void totales(Factura f, List<Hallazgo> h) {
        BigDecimal sumaLineas = suma(f.lineas(), Linea::total);
        if (f.subtotal() == null) {
            h.add(Hallazgo.error("subtotal", "No se leyó el subtotal."));
        } else if (!f.lineas().isEmpty() && difiere(f.subtotal(), sumaLineas, TOLERANCIA.multiply(BigDecimal.valueOf(f.lineas().size())))) {
            h.add(Hallazgo.error("subtotal", "La suma de los productos da " + pesos(sumaLineas)
                    + ", pero el subtotal dice " + pesos(f.subtotal()) + "."));
        }

        for (int i = 0; i < f.iva().size(); i++) {
            ImpuestoTarifa t = f.iva().get(i);
            if (t.tarifa() == null || t.base() == null || t.valor() == null) {
                continue;
            }
            BigDecimal esperado = t.base().multiply(t.tarifa()).divide(CIEN, 0, RoundingMode.HALF_UP);
            if (difiere(t.valor(), esperado, TOLERANCIA)) {
                h.add(Hallazgo.error("iva[" + i + "].valor", "El " + texto(t.tarifa()) + " % de " + pesos(t.base()) + " es "
                        + pesos(esperado) + ", pero la factura dice " + pesos(t.valor()) + "."));
            }
        }
        boolean hayGravados = f.lineas().stream().anyMatch(l -> l.tarifaIva() != null && l.tarifaIva().signum() > 0);
        if (hayGravados && f.iva().stream().noneMatch(t -> t.valor() != null && t.valor().signum() > 0)) {
            h.add(Hallazgo.aviso("iva", "Hay productos con IVA pero no se leyó el valor del impuesto."));
        }

        if (f.total() == null) {
            h.add(Hallazgo.error("total", "No se leyó el total a pagar."));
            return;
        }
        if (f.subtotal() != null) {
            BigDecimal esperado = f.subtotal().add(suma(f.iva(), ImpuestoTarifa::valor)).subtract(suma(f.retenciones(), Retencion::valor));
            if (difiere(f.total(), esperado, TOLERANCIA.multiply(BigDecimal.valueOf(2)))) {
                h.add(Hallazgo.error("total", "Subtotal + IVA − retenciones da " + pesos(esperado)
                        + ", pero el total dice " + pesos(f.total()) + "."));
            }
        }
    }

    private static <T> BigDecimal suma(List<T> lista, Function<T, BigDecimal> valor) {
        return lista.stream().map(valor).filter(Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static boolean difiere(BigDecimal leido, BigDecimal esperado, BigDecimal tolerancia) {
        return leido.subtract(esperado).abs().compareTo(tolerancia) > 0;
    }

    private static BigDecimal cero(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }

    private static boolean vacio(String s) {
        return s == null || s.isBlank();
    }

    private static String texto(BigDecimal v) {
        return v.stripTrailingZeros().toPlainString();
    }

    /** $1.234.567 (o con centavos si los tiene), como se escribe en Colombia. */
    static String pesos(BigDecimal v) {
        BigDecimal r = v.setScale(2, RoundingMode.HALF_UP).stripTrailingZeros();
        String[] partes = r.abs().toPlainString().split("\\.");
        StringBuilder entero = new StringBuilder(partes[0]);
        for (int i = entero.length() - 3; i > 0; i -= 3) {
            entero.insert(i, '.');
        }
        return (r.signum() < 0 ? "−$" : "$") + entero + (partes.length > 1 ? "," + partes[1] : "");
    }
}
