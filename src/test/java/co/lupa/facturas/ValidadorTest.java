package co.lupa.facturas;

import co.lupa.facturas.domain.Factura;
import co.lupa.facturas.domain.Hallazgo;
import co.lupa.facturas.domain.ImpuestoTarifa;
import co.lupa.facturas.domain.Linea;
import co.lupa.facturas.domain.Proveedor;
import co.lupa.facturas.domain.Retencion;
import co.lupa.facturas.domain.Validador;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ValidadorTest {

    private static final LocalDate HOY = LocalDate.of(2026, 12, 1);
    private static final String CUFE = "a".repeat(96);

    private static BigDecimal n(String v) {
        return new BigDecimal(v);
    }

    /** Una factura que cuadra: 2 líneas al 19 % y una exenta, con ReteFuente. */
    private static Factura buena() {
        return new Factura(new Proveedor("Distribuciones El Trigal S.A.S.", "900123456", "8"), "FE-1042",
                HOY.minusDays(3), HOY.plusDays(27), CUFE,
                List.of(new Linea("Arroz 500 g x 24", n("2"), n("38000"), n("0"), n("19"), n("76000")),
                        new Linea("Aceite 1 L x 12", n("1"), n("96000"), n("6000"), n("19"), n("90000")),
                        new Linea("Huevos AA x 30", n("4"), n("15000"), n("0"), n("0"), n("60000"))),
                n("226000"), List.of(new ImpuestoTarifa(n("19"), n("166000"), n("31540")),
                new ImpuestoTarifa(n("0"), n("60000"), n("0"))),
                List.of(new Retencion("ReteFuente", n("5650"))), n("251890"), List.of());
    }

    private static List<Hallazgo> errores(Factura f) {
        return Validador.validar(f, HOY).stream().filter(h -> h.nivel() == Hallazgo.Nivel.ERROR).toList();
    }

    @Test
    void una_factura_que_cuadra_no_tiene_errores() {
        assertThat(Validador.validar(buena(), HOY)).isEmpty();
    }

    @Test
    void el_digito_de_verificacion_sigue_el_algoritmo_de_la_dian() {
        assertThat(Validador.digitoVerificacion("900123456")).isEqualTo(8);
        assertThat(Validador.digitoVerificacion("800197268")).isEqualTo(4); // DIAN
        assertThat(Validador.digitoVerificacion("860034313")).isEqualTo(7);
        var f = buena();
        var malo = new Factura(new Proveedor("X", "900123456", "3"), f.numero(), f.fecha(), f.vencimiento(), f.cufe(),
                f.lineas(), f.subtotal(), f.iva(), f.retenciones(), f.total(), List.of());
        assertThat(errores(malo)).extracting(Hallazgo::campo, Hallazgo::mensaje)
                .containsExactly(org.assertj.core.groups.Tuple.tuple("proveedor.digitoVerificacion",
                        "El dígito de verificación de este NIT debería ser 8, no 3."));
    }

    @Test
    void cada_linea_debe_dar_cantidad_por_valor_menos_descuento() {
        var f = buena();
        var lineas = new java.util.ArrayList<>(f.lineas());
        lineas.set(1, new Linea("Aceite 1 L x 12", n("1"), n("96000"), n("6000"), n("19"), n("96000")));
        var mala = new Factura(f.proveedor(), f.numero(), f.fecha(), f.vencimiento(), f.cufe(), lineas, f.subtotal(),
                f.iva(), f.retenciones(), f.total(), List.of());
        assertThat(errores(mala)).extracting(Hallazgo::campo).contains("lineas[1].total");
    }

    @Test
    void el_subtotal_iva_y_total_deben_cuadrar() {
        var f = buena();
        var mala = new Factura(f.proveedor(), f.numero(), f.fecha(), f.vencimiento(), f.cufe(), f.lineas(), n("236000"),
                List.of(new ImpuestoTarifa(n("19"), n("166000"), n("30000"))), f.retenciones(), n("261890"), List.of());
        assertThat(errores(mala)).extracting(Hallazgo::campo)
                .containsExactlyInAnyOrder("subtotal", "iva[0].valor", "total");
    }

    @Test
    void un_peso_de_redondeo_no_es_error() {
        var f = buena();
        var redondeada = new Factura(f.proveedor(), f.numero(), f.fecha(), f.vencimiento(), f.cufe(), f.lineas(),
                f.subtotal(), List.of(new ImpuestoTarifa(n("19"), n("166000"), n("31541")), f.iva().get(1)),
                f.retenciones(), n("251891"), List.of());
        assertThat(errores(redondeada)).isEmpty();
    }

    @Test
    void fechas_imposibles_y_cufe_mal_formado_son_errores() {
        var f = buena();
        var mala = new Factura(f.proveedor(), f.numero(), HOY.plusDays(2), HOY.minusDays(5), "123", f.lineas(),
                f.subtotal(), f.iva(), f.retenciones(), f.total(), List.of());
        assertThat(errores(mala)).extracting(Hallazgo::campo).containsExactlyInAnyOrder("fecha", "vencimiento", "cufe");
    }

    @Test
    void lo_que_falta_o_no_se_leyo_se_senala() {
        var vacia = new Factura(null, null, null, null, null, List.of(), null, List.of(), List.of(), null, List.of("total"));
        var campos = Validador.validar(vacia, HOY).stream().map(Hallazgo::campo).toList();
        assertThat(campos).contains("proveedor.nit", "numero", "fecha", "lineas", "total");
        assertThat(Validador.validar(vacia, HOY)).anyMatch(h -> h.nivel() == Hallazgo.Nivel.AVISO && h.mensaje().contains("no se leyó con seguridad"));
    }

    @Test
    void montos_negativos_y_tarifas_raras() {
        var f = buena();
        var lineas = List.of(new Linea("Devolución", n("1"), n("-5000"), n("0"), n("12"), n("-5000")));
        var rara = new Factura(f.proveedor(), f.numero(), f.fecha(), f.vencimiento(), f.cufe(), lineas, n("-5000"),
                List.of(), List.of(), n("-5000"), List.of());
        var hallazgos = Validador.validar(rara, HOY);
        assertThat(hallazgos).anyMatch(h -> h.campo().equals("lineas[0].valorUnitario") && h.nivel() == Hallazgo.Nivel.ERROR);
        assertThat(hallazgos).anyMatch(h -> h.campo().equals("lineas[0].tarifaIva") && h.nivel() == Hallazgo.Nivel.AVISO);
    }
}
