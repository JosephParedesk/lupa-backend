package co.lupa.facturas;

import co.lupa.facturas.domain.Archivo;
import co.lupa.facturas.domain.Factura;
import co.lupa.facturas.domain.LectorDeFacturas;
import co.lupa.facturas.domain.Linea;
import co.lupa.facturas.domain.Proveedor;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.LinkedMultiValueMap;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/** La API completa con un lector simulado: las pruebas nunca llaman a la IA ni gastan dinero. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"lupa.lecturas-por-visitante=3", "lupa.lecturas-por-dia=100"})
@Import(FacturaApiTest.LectorSimulado.class)
@SuppressWarnings("unchecked")
class FacturaApiTest {

    static final AtomicInteger LLAMADAS = new AtomicInteger();
    static volatile RuntimeException FALLA;

    @TestConfiguration
    static class LectorSimulado {
        @Bean
        @Primary
        LectorDeFacturas lectorSimulado() {
            return (Archivo archivo) -> {
                LLAMADAS.incrementAndGet();
                if (FALLA != null) {
                    throw FALLA;
                }
                return new Factura(new Proveedor("Distribuciones El Trigal S.A.S.", "900123456", "3"), "FE-1",
                        LocalDate.now().minusDays(1), null, null,
                        List.of(new Linea("Arroz", new BigDecimal("2"), new BigDecimal("1000"), BigDecimal.ZERO, BigDecimal.ZERO, new BigDecimal("2000"))),
                        new BigDecimal("2000"), List.of(), List.of(), new BigDecimal("2000"), List.of());
            };
        }
    }

    @Autowired
    TestRestTemplate http;

    @BeforeEach
    void reiniciar() {
        LLAMADAS.set(0);
        FALLA = null;
    }

    /** Un PNG mínimo distinto en cada llamada (cambia un byte después de la firma). */
    private static byte[] png(int variante) {
        byte[] d = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, (byte) variante};
        return d;
    }

    private ResponseEntity<Map> subir(byte[] datos, String visitante) {
        HttpHeaders h = new HttpHeaders();
        h.setContentType(MediaType.MULTIPART_FORM_DATA);
        h.set("X-Forwarded-For", visitante + ", 10.0.0.1");
        var cuerpo = new LinkedMultiValueMap<String, Object>();
        cuerpo.add("archivo", new ByteArrayResource(datos) {
            @Override
            public String getFilename() {
                return "factura.bin";
            }
        });
        return http.postForEntity("/api/facturas/leer", new HttpEntity<>(cuerpo, h), Map.class);
    }

    @Test
    void lee_valida_y_senala_el_digito_de_verificacion_equivocado() {
        ResponseEntity<Map> r = subir(png(1), "1.1.1.1");
        assertThat(r.getStatusCode().value()).isEqualTo(200);
        assertThat(((Map<String, Object>) ((Map<String, Object>) r.getBody().get("factura")).get("proveedor")).get("nit")).isEqualTo("900123456");
        List<Map<String, Object>> hallazgos = (List<Map<String, Object>>) r.getBody().get("hallazgos");
        assertThat(hallazgos).anyMatch(h -> h.get("campo").equals("proveedor.digitoVerificacion") && h.get("nivel").equals("ERROR"));
        assertThat(r.getBody().get("restantes")).isEqualTo(2);
    }

    @Test
    void el_mismo_archivo_no_se_vuelve_a_pagar_ni_gasta_cupo() {
        subir(png(2), "2.2.2.2");
        ResponseEntity<Map> otra = subir(png(2), "2.2.2.2");
        assertThat(otra.getBody().get("yaLeida")).isEqualTo(true);
        assertThat(otra.getBody().get("restantes")).isEqualTo(2);
        assertThat(LLAMADAS.get()).isEqualTo(1);
    }

    @Test
    void cada_visitante_tiene_su_cupo_diario() {
        for (int i = 10; i < 13; i++) {
            assertThat(subir(png(i), "3.3.3.3").getStatusCode().value()).isEqualTo(200);
        }
        ResponseEntity<Map> cuarta = subir(png(13), "3.3.3.3");
        assertThat(cuarta.getStatusCode().value()).isEqualTo(429);
        assertThat((String) cuarta.getBody().get("mensaje")).contains("Ya leíste 3 facturas hoy");
        assertThat(subir(png(14), "4.4.4.4").getStatusCode().value()).isEqualTo(200);
    }

    @Test
    void si_la_ia_falla_no_se_cobra_el_cupo() {
        FALLA = new LectorDeFacturas.LecturaFallida("El servicio de IA está ocupado.", true);
        ResponseEntity<Map> r = subir(png(20), "5.5.5.5");
        assertThat(r.getStatusCode().value()).isEqualTo(503);
        assertThat(r.getBody().get("reintentable")).isEqualTo(true);
        HttpHeaders mismoVisitante = new HttpHeaders();
        mismoVisitante.set("X-Forwarded-For", "5.5.5.5");
        Map<String, Object> cupo = http.exchange("/api/facturas/cupo", org.springframework.http.HttpMethod.GET,
                new HttpEntity<>(mismoVisitante), Map.class).getBody();
        assertThat(cupo.get("restantes")).isEqualTo(3);
        FALLA = null;
        assertThat(subir(png(21), "5.5.5.5").getBody().get("restantes")).isEqualTo(2);
    }

    @Test
    void solo_se_aceptan_fotos_y_pdf_de_pocas_paginas() throws IOException {
        ResponseEntity<Map> texto = subir("hola, soy una factura".getBytes(), "6.6.6.6");
        assertThat(texto.getStatusCode().value()).isEqualTo(400);
        assertThat((String) texto.getBody().get("mensaje")).contains("Solo se leen fotos");

        assertThat(subir(pdf(6), "6.6.6.6").getBody().get("mensaje")).isEqualTo("El PDF tiene 6 páginas; se leen hasta 5.");
        assertThat(subir(pdf(1), "6.6.6.6").getStatusCode().value()).isEqualTo(200);
        assertThat(LLAMADAS.get()).isEqualTo(1);
    }

    @Test
    void corregir_a_mano_vuelve_a_validar_sin_ia() {
        Map<String, Object> corregida = Map.of(
                "proveedor", Map.of("razonSocial", "Distribuciones El Trigal S.A.S.", "nit", "900123456", "digitoVerificacion", "8"),
                "numero", "FE-1", "fecha", LocalDate.now().minusDays(1).toString(),
                "lineas", List.of(Map.of("descripcion", "Arroz", "cantidad", 2, "valorUnitario", 1000, "descuento", 0, "tarifaIva", 0, "total", 2000)),
                "subtotal", 2000, "total", 2500);
        Map<String, Object> r = http.postForObject("/api/facturas/validar", corregida, Map.class);
        List<Map<String, Object>> hallazgos = (List<Map<String, Object>>) r.get("hallazgos");
        assertThat(hallazgos).extracting(h -> h.get("campo")).contains("total").doesNotContain("proveedor.digitoVerificacion");
        assertThat(LLAMADAS.get()).isZero();
    }

    private static byte[] pdf(int paginas) throws IOException {
        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream salida = new ByteArrayOutputStream()) {
            for (int i = 0; i < paginas; i++) {
                doc.addPage(new PDPage());
            }
            doc.save(salida);
            return salida.toByteArray();
        }
    }
}
