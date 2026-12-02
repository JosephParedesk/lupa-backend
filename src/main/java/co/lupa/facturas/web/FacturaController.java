package co.lupa.facturas.web;

import co.lupa.facturas.application.LeerFactura;
import co.lupa.facturas.domain.Factura;
import co.lupa.facturas.domain.Hallazgo;
import co.lupa.facturas.infrastructure.RevisorDeArchivos;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/facturas")
public class FacturaController {

    private final LeerFactura leerFactura;
    private final RevisorDeArchivos revisor;

    public FacturaController(LeerFactura leerFactura, RevisorDeArchivos revisor) {
        this.leerFactura = leerFactura;
        this.revisor = revisor;
    }

    /** Lee la factura con IA y la valida. */
    @PostMapping("/leer")
    public LeerFactura.Lectura leer(@RequestParam("archivo") MultipartFile archivo, HttpServletRequest peticion) throws IOException {
        return leerFactura.leer(revisor.revisar(archivo.getBytes()), visitante(peticion));
    }

    /** Vuelve a validar una factura corregida a mano. No usa la IA ni gasta cupo. */
    @PostMapping("/validar")
    public Map<String, List<Hallazgo>> validar(@RequestBody Factura factura) {
        return Map.of("hallazgos", leerFactura.validar(factura));
    }

    @GetMapping("/cupo")
    public Map<String, Integer> cupo(HttpServletRequest peticion) {
        return Map.of("restantes", leerFactura.restantes(visitante(peticion)));
    }

    /**
     * Quién pide, para el cupo diario. Render pone la IP real del visitante de primera en
     * X-Forwarded-For; sin ese proxy (en local) se usa la dirección de la conexión.
     */
    static String visitante(HttpServletRequest peticion) {
        String reenviada = peticion.getHeader("X-Forwarded-For");
        if (reenviada != null && !reenviada.isBlank()) {
            return reenviada.split(",")[0].trim();
        }
        return peticion.getRemoteAddr();
    }
}
