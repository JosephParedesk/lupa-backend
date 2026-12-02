package co.lupa.facturas.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Lo que se leyó de una factura. Cualquier campo puede venir vacío si no se leyó; los que la IA
 * no pudo leer con seguridad van nombrados en {@code ilegibles} en vez de inventados.
 */
public record Factura(
        Proveedor proveedor,
        String numero,
        LocalDate fecha,
        LocalDate vencimiento,
        String cufe,
        List<Linea> lineas,
        BigDecimal subtotal,
        List<ImpuestoTarifa> iva,
        List<Retencion> retenciones,
        BigDecimal total,
        List<String> ilegibles) {

    public Factura {
        lineas = lineas == null ? List.of() : List.copyOf(lineas);
        iva = iva == null ? List.of() : List.copyOf(iva);
        retenciones = retenciones == null ? List.of() : List.copyOf(retenciones);
        ilegibles = ilegibles == null ? List.of() : List.copyOf(ilegibles);
    }
}
