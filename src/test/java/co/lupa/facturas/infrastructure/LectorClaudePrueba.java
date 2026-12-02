package co.lupa.facturas.infrastructure;

import co.lupa.facturas.domain.Factura;

import java.util.List;

/** Acceso de prueba a las piezas internas de {@link LectorClaude} sin abrirlas al resto del código. */
public final class LectorClaudePrueba {

    private LectorClaudePrueba() {
    }

    public static Factura convertir(String nit, String dv, String fecha, String vencimiento, String cantidad, String total) {
        return LectorClaude.aDominio(new FacturaLeida("El Trigal", nit, dv, "FE-1", fecha, vencimiento, "",
                List.of(new FacturaLeida.LineaLeida("Arroz", cantidad, "1000", "0", "0", "2000")),
                "2000", List.of(), List.of(), total, List.of()));
    }

    public static String instrucciones() {
        return LectorClaude.INSTRUCCIONES;
    }
}
